package app.shag.tracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** После перезагрузки или обновления приложения снова запускает подсчёт шагов. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                StepTrackerService.start(context)
        }
    }
}
