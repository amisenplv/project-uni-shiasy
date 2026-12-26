package org.unishiasy.vehiclelog.widget

import android.content.Context
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FarmoonSummaryWidgetRobolectricTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun buildWidgetSummaryFormatsSelectedVehicleMonthlySpendAndOdometer() {
        val v1 = VehicleEntity("v1", "car", "پژو ۲۰۷")
        val v2 = VehicleEntity("v2", "car", "سمند سورن")
        val today = LocalDate.of(2026, 10, 25) // 1405-08-03 (Aban 1405)
        val entries = listOf(
            EntryEntity("e1", "v1", "fuel", "2026-10-25", 1000L, null, 12_000_000L, 40_000L),
            EntryEntity("e2", "v1", "repair", "2026-10-26", 2000L, null, 3_000_000L, null),
            EntryEntity("e3", "v1", "other", "2026-09-01", 500L, null, 9_000_000L, null), // prev month
        )

        val summary = buildWidgetSummary(
            context = context,
            vehicles = listOf(v1, v2),
            selectedVehicleId = v1.id,
            entries = entries,
            latestMileageKm = 89_000L,
            today = today,
            calendarSystem = CalendarSystem.JALALI,
            language = AppLanguage.PERSIAN,
        )

        assertEquals("پژو ۲۰۷", summary.vehicleLabel)
        assertEquals("آبان ۱۴۰۵", summary.monthLabel)
        assertEquals("۱٬۵۰۰٬۰۰۰ تومان", summary.monthlySpendText)
        assertTrue(summary.odometerText.contains("۸۹٬۰۰۰"))
    }

    @Test
    fun buildWidgetSummaryHandlesEmptyVehiclesGracefully() {
        val summary = buildWidgetSummary(
            context = context,
            vehicles = emptyList(),
            selectedVehicleId = null,
            entries = emptyList(),
            latestMileageKm = null,
            today = LocalDate.of(2026, 10, 25),
            calendarSystem = CalendarSystem.JALALI,
            language = AppLanguage.PERSIAN,
        )

        assertEquals(context.getString(R.string.app_name), summary.vehicleLabel)
        assertEquals(context.getString(R.string.widget_no_vehicle), summary.monthlySpendText)
    }
}
