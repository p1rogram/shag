package app.shag.data

import android.content.Context
import app.shag.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Идущая тренировка: время старта и шаги, накопленные с этого момента. */
data class ActiveWorkout(val startedAt: Long, val steps: Int)

/**
 * Настройки и состояние трекера. Хранится в SharedPreferences, чтобы пережить
 * перезапуск процесса или телефона посреди тренировки.
 */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("shag", Context.MODE_PRIVATE)

    private val _goal = MutableStateFlow(sp.getInt(KEY_GOAL, 10_000))
    val goal: StateFlow<Int> = _goal.asStateFlow()

    private val _strideCm = MutableStateFlow(sp.getInt(KEY_STRIDE, 72))
    val strideCm: StateFlow<Int> = _strideCm.asStateFlow()

    private val _devMode = MutableStateFlow(BuildConfig.DEBUG && sp.getBoolean(KEY_DEV_MODE, false))
    val devMode: StateFlow<Boolean> = _devMode.asStateFlow()

    fun setDevMode(value: Boolean) {
        if (!BuildConfig.DEBUG) return
        sp.edit().putBoolean(KEY_DEV_MODE, value).apply()
        _devMode.value = value
    }

    fun setGoal(value: Int) {
        sp.edit().putInt(KEY_GOAL, value).apply()
        _goal.value = value
    }

    fun setStride(value: Int) {
        sp.edit().putInt(KEY_STRIDE, value).apply()
        _strideCm.value = value
    }

    /** Последнее показание TYPE_STEP_COUNTER (накопительное с загрузки), -1 — ещё не было. */
    var lastCounter: Long
        get() = sp.getLong(KEY_LAST_COUNTER, -1L)
        set(value) = sp.edit().putLong(KEY_LAST_COUNTER, value).apply()

    var activeWorkout: ActiveWorkout?
        get() {
            val start = sp.getLong(KEY_WORKOUT_START, 0L)
            return if (start > 0) ActiveWorkout(start, sp.getInt(KEY_WORKOUT_STEPS, 0)) else null
        }
        set(value) {
            sp.edit().apply {
                if (value == null) {
                    remove(KEY_WORKOUT_START)
                    remove(KEY_WORKOUT_STEPS)
                } else {
                    putLong(KEY_WORKOUT_START, value.startedAt)
                    putInt(KEY_WORKOUT_STEPS, value.steps)
                }
            }.apply()
        }

    private companion object {
        const val KEY_GOAL = "goal"
        const val KEY_STRIDE = "stride_cm"
        const val KEY_DEV_MODE = "dev_mode"
        const val KEY_LAST_COUNTER = "last_counter"
        const val KEY_WORKOUT_START = "workout_start"
        const val KEY_WORKOUT_STEPS = "workout_steps"
    }
}
