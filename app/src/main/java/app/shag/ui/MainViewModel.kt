package app.shag.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.shag.app
import app.shag.data.ActiveWorkout
import app.shag.data.HourlySteps
import app.shag.data.Workout
import app.shag.tracker.LiveState
import app.shag.tracker.StepTrackerService
import app.shag.util.dayTitle
import app.shag.util.grouped
import app.shag.util.monthYear
import app.shag.util.plural
import app.shag.util.startMillis
import app.shag.util.toLocalDate
import app.shag.util.toLocalDateTime
import app.shag.util.todayFlow
import app.shag.util.weekRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class TodayUi(
    val date: LocalDate = LocalDate.now(),
    val steps: Int = 0,
    val goal: Int = 10_000,
    val strideCm: Int = 72,
    val week: List<Int> = List(7) { 0 },
    val todayIndex: Int = 0,
)

enum class Period(val title: String) { DAY("День"), WEEK("Неделя"), MONTH("Месяц") }

data class HistoryUi(
    val period: Period = Period.WEEK,
    val offset: Int = 0,
    val title: String = "",
    val total: Long = 0,
    val values: List<Int> = emptyList(),
    val labels: List<String> = emptyList(),
    val highlightIndex: Int? = null,
    val futureFrom: Int? = null,
    /** Цель на один столбик; для дня (по часам) — null. */
    val barGoal: Int? = null,
    val tile1: Pair<String, String> = "—" to "",
    val tile2: Pair<String, String> = "—" to "",
    val strideCm: Int = 72,
    val workouts: List<Workout> = emptyList(),
)

data class ProfileUi(
    val totalSteps: Long = 0,
    val totalKm: Double = 0.0,
    val since: LocalDate? = null,
    val activeDays: Int = 0,
    val bestDay: Pair<LocalDate, Long>? = null,
    val streak: Int = 0,
    val avg30: Long = 0,
    val workoutCount: Int = 0,
    val workoutTimeMs: Long = 0,
    val workoutSteps: Long = 0,
    val workoutKm: Double = 0.0,
    val longestWorkout: Workout? = null,
    val goal: Int = 10_000,
    val strideCm: Int = 72,
)

data class WorkoutSummary(val workout: Workout, val daySteps: Int, val goal: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = application.app.repository
    private val prefs = application.app.prefs

    val goal: StateFlow<Int> = prefs.goal
    val strideCm: StateFlow<Int> = prefs.strideCm
    val activeWorkout: StateFlow<ActiveWorkout?> = LiveState.workout
    val sensorAvailable: StateFlow<Boolean> = LiveState.sensorAvailable

    private val today = todayFlow().stateIn(viewModelScope, SharingStarted.Eagerly, LocalDate.now())

    val todayUi: StateFlow<TodayUi> = today.flatMapLatest { date ->
        val monday = date.with(DayOfWeek.MONDAY)
        combine(
            repo.hours(monday.startMillis(), monday.plusDays(7).startMillis()),
            prefs.goal,
            prefs.strideCm,
        ) { hours, goal, stride ->
            val week = bucketByDay(hours, monday, 7)
            val idx = ChronoUnit.DAYS.between(monday, date).toInt()
            TodayUi(date, week[idx], goal, stride, week, idx)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUi())

    // ---------- История ----------

    private val historyQuery = MutableStateFlow(Period.WEEK to 0)

    fun setPeriod(period: Period) {
        historyQuery.value = period to 0
    }

    fun shiftPeriod(delta: Int) {
        val (p, o) = historyQuery.value
        historyQuery.value = p to (o + delta).coerceAtMost(0)
    }

    val historyUi: StateFlow<HistoryUi> = combine(historyQuery, today) { q, d -> Triple(q.first, q.second, d) }
        .flatMapLatest { (period, offset, date) ->
            val (from, days) = when (period) {
                Period.DAY -> date.plusDays(offset.toLong()) to 1
                Period.WEEK -> date.with(DayOfWeek.MONDAY).plusWeeks(offset.toLong()) to 7
                Period.MONTH -> date.withDayOfMonth(1).plusMonths(offset.toLong()).let { it to it.lengthOfMonth() }
            }
            val fromMs = from.startMillis()
            val toMs = from.plusDays(days.toLong()).startMillis()
            combine(repo.hours(fromMs, toMs), repo.workouts(fromMs, toMs), prefs.goal, prefs.strideCm) { hours, workouts, goal, stride ->
                buildHistory(period, offset, date, from, days, hours, workouts, goal, stride)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    private fun buildHistory(
        period: Period, offset: Int, today: LocalDate, from: LocalDate, days: Int,
        hours: List<HourlySteps>, workouts: List<Workout>, goal: Int, stride: Int,
    ): HistoryUi {
        if (period == Period.DAY) {
            val sums = LongArray(24)
            hours.forEach { sums[it.hourStart.toLocalDateTime().hour] += it.steps }
            val values = sums.map { it.clampToInt() }
            val nowHour = LocalDateTime.now().hour
            val isToday = from == today
            val total = sums.sum()
            val peak = values.indices.maxByOrNull { values[it] } ?: 0
            return HistoryUi(
                period = period, offset = offset,
                title = when (offset) { 0 -> "Сегодня"; -1 -> "Вчера"; else -> from.dayTitle() },
                total = total, values = values,
                labels = List(24) { if (it % 6 == 0) "%02d".format(it) else "" },
                highlightIndex = if (isToday) nowHour else null,
                futureFrom = if (isToday) nowHour + 1 else null,
                barGoal = null,
                tile1 = (if (total > 0) "%02d:00".format(peak) else "—") to "самый активный час",
                tile2 = workouts.size.toString() to plural(workouts.size, "тренировка", "тренировки", "тренировок"),
                strideCm = stride, workouts = workouts,
            )
        }

        val values = bucketByDay(hours, from, days)
        val todayIdx = ChronoUnit.DAYS.between(from, today).toInt()
        val containsToday = todayIdx in 0 until days
        val elapsed = if (containsToday) todayIdx + 1 else days
        val total = values.sumOf { it.toLong() }
        val met = values.take(elapsed).count { it >= goal }
        val labels = if (period == Period.WEEK) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        } else {
            List(days) { if (it == 0 || (it + 1) % 5 == 0) (it + 1).toString() else "" }
        }
        return HistoryUi(
            period = period, offset = offset,
            title = if (period == Period.WEEK) weekRange(from) else from.monthYear(),
            total = total, values = values, labels = labels,
            highlightIndex = if (containsToday) todayIdx else null,
            futureFrom = if (containsToday) todayIdx + 1 else null,
            barGoal = goal,
            tile1 = (total / elapsed).grouped() to "в среднем за день",
            tile2 = met.toString() to "${plural(met, "день", "дня", "дней")} с целью из $elapsed",
            strideCm = stride, workouts = workouts,
        )
    }

    private fun bucketByDay(hours: List<HourlySteps>, from: LocalDate, days: Int): List<Int> {
        val out = LongArray(days)
        hours.forEach {
            val idx = ChronoUnit.DAYS.between(from, it.hourStart.toLocalDate()).toInt()
            if (idx in 0 until days) out[idx] += it.steps
        }
        return out.map { it.clampToInt() }
    }

    // ---------- Тренировки ----------

    val recentWorkouts: StateFlow<List<Workout>> = repo.recentWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val workoutCount: StateFlow<Int> = repo.workoutCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val summaryId = MutableStateFlow<Long?>(null)

    val summary: StateFlow<WorkoutSummary?> = summaryId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repo.workout(id) }
        .flatMapLatest { w ->
            if (w == null) {
                flowOf(null)
            } else {
                val day = w.startedAt.toLocalDate()
                combine(
                    repo.hours(day.startMillis(), day.plusDays(1).startMillis()).map { h -> h.sumOf { it.steps } },
                    prefs.goal,
                ) { daySteps, goal -> WorkoutSummary(w, daySteps, goal) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Сервис сообщает id сохранённой тренировки — показываем её итог
        viewModelScope.launch {
            LiveState.finishedWorkoutId.filterNotNull().collect { id ->
                summaryId.value = id
                LiveState.finishedWorkoutId.value = null
            }
        }
    }

    fun openWorkout(id: Long) {
        summaryId.value = id
    }

    fun closeSummary() {
        summaryId.value = null
    }

    fun startWorkout() {
        summaryId.value = null
        StepTrackerService.start(getApplication(), StepTrackerService.ACTION_START_WORKOUT)
    }

    fun stopWorkout() {
        StepTrackerService.start(getApplication(), StepTrackerService.ACTION_STOP_WORKOUT)
    }

    fun saveSettings(goal: Int, strideCm: Int) {
        prefs.setGoal(goal)
        prefs.setStride(strideCm)
    }

    fun seedDemo() {
        viewModelScope.launch(Dispatchers.IO) { repo.seedDemo() }
    }

    // ---------- Профиль ----------

    val devMode: StateFlow<Boolean> = prefs.devMode

    val profileUi: StateFlow<ProfileUi> = combine(
        repo.allHours(), repo.allWorkouts(), today, prefs.goal, prefs.strideCm,
    ) { hours, workouts, date, goal, stride ->
        buildProfile(hours, workouts, date, goal, stride)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUi())

    private fun buildProfile(
        hours: List<HourlySteps>, workouts: List<Workout>, today: LocalDate, goal: Int, stride: Int,
    ): ProfileUi {
        val byDay = sortedMapOf<LocalDate, Long>()
        hours.forEach { byDay.merge(it.hourStart.toLocalDate(), it.steps.toLong(), Long::plus) }
        val active = byDay.filterValues { it > 0 }
        val total = byDay.values.sum()

        // Серия: подряд идущие дни с выполненной целью; сегодняшний день не рвёт серию, пока не кончился
        var streak = 0
        var d = if ((byDay[today] ?: 0) >= goal) today else today.minusDays(1)
        while ((byDay[d] ?: 0) >= goal) {
            streak++
            d = d.minusDays(1)
        }

        val since = active.keys.firstOrNull()
        val avgFrom = listOfNotNull(since, today.minusDays(29)).maxOrNull() ?: today
        val avgDays = (ChronoUnit.DAYS.between(avgFrom, today) + 1).coerceAtLeast(1)
        val avgSum = byDay.filterKeys { it in avgFrom..today }.values.sum()

        return ProfileUi(
            totalSteps = total,
            totalKm = total * stride / 100_000.0,
            since = since,
            activeDays = active.size,
            bestDay = active.maxByOrNull { it.value }?.toPair(),
            streak = streak,
            avg30 = avgSum / avgDays,
            workoutCount = workouts.size,
            workoutTimeMs = workouts.sumOf { it.durationMs },
            workoutSteps = workouts.sumOf { it.steps.toLong() },
            workoutKm = workouts.sumOf { it.distanceKm(stride) },
            longestWorkout = workouts.maxByOrNull { it.durationMs },
            goal = goal,
            strideCm = stride,
        )
    }

    fun setDevMode(enabled: Boolean) = prefs.setDevMode(enabled)

    // ---------- Ручные записи и тестовые данные ----------

    fun saveManualWorkout(old: Workout?, new: Workout) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = repo.saveManualWorkout(old, new)
            if (old != null) summaryId.value = id
        }
    }

    fun deleteWorkout(workout: Workout) {
        summaryId.value = null
        viewModelScope.launch(Dispatchers.IO) { repo.deleteWorkout(workout) }
    }

    fun setDaySteps(date: LocalDate, steps: Int) {
        viewModelScope.launch(Dispatchers.IO) { repo.setDaySteps(date, steps) }
    }

    fun wipeAll() {
        summaryId.value = null
        viewModelScope.launch(Dispatchers.IO) { repo.wipeAll() }
    }
}

private fun Long.clampToInt(): Int = coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
