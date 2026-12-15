package org.unishiasy.vehiclelog.domain

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Year
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

data class CalendarMonth(val year: Int, val month: Int) {
    fun toJalaliMonth(): JalaliMonth = JalaliMonth(year, month)
}

internal data class CalendarDateParts(val year: Int, val month: Int, val day: Int)

internal object AppCalendar {
    const val gregorianFirstSupportedYear = 1921
    const val gregorianLastSupportedYear = 2120

    private val inputPattern = Regex("""([0-9]{4})([/\-])([0-9]{1,2})\2([0-9]{1,2})""")

    private val jalaliMonthsFa = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )
    private val jalaliMonthsEn = listOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand",
    )
    private val gregorianMonthsFa = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر",
    )
    private val gregorianMonthsEn = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    fun firstSupportedYear(calendar: CalendarSystem): Int = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.firstSupportedYear
        CalendarSystem.GREGORIAN -> gregorianFirstSupportedYear
    }

    fun lastSupportedYear(calendar: CalendarSystem): Int = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.lastSupportedYear
        CalendarSystem.GREGORIAN -> gregorianLastSupportedYear
    }

    fun monthName(month: Int, calendar: CalendarSystem, language: AppLanguage): String {
        val index = month - 1
        return when (calendar) {
            CalendarSystem.JALALI -> when (language) {
                AppLanguage.PERSIAN -> jalaliMonthsFa[index]
                AppLanguage.ENGLISH -> jalaliMonthsEn[index]
            }
            CalendarSystem.GREGORIAN -> when (language) {
                AppLanguage.PERSIAN -> gregorianMonthsFa[index]
                AppLanguage.ENGLISH -> gregorianMonthsEn[index]
            }
        }
    }

    fun isLeapYear(year: Int, calendar: CalendarSystem): Boolean = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.isLeapYear(year)
        CalendarSystem.GREGORIAN -> Year.isLeap(year.toLong())
    }

    fun monthLength(year: Int, month: Int, calendar: CalendarSystem): Int = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.monthLength(year, month)
        CalendarSystem.GREGORIAN -> {
            if (year !in gregorianFirstSupportedYear..gregorianLastSupportedYear || month !in 1..12) {
                0
            } else {
                LocalDate.of(year, month, 1).lengthOfMonth()
            }
        }
    }

    fun toLocalDate(year: Int, month: Int, day: Int, calendar: CalendarSystem): LocalDate? = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.toLocalDate(year, month, day)
        CalendarSystem.GREGORIAN -> {
            val maxDay = monthLength(year, month, CalendarSystem.GREGORIAN)
            if (maxDay == 0 || day !in 1..maxDay) {
                null
            } else {
                try {
                    LocalDate.of(year, month, day)
                } catch (_: DateTimeException) {
                    null
                }
            }
        }
    }

    fun partsOf(date: LocalDate, calendar: CalendarSystem): CalendarDateParts? = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.jalaliPartsOf(date)?.let {
            CalendarDateParts(it.year, it.month, it.day)
        }
        CalendarSystem.GREGORIAN -> {
            if (date.year !in gregorianFirstSupportedYear..gregorianLastSupportedYear) {
                null
            } else {
                CalendarDateParts(date.year, date.monthValue, date.dayOfMonth)
            }
        }
    }

    fun monthOf(date: LocalDate, calendar: CalendarSystem): CalendarMonth? = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.monthOf(date)?.let { CalendarMonth(it.year, it.month) }
        CalendarSystem.GREGORIAN -> {
            if (date.year !in gregorianFirstSupportedYear..gregorianLastSupportedYear) {
                null
            } else {
                CalendarMonth(date.year, date.monthValue)
            }
        }
    }

    fun parseDateInput(input: String, calendar: CalendarSystem): String? = when (calendar) {
        CalendarSystem.JALALI -> JalaliDates.parseJalali(input)
        CalendarSystem.GREGORIAN -> {
            val match = inputPattern.matchEntire(input.trim().normalizeInputDigits()) ?: return null
            val (yearText, _, monthText, dayText) = match.destructured
            val year = yearText.toInt()
            val month = monthText.toInt()
            val day = dayText.toInt()
            toLocalDate(year, month, day, CalendarSystem.GREGORIAN)?.toString()
        }
    }

    fun parseDateParts(input: String, calendar: CalendarSystem): CalendarDateParts? =
        parseDateInput(input, calendar)?.let(JalaliDates::parseGregorian)?.let { partsOf(it, calendar) }

    fun formatDate(occurredOn: String, calendar: CalendarSystem, language: AppLanguage): String? {
        val date = JalaliDates.parseGregorian(occurredOn) ?: return null
        val parts = partsOf(date, calendar)
        if (parts == null) {
            return when (language) {
                AppLanguage.PERSIAN -> "${occurredOn.withPersianDigits()} میلادی"
                AppLanguage.ENGLISH -> occurredOn
            }
        }
        val monthLabel = monthName(parts.month, calendar, language)
        val dayText = AppFormatters.formatDigits(parts.day, language)
        val yearText = AppFormatters.formatDigits(parts.year, language)
        return "$dayText $monthLabel $yearText"
    }

    fun formatDateInput(occurredOn: String, calendar: CalendarSystem, language: AppLanguage): String? {
        val date = JalaliDates.parseGregorian(occurredOn) ?: return null
        val parts = partsOf(date, calendar) ?: return null
        return formatParts(parts.year, parts.month, parts.day, calendar, language)
    }

    fun formatParts(
        year: Int,
        month: Int,
        day: Int,
        calendar: CalendarSystem,
        language: AppLanguage,
    ): String {
        val monthStr = month.toString().padStart(2, '0')
        val dayStr = day.toString().padStart(2, '0')
        val separator = if (calendar == CalendarSystem.GREGORIAN && language == AppLanguage.ENGLISH) "-" else "/"
        return "$year$separator$monthStr$separator$dayStr".withLocaleDigits(language)
    }

    fun formatMonth(month: CalendarMonth, calendar: CalendarSystem, language: AppLanguage): String {
        val name = monthName(month.month, calendar, language)
        val yearText = AppFormatters.formatDigits(month.year, language)
        return "$name $yearText"
    }

    fun formatRelativeDate(
        occurredOn: String,
        today: LocalDate,
        calendar: CalendarSystem,
        language: AppLanguage,
    ): String {
        val date = JalaliDates.parseGregorian(occurredOn) ?: return occurredOn.withLocaleDigits(language)
        val daysAgo = today.toEpochDay() - date.toEpochDay()
        return when (daysAgo) {
            0L -> if (language == AppLanguage.PERSIAN) "امروز" else "Today"
            1L -> if (language == AppLanguage.PERSIAN) "دیروز" else "Yesterday"
            in 2L..6L -> if (language == AppLanguage.PERSIAN) {
                "${daysAgo.toString().withPersianDigits()} روز پیش"
            } else {
                "$daysAgo days ago"
            }
            else -> formatDate(occurredOn, calendar, language) ?: occurredOn.withLocaleDigits(language)
        }
    }

    fun addMonths(month: CalendarMonth, deltaMonths: Int, calendar: CalendarSystem): CalendarMonth? {
        val firstYear = firstSupportedYear(calendar)
        val lastYear = lastSupportedYear(calendar)
        if (month.year !in firstYear..lastYear || month.month !in 1..12) return null
        val totalMonths = month.year.toLong() * 12L + (month.month - 1) + deltaMonths.toLong()
        val targetYearLong = Math.floorDiv(totalMonths, 12L)
        if (targetYearLong !in firstYear.toLong()..lastYear.toLong()) return null
        val targetYear = targetYearLong.toInt()
        val targetMonth = Math.floorMod(totalMonths, 12L).toInt() + 1
        return CalendarMonth(targetYear, targetMonth)
    }

    fun addMonths(gregorianDate: String, months: Int, calendar: CalendarSystem): String? {
        val date = JalaliDates.parseGregorian(gregorianDate) ?: return null
        val parts = partsOf(date, calendar) ?: return null
        val target = addMonths(CalendarMonth(parts.year, parts.month), months, calendar) ?: return null
        val maxDay = monthLength(target.year, target.month, calendar)
        if (maxDay == 0) return null
        val targetDay = minOf(parts.day, maxDay)
        return toLocalDate(target.year, target.month, targetDay, calendar)?.toString()
    }

    fun monthRange(month: CalendarMonth, calendar: CalendarSystem): JalaliDateRange? {
        val maxDay = monthLength(month.year, month.month, calendar)
        if (maxDay == 0) return null
        val start = toLocalDate(month.year, month.month, 1, calendar) ?: return null
        val end = toLocalDate(month.year, month.month, maxDay, calendar) ?: return null
        return JalaliDateRange(start, end)
    }

    fun yearRange(year: Int, calendar: CalendarSystem): JalaliDateRange? {
        val firstYear = firstSupportedYear(calendar)
        val lastYear = lastSupportedYear(calendar)
        if (year !in firstYear..lastYear) return null
        val start = toLocalDate(year, 1, 1, calendar) ?: return null
        val end = toLocalDate(year, 12, monthLength(year, 12, calendar), calendar) ?: return null
        return JalaliDateRange(start, end)
    }

    fun currentYearRange(today: LocalDate, calendar: CalendarSystem): JalaliDateRange? =
        monthOf(today, calendar)?.let { yearRange(it.year, calendar) }

    fun previousYearRange(today: LocalDate, calendar: CalendarSystem): JalaliDateRange? =
        monthOf(today, calendar)?.let { yearRange(it.year - 1, calendar) }

    fun lastSixMonthsRange(today: LocalDate, calendar: CalendarSystem): JalaliDateRange? {
        val current = monthOf(today, calendar) ?: return null
        val startMonth = addMonths(current, -5, calendar) ?: CalendarMonth(firstSupportedYear(calendar), 1)
        val start = toLocalDate(startMonth.year, startMonth.month, 1, calendar) ?: return null
        val end = toLocalDate(
            current.year,
            current.month,
            monthLength(current.year, current.month, calendar),
            calendar,
        ) ?: return null
        return JalaliDateRange(start, end)
    }
}
