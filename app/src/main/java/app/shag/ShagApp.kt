package app.shag

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import app.shag.data.Prefs
import app.shag.data.StepDatabase
import app.shag.data.StepRepository
import app.shag.tracker.LiveState

class ShagApp : Application() {
    lateinit var repository: StepRepository
        private set
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        repository = StepRepository(StepDatabase.create(this))
        LiveState.workout.value = prefs.activeWorkout

        val channel = NotificationChannel(
            CHANNEL_TRACKER,
            getString(R.string.channel_tracker),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_tracker_desc)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_TRACKER = "tracker"
    }
}

val Context.app: ShagApp get() = applicationContext as ShagApp
