package org.unishiasy.vehiclelog.ui.reminders

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.reminders.NotificationChannels

@Composable
internal fun ReminderNotificationOptions(notifications: ReminderNotifications, reconcile: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(notifications.optedIn()) }
    var allowed by remember { mutableStateOf(notifications.systemAllowsNotifications()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var testFeedbackRes by remember { mutableStateOf<Int?>(null) }
    var testFeedbackError by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = notifications.systemAllowsNotifications()
        reconcile()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = notifications.optedIn()
        allowed = notifications.systemAllowsNotifications()
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.reminder_notification_channel), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.reminder_notification_explanation), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(when {
                !enabled -> R.string.reminder_notification_off
                !allowed -> R.string.reminder_notification_blocked
                else -> R.string.reminder_notification_on
            }))
            if (failed) Text(stringResource(R.string.reminder_write_failed), color = MaterialTheme.colorScheme.error)
            testFeedbackRes?.let { resId ->
                Text(
                    text = stringResource(resId),
                    color = if (testFeedbackError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("settingsTestNotificationFeedback"),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        saving = true
                        failed = false
                        testFeedbackRes = null
                        val requested = !enabled
                        scope.launch {
                            val saved = notifications.setOptedIn(requested)
                            enabled = notifications.optedIn()
                            allowed = notifications.systemAllowsNotifications()
                            saving = false
                            failed = !saved
                            if (saved && requested && Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = VehicleLogShapes.medium,
                    enabled = !saving,
                ) {
                    Text(stringResource(if (enabled) R.string.reminder_notification_disable else R.string.reminder_notification_enable))
                }
                OutlinedButton(
                    onClick = {
                        val sent = notifications.postTestNotification()
                        allowed = notifications.systemAllowsNotifications()
                        testFeedbackRes = if (sent) {
                            R.string.reminder_notification_test_sent
                        } else {
                            R.string.reminder_notification_test_blocked
                        }
                        testFeedbackError = !sent
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsTestNotification"),
                    shape = VehicleLogShapes.medium,
                    enabled = !saving,
                ) {
                    Text(stringResource(R.string.reminder_notification_test_button))
                }
            }
            TextButton(
                onClick = {
                    notifications.ensureChannels()
                    val channel = context.getSystemService(NotificationManager::class.java)
                        .getNotificationChannel(NotificationChannels.DATE_CHANNEL)
                    val action = if (channel?.importance == NotificationManager.IMPORTANCE_NONE) {
                        Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                    } else {
                        Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    }
                    context.startActivity(
                        Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationChannels.DATE_CHANNEL),
                    )
                },
                modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp).testTag("settingsSystemNotifications"),
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
            ) {
                Text(
                    stringResource(
                        if (enabled && !allowed) R.string.reminder_notification_settings
                        else R.string.reminder_notification_system_settings,
                    ),
                )
            }
            Text(
                text = stringResource(R.string.reminder_battery_guidance),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settingsBatteryGuidance"),
            )
            TextButton(
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        // Safe no-op if device lacks a settings activity handler.
                    }
                },
                modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp).testTag("settingsBatteryAppSettings"),
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.reminder_battery_app_settings))
            }
        }
    }
}
