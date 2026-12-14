package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.domain.normalizeInputDigits

class ReminderPreferences(context: Context) {
    private val lock = Any()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _thresholds = MutableStateFlow(readThresholds())
    val thresholds: StateFlow<ReminderThresholds> = _thresholds.asStateFlow()

    fun setEarlyWarningDays(days: Int) {
        val safeDays = days.coerceAtLeast(0)
        synchronized(lock) {
            prefs.edit { putInt(KEY_EARLY_WARNING_DAYS, safeDays) }
            _thresholds.update { it.copy(earlyWarningDays = safeDays) }
        }
    }

    fun setEarlyWarningKm(km: Long) {
        val safeKm = km.coerceAtLeast(0L)
        synchronized(lock) {
            prefs.edit { putLong(KEY_EARLY_WARNING_KM, safeKm) }
            _thresholds.update { it.copy(earlyWarningKm = safeKm) }
        }
    }

    private fun readThresholds(): ReminderThresholds = synchronized(lock) {
        ReminderThresholds(
            earlyWarningDays = prefs.getInt(
                KEY_EARLY_WARNING_DAYS,
                ReminderThresholds.DEFAULT_EARLY_WARNING_DAYS,
            ).coerceAtLeast(0),
            earlyWarningKm = prefs.getLong(
                KEY_EARLY_WARNING_KM,
                ReminderThresholds.DEFAULT_EARLY_WARNING_KM,
            ).coerceAtLeast(0L),
        )
    }

    companion object {
        const val PREFS_NAME = "vehicle_log_reminder_prefs"
        private const val KEY_EARLY_WARNING_DAYS = "early_warning_days"
        private const val KEY_EARLY_WARNING_KM = "early_warning_km"
    }
}

internal const val MAX_EARLY_WARNING_DAYS = 3_650
internal const val MAX_EARLY_WARNING_KM = 1_000_000L

internal fun parseEarlyWarningDaysInput(raw: String): Int? {
    val normalized = raw.trim()
        .replace("٬", "")
        .replace(",", "")
        .normalizeInputDigits()
    if (normalized.isEmpty() || !normalized.all { it in '0'..'9' }) return null
    return normalized.toIntOrNull()?.takeIf { it in 0..MAX_EARLY_WARNING_DAYS }
}

internal fun parseEarlyWarningKmInput(raw: String): Long? {
    val normalized = raw.trim()
        .replace("٬", "")
        .replace(",", "")
        .normalizeInputDigits()
    if (normalized.isEmpty() || !normalized.all { it in '0'..'9' }) return null
    return normalized.toLongOrNull()?.takeIf { it in 0L..MAX_EARLY_WARNING_KM }
}
