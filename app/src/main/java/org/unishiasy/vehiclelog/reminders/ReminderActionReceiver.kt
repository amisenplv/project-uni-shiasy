package org.unishiasy.vehiclelog.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.VehicleLedgerApplication

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val reminderIdRaw = intent.getStringExtra(NotificationChannels.EXTRA_REMINDER_ID) ?: return
        val vehicleId = intent.getStringExtra(NotificationChannels.EXTRA_VEHICLE_ID) ?: return
        val reminderId = runCatching { UUID.fromString(reminderIdRaw) }.getOrNull() ?: return
        val app = context.applicationContext as? VehicleLedgerApplication ?: return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    NotificationChannels.ACTION_COMPLETE_REMINDER -> {
                        app.container.reminderRepository.complete(vehicleId, reminderId)
                        app.container.reminderNotifications.refreshGroupSummary()
                    }
                    NotificationChannels.ACTION_SNOOZE_REMINDER -> {
                        app.container.reminderNotifications.snoozeUntilTomorrow(reminderId)
                        app.container.reminderNotifications.refreshGroupSummary()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
