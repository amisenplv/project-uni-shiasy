package org.unishiasy.vehiclelog.ui.reminders

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal enum class ReminderThreshold { Date, Mileage, Both }

internal data class ReminderDraft(
    val id: UUID = UUID.randomUUID(),
    val editing: Boolean = false,
    val title: String = "",
    val threshold: ReminderThreshold = ReminderThreshold.Date,
    val date: String = "",
    val mileage: String = "",
    val repeatEnabled: Boolean = false,
    val repeatMonths: Int = 6,
    val repeatKm: Long = 5_000L,
) {
    fun input(calendar: CalendarSystem = CalendarSystem.JALALI): ReminderInput? {
        if (title.isBlank()) return null
        return when (threshold) {
            ReminderThreshold.Date -> AppCalendar.parseDateInput(date, calendar)?.let {
                ReminderInput(
                    title = title,
                    dueOn = it,
                    repeatIntervalMonths = repeatMonths.takeIf { repeatEnabled && it > 0 },
                )
            }
            ReminderThreshold.Mileage -> parseReminderMileage(mileage)?.let {
                ReminderInput(
                    title = title,
                    dueKilometers = it,
                    repeatIntervalKm = repeatKm.takeIf { repeatEnabled && it > 0L },
                )
            }
            ReminderThreshold.Both -> {
                val parsedDate = AppCalendar.parseDateInput(date, calendar) ?: return null
                val parsedKm = parseReminderMileage(mileage) ?: return null
                ReminderInput(
                    title = title,
                    dueOn = parsedDate,
                    dueKilometers = parsedKm,
                    repeatIntervalMonths = repeatMonths.takeIf { repeatEnabled && it > 0 },
                    repeatIntervalKm = repeatKm.takeIf { repeatEnabled && it > 0L },
                )
            }
        }
    }

    companion object {
        fun edit(
            entity: ReminderEntity,
            calendar: CalendarSystem = CalendarSystem.JALALI,
            language: AppLanguage = AppLanguage.PERSIAN,
        ): ReminderDraft {
            val uuid = runCatching { UUID.fromString(entity.id) }.getOrElse { UUID.randomUUID() }
            val threshold = when {
                entity.dueOn != null && entity.dueKilometers != null -> ReminderThreshold.Both
                entity.dueOn != null -> ReminderThreshold.Date
                else -> ReminderThreshold.Mileage
            }
            return ReminderDraft(
                id = uuid,
                editing = true,
                title = entity.title,
                threshold = threshold,
                date = entity.dueOn?.let { AppCalendar.formatDateInput(it, calendar, language) }.orEmpty(),
                mileage = entity.dueKilometers?.let { AppFormatters.formatDigits(it, language) }.orEmpty(),
                repeatEnabled = entity.repeatIntervalMonths != null || entity.repeatIntervalKm != null,
                repeatMonths = entity.repeatIntervalMonths ?: 6,
                repeatKm = entity.repeatIntervalKm ?: 5_000L,
            )
        }
    }
}

internal fun parseReminderMileage(input: String): Long? {
    val digits = input.trim().normalizeInputDigits()
    return digits.takeIf { it.isNotEmpty() && it.all { digit -> digit in '0'..'9' } }?.toLongOrNull()
}

internal fun millisUntilTehranMidnight(now: Instant): Long {
    val tehran = ZoneId.of("Asia/Tehran")
    val nextMidnight = now.atZone(tehran).toLocalDate().plusDays(1).atStartOfDay(tehran)
    return Duration.between(now, nextMidnight.toInstant()).toMillis().coerceAtLeast(1)
}
