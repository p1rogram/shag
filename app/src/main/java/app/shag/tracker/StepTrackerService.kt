package app.shag.tracker

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.shag.MainActivity
import app.shag.R
import app.shag.ShagApp
import app.shag.app
import app.shag.data.ActiveWorkout
import app.shag.data.Workout
import app.shag.util.grouped
import app.shag.util.startMillis
import app.shag.util.stepsWord
import app.shag.util.todayFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground-сервис, который постоянно слушает аппаратный датчик шагов.
 *
 * Каждое приращение шагов пишется в почасовую таблицу, а во время тренировки
 * ещё и копится в [LiveState.workout]. Датчик TYPE_STEP_COUNTER работает в
 * сопроцессоре и почти не тратит батарею; пока экран выключен, события
 * копятся в его буфере и приходят пачкой при пробуждении.
 */
class StepTrackerService : Service(), SensorEventListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var sensorManager: SensorManager
    private var sensor: Sensor? = null
    private var stopping = false

    private val prefs get() = app.prefs
    private val repository get() = app.repository

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!startInForeground(buildNotification(0, LiveState.workout.value))) return

        sensorManager = getSystemService(SensorManager::class.java)
        sensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        LiveState.sensorAvailable.value = sensor != null
        val s = sensor
        if (s == null) {
            stopSelf()
            return
        }
        sensorManager.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL)
        observeNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Каждый startForegroundService() обязан закончиться startForeground()
        if (!startInForeground(buildNotification(0, LiveState.workout.value))) return START_NOT_STICKY
        if (sensor == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_START_WORKOUT -> startWorkout()
            ACTION_STOP_WORKOUT -> stopWorkout()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (::sensorManager.isInitialized) sensorManager.unregisterListener(this)
        scope.cancel()
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val delta = when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val value = event.values[0].toLong()
                val last = prefs.lastCounter
                prefs.lastCounter = value
                when {
                    last < 0 -> 0L          // первое показание — только запоминаем базу
                    value < last -> value   // телефон перезагрузился, счётчик начался с нуля
                    else -> value - last
                }.toInt()
            }
            Sensor.TYPE_STEP_DETECTOR -> event.values.size.coerceAtLeast(1)
            else -> 0
        }
        if (delta <= 0) return

        val at = eventWallTime(event.timestamp)
        scope.launch(Dispatchers.IO) { repository.addSteps(at, delta) }

        LiveState.workout.value?.let { w ->
            val updated = w.copy(steps = w.steps + delta)
            LiveState.workout.value = updated
            prefs.activeWorkout = updated
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startWorkout() {
        if (LiveState.workout.value != null) return
        val workout = ActiveWorkout(startedAt = System.currentTimeMillis(), steps = 0)
        prefs.activeWorkout = workout
        LiveState.finishedWorkoutId.value = null
        LiveState.workout.value = workout
    }

    private fun stopWorkout() {
        if (LiveState.workout.value == null || stopping) return
        stopping = true
        val endedAt = System.currentTimeMillis()
        // Просим датчик отдать накопленные события, и ждём их секунду
        sensor?.let { sensorManager.flush(this) }
        scope.launch {
            delay(1000)
            val w = LiveState.workout.value
            if (w != null) {
                val id = withContext(Dispatchers.IO) {
                    repository.saveWorkout(Workout(startedAt = w.startedAt, endedAt = endedAt, steps = w.steps))
                }
                prefs.activeWorkout = null
                LiveState.workout.value = null
                LiveState.finishedWorkoutId.value = id
            }
            stopping = false
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeNotification() {
        val todaySteps = todayFlow()
            .flatMapLatest { day -> repository.hours(day.startMillis(), day.plusDays(1).startMillis()) }
            .map { hours -> hours.sumOf { it.steps } }
        scope.launch {
            combine(todaySteps, LiveState.workout, prefs.goal) { today, workout, _ -> today to workout }
                .conflate()
                .collect { (today, workout) ->
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIFICATION_ID, buildNotification(today, workout))
                    delay(2000) // не чаще раза в 2 секунды
                }
        }
    }

    /** Время события датчика (наносекунды с загрузки) → настенное время. */
    private fun eventWallTime(timestampNanos: Long): Long {
        val now = System.currentTimeMillis()
        val ageMs = (SystemClock.elapsedRealtimeNanos() - timestampNanos) / 1_000_000
        return if (ageMs in 0..6 * 3_600_000L) now - ageMs else now
    }

    private fun startInForeground(notification: Notification): Boolean = try {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        true
    } catch (e: Exception) {
        // Нет разрешения на физическую активность или старт из фона запрещён
        Log.w(TAG, "Cannot start in foreground", e)
        stopSelf()
        false
    }

    private fun buildNotification(todaySteps: Int, workout: ActiveWorkout?): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_WORKOUT, workout != null)
        val open = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, ShagApp.CHANNEL_TRACKER)
            .setSmallIcon(R.drawable.ic_stat_steps)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (workout != null) {
            val stop = PendingIntent.getForegroundService(
                this, 1,
                Intent(this, StepTrackerService::class.java).setAction(ACTION_STOP_WORKOUT),
                PendingIntent.FLAG_IMMUTABLE,
            )
            builder
                .setContentTitle("Тренировка · ${workout.steps.grouped()} ${stepsWord(workout.steps)}")
                .setContentText("За день — ${todaySteps.grouped()}")
                .setShowWhen(true)
                .setWhen(workout.startedAt)
                .setUsesChronometer(true)
                .addAction(0, "Стоп", stop)
        } else {
            builder
                .setContentTitle("${todaySteps.grouped()} ${stepsWord(todaySteps)} сегодня")
                .setContentText("Цель — ${prefs.goal.value.grouped()}")
                .setShowWhen(false)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "StepTracker"
        private const val NOTIFICATION_ID = 1
        const val ACTION_START_WORKOUT = "app.shag.action.START_WORKOUT"
        const val ACTION_STOP_WORKOUT = "app.shag.action.STOP_WORKOUT"
        const val EXTRA_OPEN_WORKOUT = "open_workout"

        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

        /** Запускает (или будит) сервис; [action] — команда тренировки. */
        fun start(context: Context, action: String? = null) {
            if (!hasPermission(context)) return
            try {
                ContextCompat.startForegroundService(
                    context, Intent(context, StepTrackerService::class.java).setAction(action),
                )
            } catch (e: Exception) {
                Log.w(TAG, "Cannot start service", e)
            }
        }
    }
}
