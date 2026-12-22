package org.unishiasy.vehiclelog.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.ReminderUrgency
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.AppearancePreferences
import org.unishiasy.vehiclelog.ui.settings.LocaleContextWrapper

internal data class ReminderNotificationPayload(
    val reminderId: String,
    val vehicleId: String,
    val vehicleLabel: String,
    val title: String,
    val contentTitle: String,
    val contentText: String,
    val urgency: ReminderUrgency = ReminderUrgency.DUE,
)

internal class NotificationChannels(
    private val context: Context,
    private val tagPrefix: String = "date-reminder:",
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    private fun localizedContext(language: AppLanguage = AppearancePreferences.readLanguage(context)): Context =
        LocaleContextWrapper.wrap(context, language)

    fun ensureChannels() {
        val loc = localizedContext()
        manager.createNotificationChannel(
            NotificationChannel(
                DATE_CHANNEL,
                loc.getString(R.string.reminder_notification_channel),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = loc.getString(R.string.reminder_notification_channel_description)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                APPROACHING_CHANNEL,
                loc.getString(R.string.reminder_notification_approaching_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = loc.getString(R.string.reminder_notification_approaching_channel_description)
            },
        )
    }

    fun available(channelId: String = DATE_CHANNEL): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun anyChannelAvailable(): Boolean = available(DATE_CHANNEL) || available(APPROACHING_CHANNEL)

    fun post(reminderId: String, title: String): Boolean {
        val loc = localizedContext()
        return post(
            ReminderNotificationPayload(
                reminderId = reminderId,
                vehicleId = "",
                vehicleLabel = "",
                title = title,
                contentTitle = loc.getString(R.string.reminder_notification_due),
                contentText = title,
                urgency = ReminderUrgency.DUE,
            ),
        )
    }

    fun post(payload: ReminderNotificationPayload): Boolean {
        ensureChannels()
        val channelId = if (payload.urgency == ReminderUrgency.APPROACHING) APPROACHING_CHANNEL else DATE_CHANNEL
        if (!available(channelId)) return false

        val requestCode = payload.reminderId.hashCode()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (payload.vehicleId.isNotBlank()) {
                putExtra(EXTRA_OPEN_REMINDERS_VEHICLE_ID, payload.vehicleId)
            }
        }
        val openApp = PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val builder = Notification.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_farmoon_brand)
            .setColor(BRAND_ACCENT_COLOR)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentTitle(payload.contentTitle)
            .setContentText(payload.contentText)
            .setStyle(Notification.BigTextStyle().bigText(payload.contentText))
            .setContentIntent(openApp)
            .setGroup(GROUP_KEY)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)

        if (payload.vehicleLabel.isNotBlank()) {
            builder.setSubText(payload.vehicleLabel)
        }

        if (payload.vehicleId.isNotBlank()) {
            val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_COMPLETE_REMINDER
                putExtra(EXTRA_REMINDER_ID, payload.reminderId)
                putExtra(EXTRA_VEHICLE_ID, payload.vehicleId)
            }
            val donePendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode xor 0x1A2B,
                doneIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val loc = localizedContext()
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_check),
                    loc.getString(R.string.reminder_notification_action_done),
                    donePendingIntent,
                ).build(),
            )

            val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_SNOOZE_REMINDER
                putExtra(EXTRA_REMINDER_ID, payload.reminderId)
                putExtra(EXTRA_VEHICLE_ID, payload.vehicleId)
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode xor 0x3C4D,
                snoozeIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_clock),
                    loc.getString(R.string.reminder_notification_action_snooze),
                    snoozePendingIntent,
                ).build(),
            )
        }

        return try {
            manager.notify(tag(payload.reminderId), NOTIFICATION_ID, builder.build())
            available(channelId)
        } catch (_: SecurityException) {
            false
        }
    }

    fun updateGroupSummary(activeLines: List<String>) {
        val summaryChannel = when {
            available(DATE_CHANNEL) -> DATE_CHANNEL
            available(APPROACHING_CHANNEL) -> APPROACHING_CHANNEL
            else -> null
        }
        if (activeLines.size < 2 || summaryChannel == null) {
            manager.cancel(SUMMARY_NOTIFICATION_ID)
            return
        }
        ensureChannels()
        val openApp = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val language = AppearancePreferences.readLanguage(context)
        val loc = localizedContext(language)
        val summaryTitle = loc.getString(
            R.string.reminder_notification_group_summary_title,
            AppFormatters.formatDigits(activeLines.size, language),
        )
        val inbox = Notification.InboxStyle().setBigContentTitle(summaryTitle)
        activeLines.take(5).forEach(inbox::addLine)
        val summary = Notification.Builder(context, summaryChannel)
            .setSmallIcon(R.drawable.ic_farmoon_brand)
            .setColor(BRAND_ACCENT_COLOR)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentTitle(summaryTitle)
            .setContentText(activeLines.first())
            .setStyle(inbox)
            .setContentIntent(openApp)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
        try {
            manager.notify(SUMMARY_NOTIFICATION_ID, summary)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; ignore safely.
        }
    }

    fun postTestNotification(): Boolean {
        ensureChannels()
        if (!available(DATE_CHANNEL)) return false
        val openApp = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val loc = localizedContext()
        val title = loc.getString(R.string.reminder_notification_test_title)
        val body = loc.getString(R.string.reminder_notification_test_body)
        return try {
            manager.notify(
                TEST_NOTIFICATION_ID,
                Notification.Builder(context, DATE_CHANNEL)
                    .setSmallIcon(R.drawable.ic_farmoon_brand)
                    .setColor(BRAND_ACCENT_COLOR)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setSubText(loc.getString(R.string.app_name))
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(Notification.BigTextStyle().bigText(body))
                    .setContentIntent(openApp)
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .build(),
            )
            available(DATE_CHANNEL)
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(reminderId: String) {
        manager.cancel(tag(reminderId), NOTIFICATION_ID)
        if ((activeReminderIds() - reminderId).size < 2) {
            manager.cancel(SUMMARY_NOTIFICATION_ID)
        }
    }

    fun cancelAll() {
        activeReminderIds().forEach { manager.cancel(tag(it), NOTIFICATION_ID) }
        manager.cancel(SUMMARY_NOTIFICATION_ID)
    }

    fun activeReminderIds(): Set<String> = manager.activeNotifications
        .filter { it.id == NOTIFICATION_ID && it.tag?.startsWith(tagPrefix) == true }
        .mapTo(mutableSetOf()) { it.tag.removePrefix(tagPrefix) }

    private fun tag(reminderId: String) = tagPrefix + reminderId

    companion object {
        const val DATE_CHANNEL = "date_reminders"
        const val APPROACHING_CHANNEL = "approaching_reminders"
        const val GROUP_KEY = "farmoon_reminders_group"
        const val EXTRA_OPEN_REMINDERS_VEHICLE_ID = "org.unishiasy.vehiclelog.extra.OPEN_REMINDERS_VEHICLE_ID"
        const val EXTRA_REMINDER_ID = "org.unishiasy.vehiclelog.extra.REMINDER_ID"
        const val EXTRA_VEHICLE_ID = "org.unishiasy.vehiclelog.extra.VEHICLE_ID"
        const val ACTION_COMPLETE_REMINDER = "org.unishiasy.vehiclelog.action.COMPLETE_REMINDER"
        const val ACTION_SNOOZE_REMINDER = "org.unishiasy.vehiclelog.action.SNOOZE_REMINDER"
        private const val BRAND_ACCENT_COLOR = 0xFF00B894.toInt()
        private const val NOTIFICATION_ID = 1
        private const val SUMMARY_NOTIFICATION_ID = 2
        private const val TEST_NOTIFICATION_ID = 99
    }
}
