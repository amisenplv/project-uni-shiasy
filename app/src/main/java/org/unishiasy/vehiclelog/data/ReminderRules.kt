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
)

enum class ReminderState(val key: String) {
    Active("active"),
    Completed("completed"),
    Canceled("canceled"),
}

internal fun ReminderInput.isValid(): Boolean =
    title.isNotBlank() && when {
        dueOn != null -> dueKilometers == null && isValidOccurrenceDate(dueOn)
        else -> dueKilometers != null && dueKilometers >= 0
    }

fun ReminderEntity.isDue(tehranDate: LocalDate, currentMileage: Long?): Boolean {
    if (state != ReminderState.Active.key) return false
    return if (dueOn != null) {
        JalaliDates.parseGregorian(dueOn)?.let { tehranDate >= it } ?: false
    } else {
        dueKilometers != null && currentMileage != null && currentMileage >= dueKilometers
    }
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

    val (remaining, warningWindow) = if (dueOn != null) {
        val dueDate = JalaliDates.parseGregorian(dueOn) ?: return null
        val remainingDays = ChronoUnit.DAYS.between(today, dueDate)
        remainingDays to thresholds.earlyWarningDays.coerceAtLeast(0).toLong()
    } else {
        val targetKm = dueKilometers?.takeIf { it >= 0L } ?: return null
        val mileage = currentMileageKm?.takeIf { it >= 0L } ?: return null
        (targetKm - mileage) to thresholds.earlyWarningKm.coerceAtLeast(0L)
    }

    if (remaining <= 0L) {
        return ReminderProgress(
            urgency = ReminderUrgency.DUE,
            fraction = 1f,
            percent = 100,
        )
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

    return ReminderProgress(
        urgency = urgency,
        fraction = fraction,
        percent = percent,
    )
}
