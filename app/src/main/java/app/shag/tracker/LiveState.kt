package app.shag.tracker

import app.shag.data.ActiveWorkout
import kotlinx.coroutines.flow.MutableStateFlow

/** Живое состояние трекера, общее для сервиса и UI внутри одного процесса. */
object LiveState {
    /** Идущая тренировка или null. */
    val workout = MutableStateFlow<ActiveWorkout?>(null)

    /** Есть ли на устройстве датчик шагов. */
    val sensorAvailable = MutableStateFlow(true)

    /** id только что завершённой тренировки — UI показывает её итог и сбрасывает в null. */
    val finishedWorkoutId = MutableStateFlow<Long?>(null)
}
