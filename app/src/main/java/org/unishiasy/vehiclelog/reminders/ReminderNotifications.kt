package org.unishiasy.vehiclelog.reminders

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.ReminderUrgency
import org.unishiasy.vehiclelog.data.local.ActiveReminderContext
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.progress
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.AppearancePreferences
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.settings.LocaleContextWrapper

internal enum class RestoreNotificationResult { LedgerPopulated, Reset, CleanupFailed }

internal class ReminderNotifications(
    private val context: Context,
    private val activeDateReminders: suspend () -> List<ReminderEntity>,
    private val clock: Clock = Clock.systemUTC(),
    private val preferencesName: String = "date_reminder_notifications",
    private val onPreferenceChanged: () -> Unit = {},
    private val deliveryDirectory: File = File(context.noBackupFilesDir, "reminder-delivery"),
    private val channels: NotificationChannels = NotificationChannels(context),
    private val activeRemindersWithContext: (suspend () -> List<ActiveReminderContext>)? = null,
    private val thresholdsProvider: () -> ReminderThresholds = { ReminderThresholds() },
    private val languageProvider: () -> AppLanguage = { AppearancePreferences.readLanguage(context) },
    private val calendarProvider: () -> CalendarSystem = { AppearancePreferences.readCalendarSystem(context) },
) {
    private val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    private val delivery = ReminderDeliveryStore(deliveryDirectory)
    private val mutex = Mutex()

    fun optedIn(): Boolean = preferences.getBoolean("enabled", false)

    fun hasShownContextualPrompt(): Boolean = preferences.getBoolean(KEY_CONTEXTUAL_PROMPT_SHOWN, false)

    fun markContextualPromptShown() {
        preferences.edit { putBoolean(KEY_CONTEXTUAL_PROMPT_SHOWN, true) }
    }

    fun systemAllowsNotifications(): Boolean = channels.available()

    fun ensureChannels() = channels.ensureChannels()

    fun postTestNotification(): Boolean = channels.postTestNotification()

    @Suppress("UseKtx") // commit() Boolean return value is required to roll back failed writes.
    suspend fun setOptedIn(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val previous = optedIn()
            if (!preferences.edit().putBoolean("enabled", enabled).commit()) {
                // SharedPreferences updates its in-memory value even when persistence fails.
                preferences.edit { putBoolean("enabled", previous) }
                return@withLock false
            }
            if (enabled) {
                channels.ensureChannels()
            } else {
                channels.cancelAll()
                runCatching { delivery.reset() }
            }
            onPreferenceChanged()
            true
        }
    }

    suspend fun finishAndCancel(id: UUID, finish: suspend () -> Int): Int = mutex.withLock {
        val changed = finish()
        if (changed == 1) {
            channels.cancel(id.toString())
            withContext(Dispatchers.IO + NonCancellable) {
                runCatching { delivery.clearSnooze(id) }
            }
        }
        changed
    }

    suspend fun updateAndResetDelivery(id: UUID, update: suspend () -> Int): Int = mutex.withLock {
        val changed = update()
        if (changed == 1) {
            channels.cancel(id.toString())
            withContext(Dispatchers.IO + NonCancellable) {
                runCatching { delivery.clear(id) }
            }
        }
        changed
    }

    suspend fun snoozeUntilTomorrow(id: UUID) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val tomorrow = JalaliDates.captureDefaultDate(clock).plusDays(1).toString()
            channels.cancel(id.toString())
            withContext(NonCancellable) {
                runCatching {
                    delivery.clear(id)
                    delivery.snoozeUntil(id, tomorrow)
                }
            }
        }
    }

    // Serialize the commit and marker reset with notification posting.
    suspend fun restoreAndReset(
        reconcileSchedule: () -> Unit,
        restore: suspend () -> Boolean,
    ): RestoreNotificationResult = mutex.withLock {
        withContext(Dispatchers.IO + NonCancellable) {
            if (!restore()) return@withContext RestoreNotificationResult.LedgerPopulated
            try {
                channels.cancelAll()
                delivery.reset()
                reconcileSchedule()
                RestoreNotificationResult.Reset
            } catch (_: IOException) {
                RestoreNotificationResult.CleanupFailed
            } catch (_: SecurityException) {
                RestoreNotificationResult.CleanupFailed
            } catch (_: IllegalStateException) {
                RestoreNotificationResult.CleanupFailed
            }
        }
    }

    suspend fun clearAllAndReset(
        reconcileSchedule: () -> Unit,
        wipe: suspend () -> Unit,
    ): RestoreNotificationResult = mutex.withLock {
        withContext(Dispatchers.IO + NonCancellable) {
            wipe()
            try {
                channels.cancelAll()
                delivery.reset()
                reconcileSchedule()
                RestoreNotificationResult.Reset
            } catch (_: IOException) {
                RestoreNotificationResult.CleanupFailed
            } catch (_: SecurityException) {
                RestoreNotificationResult.CleanupFailed
            } catch (_: IllegalStateException) {
                RestoreNotificationResult.CleanupFailed
            }
        }
    }

    suspend fun clearForReminders(ids: List<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        mutex.withLock {
            withContext(NonCancellable) {
                ids.forEach { rawId ->
                    channels.cancel(rawId)
                    runCatching { UUID.fromString(rawId) }.getOrNull()?.let { uuid ->
                        runCatching { delivery.clear(uuid) }
                        runCatching { delivery.clearSnooze(uuid) }
                    }
                }
            }
        }
        refreshGroupSummary()
    }

    suspend fun reconcile(respectQuietHours: Boolean = false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!optedIn() || !channels.anyChannelAvailable()) {
                channels.cancelAll()
                runCatching { delivery.reset() }
                return@withLock
            }
            resetDeliveryIfDeviceRebooted()
            val today = JalaliDates.captureDefaultDate(clock)
            val thresholds = thresholdsProvider()
            val candidates = activeRemindersWithContext?.invoke()
                ?: activeDateReminders().map { ActiveReminderContext(it, "", null) }

            val actionable = candidates.mapNotNull { item ->
                val progress = item.reminder.progress(today, item.currentMileageKm, thresholds) ?: return@mapNotNull null
                if (progress.urgency == ReminderUrgency.NORMAL) return@mapNotNull null
                // Legacy date-only mode without context provider only alerts on DUE.
                if (activeRemindersWithContext == null && progress.urgency != ReminderUrgency.DUE) return@mapNotNull null
                item to progress.urgency
            }

            val actionableIds = actionable.mapTo(mutableSetOf()) { (item, _) -> item.reminder.id }
            (channels.activeReminderIds() - actionableIds).forEach(channels::cancel)

            val inQuietHours = respectQuietHours && isQuietHours()
            if (inQuietHours) {
                return@withLock
            }

            val activeLines = mutableListOf<String>()
            for ((item, urgency) in actionable) {
                val reminder = item.reminder
                val channelId = if (urgency == ReminderUrgency.APPROACHING) {
                    NotificationChannels.APPROACHING_CHANNEL
                } else {
                    NotificationChannels.DATE_CHANNEL
                }
                val id = UUID.fromString(reminder.id)
                if (!channels.available(channelId)) {
                    channels.cancel(reminder.id)
                    runCatching { delivery.clear(id) }
                    continue
                }
                val snoozedUntil = delivery.snoozedUntil(id)?.let { raw ->
                    runCatching { LocalDate.parse(raw) }.getOrNull()
                }
                if (snoozedUntil != null) {
                    if (today < snoozedUntil) {
                        channels.cancel(reminder.id)
                        continue
                    } else {
                        delivery.clearSnooze(id)
                    }
                }
                val occurrenceKey = occurrenceFingerprint(reminder, urgency)
                val payload = buildPayload(item, urgency, today)
                val alreadyActive = reminder.id in channels.activeReminderIds()
                if (!delivery.wasDelivered(id, occurrenceKey)) {
                    if (channels.post(payload)) {
                        delivery.markDelivered(id, occurrenceKey)
                        activeLines += payload.contentText
                    }
                } else if (alreadyActive) {
                    activeLines += payload.contentText
                }
            }
            channels.updateGroupSummary(activeLines)
        }
    }

    /**
     * Refreshes the grouped summary notification strictly from currently active reminder
     * notifications without posting or re-alerting individual reminders.
     */
    suspend fun refreshGroupSummary() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val activeIds = channels.activeReminderIds()
            if (!optedIn() || !channels.anyChannelAvailable() || activeIds.size < 2) {
                channels.updateGroupSummary(emptyList())
                return@withLock
            }
            val today = JalaliDates.captureDefaultDate(clock)
            val thresholds = thresholdsProvider()
            val candidates = activeRemindersWithContext?.invoke()
                ?: activeDateReminders().map { ActiveReminderContext(it, "", null) }
            val activeLines = candidates.mapNotNull { item ->
                if (item.reminder.id !in activeIds) return@mapNotNull null
                val progress = item.reminder.progress(today, item.currentMileageKm, thresholds) ?: return@mapNotNull null
                if (progress.urgency == ReminderUrgency.NORMAL) return@mapNotNull null
                buildPayload(item, progress.urgency, today).contentText
            }
            channels.updateGroupSummary(activeLines)
        }
    }

    private fun resetDeliveryIfDeviceRebooted() {
        val currentBoot = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
        if (currentBoot <= 0) return
        val lastBoot = preferences.getInt(KEY_LAST_BOOT_COUNT, -1)
        if (lastBoot > 0 && lastBoot != currentBoot) {
            runCatching { delivery.reset() }
        }
        if (lastBoot != currentBoot) {
            preferences.edit { putInt(KEY_LAST_BOOT_COUNT, currentBoot) }
        }
    }

    private fun isQuietHours(): Boolean {
        val tehranHour = JalaliDates.currentTehranTime(clock).hour
        return tehranHour !in QUIET_HOURS_END_HOUR until QUIET_HOURS_START_HOUR
    }

    private fun buildPayload(
        item: ActiveReminderContext,
        urgency: ReminderUrgency,
        today: LocalDate,
    ): ReminderNotificationPayload {
        val language = languageProvider()
        val calendar = calendarProvider()
        val loc = LocaleContextWrapper.wrap(context, language)
        val reminder = item.reminder
        val thresholds = thresholdsProvider()
        val dateUrgency = reminder.dueOn?.let { JalaliDates.parseGregorian(it) }?.let { dueDate ->
            val diff = ChronoUnit.DAYS.between(today, dueDate)
            when {
                diff <= 0L -> ReminderUrgency.DUE
                thresholds.earlyWarningDays > 0 && diff <= thresholds.earlyWarningDays -> ReminderUrgency.APPROACHING
                else -> ReminderUrgency.NORMAL
            }
        }
        val kmUrgency = reminder.dueKilometers?.takeIf { it >= 0L }?.let { targetKm ->
            item.currentMileageKm?.takeIf { it >= 0L }?.let { mileage ->
                val rem = targetKm - mileage
                when {
                    rem <= 0L -> ReminderUrgency.DUE
                    thresholds.earlyWarningKm > 0L && rem <= thresholds.earlyWarningKm -> ReminderUrgency.APPROACHING
                    else -> ReminderUrgency.NORMAL
                }
            }
        }
        val isDate = when {
            reminder.dueOn != null && reminder.dueKilometers != null ->
                (dateUrgency?.ordinal ?: -1) >= (kmUrgency?.ordinal ?: -1)
            else -> reminder.dueOn != null
        }
        val contentTitle = when {
            isDate && urgency == ReminderUrgency.DUE -> loc.getString(R.string.reminder_notification_due)
            isDate -> loc.getString(R.string.reminder_notification_approaching_title)
            urgency == ReminderUrgency.DUE -> loc.getString(R.string.reminder_notification_mileage_due_title)
            else -> loc.getString(R.string.reminder_notification_mileage_approaching_title)
        }
        val contentText = if (isDate) {
            val dueOn = reminder.dueOn.orEmpty()
            val dueDate = JalaliDates.parseGregorian(dueOn)
            val dateText = AppCalendar.formatDate(dueOn, calendar, language) ?: dueOn.withLocaleDigits(language)
            if (dueDate == null) {
                reminder.title
            } else {
                val diffDays = ChronoUnit.DAYS.between(today, dueDate)
                when {
                    diffDays > 0L -> loc.getString(
                        R.string.reminder_notification_date_approaching,
                        reminder.title,
                        AppFormatters.formatDigits(diffDays, language),
                        dateText,
                    )
                    diffDays == 0L -> loc.getString(
                        R.string.reminder_notification_date_due_today,
                        reminder.title,
                        dateText,
                    )
                    else -> loc.getString(
                        R.string.reminder_notification_date_overdue,
                        reminder.title,
                        dateText,
                        AppFormatters.formatDigits(-diffDays, language),
                    )
                }
            }
        } else {
            val targetKm = reminder.dueKilometers ?: 0L
            val currentKm = item.currentMileageKm ?: 0L
            val targetStr = targetKm.toLocaleGroupedDigits(language)
            val currentStr = currentKm.toLocaleGroupedDigits(language)
            val remainingKm = (targetKm - currentKm).coerceAtLeast(0L)
            if (urgency == ReminderUrgency.DUE) {
                loc.getString(
                    R.string.reminder_notification_mileage_due_body,
                    reminder.title,
                    targetStr,
                    currentStr,
                )
            } else {
                loc.getString(
                    R.string.reminder_notification_mileage_approaching_body,
                    reminder.title,
                    remainingKm.toLocaleGroupedDigits(language),
                    targetStr,
                )
            }
        }
        return ReminderNotificationPayload(
            reminderId = reminder.id,
            vehicleId = reminder.vehicleId,
            vehicleLabel = item.vehicleLabel,
            title = reminder.title,
            contentTitle = contentTitle,
            contentText = contentText,
            urgency = urgency,
        )
    }

    private fun occurrenceFingerprint(reminder: ReminderEntity, urgency: ReminderUrgency): String {
        val payload = "${reminder.id}\u0000${urgency.name}\u0000${reminder.dueOn.orEmpty()}\u0000${reminder.dueKilometers ?: ""}\u0000${reminder.title}"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    companion object {
        internal const val QUIET_HOURS_END_HOUR = 9
        internal const val QUIET_HOURS_START_HOUR = 21
        private const val KEY_LAST_BOOT_COUNT = "last_boot_count"
        private const val KEY_CONTEXTUAL_PROMPT_SHOWN = "contextual_prompt_shown"
    }
}
