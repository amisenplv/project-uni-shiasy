package org.unishiasy.vehiclelog.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.domain.JalaliDates

data class ReminderInput(
    val title: String,
    val dueOn: String? = null,
    val dueKilometers: Long? = null,
    val repeatIntervalMonths: Int? = null,
    val repeatIntervalKm: Long? = null,
)

enum class ReminderState(val key: String) {
    Active("active"),
    Completed("completed"),
    Canceled("canceled"),
}

internal fun ReminderInput.isValid(): Boolean {
    if (title.isBlank()) return false
    if (dueOn == null && dueKilometers == null) return false
    if (dueOn != null && !isValidOccurrenceDate(dueOn)) return false
    if (dueKilometers != null && dueKilometers < 0L) return false
    if (repeatIntervalMonths != null && repeatIntervalMonths <= 0) return false
    if (repeatIntervalKm != null && repeatIntervalKm <= 0L) return false
    return true
}

fun ReminderEntity.isDue(tehranDate: LocalDate, currentMileage: Long?): Boolean {
    if (state != ReminderState.Active.key) return false
    val dateDue = dueOn?.let { JalaliDates.parseGregorian(it)?.let { due -> tehranDate >= due } } ?: false
    val kmDue = dueKilometers != null && currentMileage != null && currentMileage >= dueKilometers
    return dateDue || kmDue
}

enum class ReminderUrgency {
    NORMAL,
    APPROACHING,
    DUE,
}

data class ReminderProgress(
    val urgency: ReminderUrgency,
    val fraction: Float,
    val percent: Int,
)

data class ReminderThresholds(
    val earlyWarningDays: Int = DEFAULT_EARLY_WARNING_DAYS,
    val earlyWarningKm: Long = DEFAULT_EARLY_WARNING_KM,
) {
    companion object {
        const val DEFAULT_EARLY_WARNING_DAYS = 14
        const val DEFAULT_EARLY_WARNING_KM = 500L
    }
}

fun ReminderEntity.progress(
    today: LocalDate,
    currentMileageKm: Long?,
    thresholds: ReminderThresholds = ReminderThresholds(),
): ReminderProgress? {
    if (state != ReminderState.Active.key) return null

    fun compute(remaining: Long, warningWindow: Long): ReminderProgress {
        if (remaining <= 0L) {
            return ReminderProgress(urgency = ReminderUrgency.DUE, fraction = 1f, percent = 100)
        }
        val urgency = if (warningWindow > 0L && remaining <= warningWindow) {
            ReminderUrgency.APPROACHING
        } else {
            ReminderUrgency.NORMAL
        }
        val fraction = if (warningWindow <= 0L) {
            0f
        } else {
            val span = warningWindow.toDouble() * 4.0
            ((span - remaining.toDouble()) / span).toFloat().coerceIn(0f, 0.99f)
        }
        val percent = (fraction * 100f).roundToInt().coerceIn(0, 99)
        return ReminderProgress(urgency = urgency, fraction = fraction, percent = percent)
    }

    val dateProgress = dueOn?.let { JalaliDates.parseGregorian(it) }?.let { dueDate ->
        compute(ChronoUnit.DAYS.between(today, dueDate), thresholds.earlyWarningDays.coerceAtLeast(0).toLong())
    }
    val kmProgress = dueKilometers?.takeIf { it >= 0L }?.let { targetKm ->
        currentMileageKm?.takeIf { it >= 0L }?.let { mileage ->
            compute(targetKm - mileage, thresholds.earlyWarningKm.coerceAtLeast(0L))
        }
    }
    return listOfNotNull(dateProgress, kmProgress)
        .maxWithOrNull(compareBy<ReminderProgress> { it.urgency.ordinal }.thenBy { it.fraction })
}
