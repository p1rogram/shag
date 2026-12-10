package app.shag.data

import androidx.room.withTransaction
import app.shag.util.hourStartOf
import app.shag.util.startMillis
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

class StepRepository(private val db: StepDatabase) {
    private val dao = db.dao()

    suspend fun addSteps(atMillis: Long, steps: Int) {
        if (steps > 0) dao.addSteps(hourStartOf(atMillis), steps)
    }

    fun hours(from: Long, to: Long): Flow<List<HourlySteps>> = dao.hours(from, to)

    fun allHours(): Flow<List<HourlySteps>> = dao.allHours()

    fun workouts(from: Long, to: Long): Flow<List<Workout>> = dao.workouts(from, to)

    fun recentWorkouts(limit: Int = 30): Flow<List<Workout>> = dao.recentWorkouts(limit)

    fun allWorkouts(): Flow<List<Workout>> = dao.allWorkouts()

    fun workoutCount(): Flow<Int> = dao.workoutCount()

    fun workout(id: Long): Flow<Workout?> = dao.workout(id)

    suspend fun saveWorkout(workout: Workout): Long = dao.insertWorkout(workout)

    // ---------- Ручные записи и тестовые данные ----------

    /**
     * Создаёт или обновляет забег, введённый вручную. Если [Workout.manual], его шаги
     * раскладываются по часам дневной статистики; у старой версии — вычитаются обратно.
     */
    suspend fun saveManualWorkout(old: Workout?, new: Workout): Long = db.withTransaction {
        if (old != null && old.manual) spreadSteps(old, sign = -1)
        if (new.manual) spreadSteps(new, sign = 1)
        if (old == null) {
            dao.insertWorkout(new.copy(id = 0))
        } else {
            dao.updateWorkout(new.copy(id = old.id))
            old.id
        }
    }

    suspend fun deleteWorkout(workout: Workout) = db.withTransaction {
        if (workout.manual) spreadSteps(workout, sign = -1)
        dao.deleteWorkout(workout)
    }

    /** Заменяет шаги за день: [steps] раскладываются поровну на 08:00–20:59. */
    suspend fun setDaySteps(date: LocalDate, steps: Int) = db.withTransaction {
        dao.deleteHours(date.startMillis(), date.plusDays(1).startMillis())
        val hours = (8..20).toList()
        val base = steps / hours.size
        val rest = steps % hours.size
        dao.putHours(hours.mapIndexed { i, h ->
            HourlySteps(date.atTime(h, 0).atZone(app.shag.util.zone).toInstant().toEpochMilli(), base + if (i < rest) 1 else 0)
        })
    }

    suspend fun wipeAll() = db.withTransaction {
        dao.deleteAllHours()
        dao.deleteAllWorkouts()
    }

    /** Раскладывает шаги забега по часам пропорционально времени в каждом часе. */
    private suspend fun spreadSteps(w: Workout, sign: Int) {
        if (w.steps == 0) return
        if (w.durationMs <= 0) {
            dao.addSteps(hourStartOf(w.startedAt), sign * w.steps)
            return
        }
        val parts = mutableListOf<Pair<Long, Long>>() // начало часа → миллисекунды забега в нём
        var t = w.startedAt
        while (t < w.endedAt) {
            val hour = hourStartOf(t)
            val next = minOf(hour + 3_600_000L, w.endedAt)
            parts += hour to (next - t)
            t = next
        }
        var left = w.steps
        parts.forEachIndexed { i, (hour, ms) ->
            val part = if (i == parts.lastIndex) left else (w.steps.toLong() * ms / w.durationMs).toInt()
            left -= part
            if (part != 0) dao.addSteps(hour, sign * part)
        }
    }

    /** Демо-данные за 40 дней — чтобы посмотреть графики. */
    suspend fun seedDemo() {
        val rnd = Random(System.currentTimeMillis())
        val today = LocalDate.now()
        val nowHour = LocalDateTime.now().hour
        for (d in 40 downTo 0) {
            val date = today.minusDays(d.toLong())
            val dayScale = 0.5 + rnd.nextDouble() * 0.9
            for (h in 7..22) {
                if (d == 0 && h > nowHour) break
                val peak = when (h) {
                    8, 9 -> 900; 13 -> 700; 18, 19 -> 1300; else -> 350
                }
                val steps = (peak * dayScale * (0.4 + rnd.nextDouble())).toInt()
                dao.addSteps(date.startMillis() + h * 3_600_000L, steps)
            }
        }
        for (d in listOf(1, 3, 5, 8, 12, 15)) {
            val start = today.minusDays(d.toLong()).atTime(18, 10 + d).atZone(app.shag.util.zone)
                .toInstant().toEpochMilli()
            val minutes = 20 + rnd.nextInt(35)
            dao.insertWorkout(
                Workout(
                    startedAt = start,
                    endedAt = start + minutes * 60_000L,
                    steps = minutes * (105 + rnd.nextInt(25)),
                )
            )
        }
    }
}
