package app.shag.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Шаги за один час. [hourStart] — начало часа (epoch millis, локальная зона). */
@Entity(tableName = "hourly_steps")
data class HourlySteps(
    @PrimaryKey val hourStart: Long,
    val steps: Int,
)

@Entity(tableName = "workouts")
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val steps: Int,
    /** Расстояние, введённое вручную (режим разработчика); null — считаем по длине шага. */
    val distanceM: Int? = null,
    /** Забег добавлен вручную, и его шаги разложены в почасовую статистику. */
    @ColumnInfo(defaultValue = "0") val manual: Boolean = false,
) {
    val durationMs: Long get() = (endedAt - startedAt).coerceAtLeast(0)

    fun distanceKm(strideCm: Int): Double = distanceM?.div(1000.0) ?: (steps * strideCm / 100_000.0)
}

@Dao
interface StepDao {
    @Query("INSERT OR IGNORE INTO hourly_steps(hourStart, steps) VALUES (:hourStart, 0)")
    suspend fun ensureHour(hourStart: Long)

    @Query("UPDATE hourly_steps SET steps = steps + :delta WHERE hourStart = :hourStart")
    suspend fun incrementHour(hourStart: Long, delta: Int)

    @Transaction
    suspend fun addSteps(hourStart: Long, delta: Int) {
        ensureHour(hourStart)
        incrementHour(hourStart, delta)
    }

    @Query("SELECT * FROM hourly_steps WHERE hourStart >= :from AND hourStart < :to ORDER BY hourStart")
    fun hours(from: Long, to: Long): Flow<List<HourlySteps>>

    @Query("SELECT * FROM hourly_steps ORDER BY hourStart")
    fun allHours(): Flow<List<HourlySteps>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putHours(hours: List<HourlySteps>)

    @Query("DELETE FROM hourly_steps WHERE hourStart >= :from AND hourStart < :to")
    suspend fun deleteHours(from: Long, to: Long)

    @Query("DELETE FROM hourly_steps")
    suspend fun deleteAllHours()

    @Insert
    suspend fun insertWorkout(workout: Workout): Long

    @Update
    suspend fun updateWorkout(workout: Workout)

    @Delete
    suspend fun deleteWorkout(workout: Workout)

    @Query("DELETE FROM workouts")
    suspend fun deleteAllWorkouts()

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun workout(id: Long): Flow<Workout?>

    @Query("SELECT * FROM workouts ORDER BY startedAt DESC LIMIT :limit")
    fun recentWorkouts(limit: Int): Flow<List<Workout>>

    @Query("SELECT * FROM workouts ORDER BY startedAt DESC")
    fun allWorkouts(): Flow<List<Workout>>

    @Query("SELECT COUNT(*) FROM workouts")
    fun workoutCount(): Flow<Int>

    @Query("SELECT * FROM workouts WHERE startedAt >= :from AND startedAt < :to ORDER BY startedAt DESC")
    fun workouts(from: Long, to: Long): Flow<List<Workout>>
}

@Database(entities = [HourlySteps::class, Workout::class], version = 2, exportSchema = false)
abstract class StepDatabase : RoomDatabase() {
    abstract fun dao(): StepDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workouts ADD COLUMN distanceM INTEGER")
                db.execSQL("ALTER TABLE workouts ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): StepDatabase =
            Room.databaseBuilder(context, StepDatabase::class.java, "steps.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
