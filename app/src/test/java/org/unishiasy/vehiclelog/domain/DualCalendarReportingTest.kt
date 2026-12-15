package org.unishiasy.vehiclelog.domain

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.unishiasy.vehiclelog.data.calculateMonthlyReport
import org.unishiasy.vehiclelog.data.export.VehicleCsvExporter
import org.unishiasy.vehiclelog.data.export.VehiclePdfReportRenderer
import org.unishiasy.vehiclelog.data.export.VehicleReportBuilder
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

@RunWith(RobolectricTestRunner::class)
class DualCalendarReportingTest {
    private val vehicle = VehicleEntity(
        id = "v1",
        kind = "car",
        displayLabel = "Saipa Tiba",
        productionYear = 1400,
        productionYearCalendar = "solar_hijri",
    )

    @Test
    fun monthlyReportBucketsIdenticalEntriesBySelectedCalendarSystem() {
        val entries = listOf(
            EntryEntity(
                id = "e1",
                vehicleId = vehicle.id,
                category = "fuel",
                occurredOn = "2026-03-20", // Jalali 1404/12/29 | Gregorian 2026-03
                createdAtEpochMillis = 1_000L,
                notes = null,
                amountRials = 500_000L,
                fuelVolumeMl = 10_000L,
            ),
            EntryEntity(
                id = "e2",
                vehicleId = vehicle.id,
                category = "oil_change",
                occurredOn = "2026-03-21", // Jalali 1405/01/01 | Gregorian 2026-03
                createdAtEpochMillis = 2_000L,
                notes = null,
                amountRials = 1_000_000L,
                fuelVolumeMl = null,
            ),
        )

        val jalaliReport = calculateMonthlyReport(vehicle.id, entries, CalendarSystem.JALALI)
        assertEquals(2, jalaliReport.months.size)
        assertEquals(JalaliMonth(1405, 1), jalaliReport.months[0].month)
        assertEquals(JalaliMonth(1404, 12), jalaliReport.months[1].month)

        val gregorianReport = calculateMonthlyReport(vehicle.id, entries, CalendarSystem.GREGORIAN)
        assertEquals(1, gregorianReport.months.size)
        assertEquals(JalaliMonth(2026, 3), gregorianReport.months[0].month)
        assertEquals(BigInteger.valueOf(1_500_000L), gregorianReport.months[0].totals.totalRials)
    }

    @Test
    fun englishCsvAndPdfExportsRenderEnglishCopyWithoutPersianDigits() {
        val history = listOf(
            HistoryEntry(
                id = "e1",
                vehicleId = vehicle.id,
                category = "oil_change",
                occurredOn = "2026-03-21",
                amountRials = 3_000_000L,
                fuelVolumeMl = null,
                notes = "Synthetic 10W-40",
                createdAtEpochMillis = 1_000L,
                linkedOdometerKm = 50_000L,
            ),
        )

        val csvOut = ByteArrayOutputStream()
        val count = VehicleCsvExporter.writeCsv(
            vehicle = vehicle,
            entries = history,
            outputStream = csvOut,
            language = AppLanguage.ENGLISH,
            calendarSystem = CalendarSystem.GREGORIAN,
        )
        assertEquals(1, count)
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("Vehicle,Date,ISO Date,Time,Category,Amount (Toman)"))
        assertTrue(csvText.contains("Saipa Tiba,2026-03-21,2026-03-21,,Oil change,300000"))

        val context = RuntimeEnvironment.getApplication()
        val renderer = VehiclePdfReportRenderer(context)
        val today = LocalDate.of(2026, 3, 25)
        val sellerReport = VehicleReportBuilder.buildSellerHistoryReport(
            vehicle = vehicle,
            entries = history,
            readings = emptyList(),
            today = today,
            calendarSystem = CalendarSystem.GREGORIAN,
            language = AppLanguage.ENGLISH,
        )
        val sellerPages = renderer.buildSellerPages(sellerReport, AppLanguage.ENGLISH)
        val allText = sellerPages.flatMap { it.plainTextLines }.joinToString("\n")
        assertTrue(allText.contains("Farmoon | Vehicle Service & Maintenance Report"))
        assertTrue(allText.contains("Oil change"))
        assertTrue(allText.contains("300,000 Toman"))
        assertFalse(allText.contains("فرمون"))
    }
}
