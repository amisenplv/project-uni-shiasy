package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import androidx.core.content.edit
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BackupFreshness {
    NeverExported,
    Fresh,
    Stale,
    ClockInconsistent,
}

enum class BackupReminderCadence(val days: Long?) {
    OFF(null),
    WEEKLY(7L),
    BIWEEKLY(14L),
    MONTHLY(30L);

    companion object {
        fun fromStorage(name: String?): BackupReminderCadence = when (name?.uppercase()) {
            "OFF" -> OFF
            "WEEKLY" -> WEEKLY
            "MONTHLY" -> MONTHLY
            else -> BIWEEKLY
        }
    }
}

class BackupPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("vehicle_log_backup_meta", Context.MODE_PRIVATE)
    private val _lastExportEpochMillis = MutableStateFlow(readLastExport())
    val lastExportEpochMillis: StateFlow<Long?> = _lastExportEpochMillis.asStateFlow()

    private val _reminderCadence = MutableStateFlow(
        BackupReminderCadence.fromStorage(prefs.getString(KEY_REMINDER_CADENCE, BackupReminderCadence.BIWEEKLY.name)),
    )
    val reminderCadence: StateFlow<BackupReminderCadence> = _reminderCadence.asStateFlow()

    private val _bannerDismissedAtEpochMillis = MutableStateFlow(readBannerDismissedAt())
    val bannerDismissedAtEpochMillis: StateFlow<Long?> = _bannerDismissedAtEpochMillis.asStateFlow()

    fun setReminderCadence(cadence: BackupReminderCadence) {
        prefs.edit { putString(KEY_REMINDER_CADENCE, cadence.name) }
        _reminderCadence.value = cadence
    }

    fun dismissReminderBanner(nowMillis: Long = System.currentTimeMillis()) {
        val safeMillis = nowMillis.coerceAtLeast(0L)
        prefs.edit { putLong(KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS, safeMillis) }
        _bannerDismissedAtEpochMillis.value = safeMillis
    }

    fun isBannerDismissed(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val dismissedAt = _bannerDismissedAtEpochMillis.value ?: return false
        val snoozeDays = _reminderCadence.value.days ?: return true
        val elapsed = nowMillis - dismissedAt
        return elapsed in 0L until (snoozeDays * MILLIS_PER_DAY)
    }

    fun recordExport(epochMillis: Long = System.currentTimeMillis()) {
        val safeMillis = epochMillis.coerceAtLeast(0L)
        prefs.edit {
            putLong(KEY_LAST_EXPORT_EPOCH_MILLIS, safeMillis)
            remove(KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS)
        }
        _lastExportEpochMillis.value = safeMillis
        _bannerDismissedAtEpochMillis.value = null
    }

    fun clearExportRecord() {
        prefs.edit {
            remove(KEY_LAST_EXPORT_EPOCH_MILLIS)
            remove(KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS)
        }
        _lastExportEpochMillis.value = null
        _bannerDismissedAtEpochMillis.value = null
    }

    fun freshness(
        nowMillis: Long = System.currentTimeMillis(),
        staleDays: Long = DEFAULT_STALE_DAYS,
        clockSkewToleranceMillis: Long = CLOCK_SKEW_TOLERANCE_MILLIS,
    ): BackupFreshness {
        val last = _lastExportEpochMillis.value ?: return BackupFreshness.NeverExported
        if (last - nowMillis > clockSkewToleranceMillis) {
            return BackupFreshness.ClockInconsistent
        }
        val thresholdMillis = staleDays.coerceAtLeast(1L) * MILLIS_PER_DAY
        return if (nowMillis - last >= thresholdMillis) {
            BackupFreshness.Stale
        } else {
            BackupFreshness.Fresh
        }
    }

    fun isBackupStale(
        nowMillis: Long = System.currentTimeMillis(),
        staleDays: Long? = null,
    ): Boolean {
        val effectiveDays = staleDays ?: _reminderCadence.value.days ?: return false
        return freshness(nowMillis, effectiveDays) != BackupFreshness.Fresh
    }

    private fun readLastExport(): Long? =
        if (prefs.contains(KEY_LAST_EXPORT_EPOCH_MILLIS)) {
            prefs.getLong(KEY_LAST_EXPORT_EPOCH_MILLIS, -1L).takeIf { it >= 0L }
        } else {
            null
        }

    private fun readBannerDismissedAt(): Long? =
        if (prefs.contains(KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS)) {
            prefs.getLong(KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS, -1L).takeIf { it >= 0L }
        } else {
            null
        }

    companion object {
        private const val KEY_LAST_EXPORT_EPOCH_MILLIS = "last_export_epoch_millis"
        private const val KEY_BANNER_DISMISSED_AT_EPOCH_MILLIS = "banner_dismissed_at_epoch_millis"
        private const val KEY_REMINDER_CADENCE = "backup_reminder_cadence"
        private const val MILLIS_PER_DAY = 86_400_000L
        const val DEFAULT_STALE_DAYS = 14L
        const val CLOCK_SKEW_TOLERANCE_MILLIS = 60_000L
    }
}
