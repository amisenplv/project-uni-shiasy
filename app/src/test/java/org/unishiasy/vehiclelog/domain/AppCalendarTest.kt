package org.unishiasy.vehiclelog.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

class AppCalendarTest {
    @Test
    fun formatsDatesAcrossAllFourLanguageAndCalendarCombinations() {
        val iso = "2026-03-21" // 1 Farvardin 1405
        assertEquals("۱ فروردین ۱۴۰۵", AppCalendar.formatDate(iso, CalendarSystem.JALALI, AppLanguage.PERSIAN))
        assertEquals("1 Farvardin 1405", AppCalendar.formatDate(iso, CalendarSystem.JALALI, AppLanguage.ENGLISH))
        assertEquals("۲۱ مارس ۲۰۲۶", AppCalendar.formatDate(iso, CalendarSystem.GREGORIAN, AppLanguage.PERSIAN))
        assertEquals("21 March 2026", AppCalendar.formatDate(iso, CalendarSystem.GREGORIAN, AppLanguage.ENGLISH))
    }

    @Test
    fun formatsRelativeDatesInBothLanguages() {
        val today = LocalDate.of(2026, 3, 21)
        assertEquals("امروز", AppCalendar.formatRelativeDate("2026-03-21", today, CalendarSystem.JALALI, AppLanguage.PERSIAN))
        assertEquals("Today", AppCalendar.formatRelativeDate("2026-03-21", today, CalendarSystem.GREGORIAN, AppLanguage.ENGLISH))
        assertEquals("دیروز", AppCalendar.formatRelativeDate("2026-03-20", today, CalendarSystem.JALALI, AppLanguage.PERSIAN))
        assertEquals("Yesterday", AppCalendar.formatRelativeDate("2026-03-20", today, CalendarSystem.GREGORIAN, AppLanguage.ENGLISH))
        assertEquals("۳ روز پیش", AppCalendar.formatRelativeDate("2026-03-18", today, CalendarSystem.JALALI, AppLanguage.PERSIAN))
        assertEquals("3 days ago", AppCalendar.formatRelativeDate("2026-03-18", today, CalendarSystem.GREGORIAN, AppLanguage.ENGLISH))
    }

    @Test
    fun parsesGregorianAndJalaliInputsAndValidatesLeapDays() {
        assertTrue(AppCalendar.isLeapYear(1403, CalendarSystem.JALALI))
        assertFalse(AppCalendar.isLeapYear(1404, CalendarSystem.JALALI))
        assertTrue(AppCalendar.isLeapYear(2024, CalendarSystem.GREGORIAN))
        assertFalse(AppCalendar.isLeapYear(2025, CalendarSystem.GREGORIAN))

        assertEquals("2024-02-29", AppCalendar.parseDateInput("2024-02-29", CalendarSystem.GREGORIAN))
        assertEquals("2024-02-29", AppCalendar.parseDateInput("۲۰۲۴/۰۲/۲۹", CalendarSystem.GREGORIAN))
        assertNull(AppCalendar.parseDateInput("2025-02-29", CalendarSystem.GREGORIAN))

        assertEquals("2025-03-20", AppCalendar.parseDateInput("1403/12/30", CalendarSystem.JALALI))
        assertNull(AppCalendar.parseDateInput("1404/12/30", CalendarSystem.JALALI))
    }

    @Test
    fun computesMonthYearAndSixMonthRangesForGregorian() {
        val febLeap = AppCalendar.monthRange(CalendarMonth(2024, 2), CalendarSystem.GREGORIAN)
        assertEquals(JalaliDateRange(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29)), febLeap)

        val year2026 = AppCalendar.yearRange(2026, CalendarSystem.GREGORIAN)
        assertEquals(JalaliDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)), year2026)

        val sixMonths = AppCalendar.lastSixMonthsRange(LocalDate.of(2026, 3, 15), CalendarSystem.GREGORIAN)
        assertEquals(JalaliDateRange(LocalDate.of(2025, 10, 1), LocalDate.of(2026, 3, 31)), sixMonths)

        assertEquals("2024-02-29", AppCalendar.addMonths("2024-01-31", 1, CalendarSystem.GREGORIAN))
    }
}
