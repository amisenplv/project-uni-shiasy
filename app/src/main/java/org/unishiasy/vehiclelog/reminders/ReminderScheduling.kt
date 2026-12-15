package org.unishiasy.vehiclelog.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

internal class ReminderScheduling(private val context: Context) {
    fun update(enabled: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (!enabled) {
            manager.cancelUniqueWork(PERIODIC_WORK)
            manager.cancelUniqueWork(RECONCILE_WORK)
            return
        }
        val periodicInput = Data.Builder()
            .putBoolean(ReminderWorker.KEY_RESPECT_QUIET_HOURS, true)
            .build()
        manager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .setInputData(periodicInput)
                .build(),
        )
        val immediateInput = Data.Builder()
            .putBoolean(ReminderWorker.KEY_RESPECT_QUIET_HOURS, false)
            .build()
        manager.enqueueUniqueWork(
            RECONCILE_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInputData(immediateInput)
                .build(),
        )
    }

    companion object {
        const val PERIODIC_WORK = "date-reminders-periodic"
        const val RECONCILE_WORK = "date-reminders-reconcile"
    }
}
