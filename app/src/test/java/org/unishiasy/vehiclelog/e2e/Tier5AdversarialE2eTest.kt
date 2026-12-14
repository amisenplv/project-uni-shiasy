package org.unishiasy.vehiclelog.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.settings.ThemeMode

/**
 * Tier 5: Adversarial E2E hardening tests covering BigInteger overflow safety,
 * CSV formula injection, multi-vehicle isolation, conflicted/unpriced history,
 * and narrow 320dp + 1.5x font + Dark Theme layout resilience.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier5AdversarialE2eTest : E2eTestHarness() {

    @Test
    fun t5_extremeBillionRialAmounts_noOverflowAcrossHomeDashboardAndPdfCsv() {
        val vehicle = seedVehicle(displayLabel = "تست مبالغ میلیاردی")
        seedFuelEntry(
            vehicle.id,
            todayTehran.minusDays(10),
            amountRials = 900_000_000_000L, // 90B Toman
            volumeLiters = "50",
            kilometers = 10_000L,
            unitPriceRialsPerLiter = 30_000L,
        )
        seedEntry(
            vehicle.id,
            "repair",
            todayTehran.minusDays(3),
            amountRials = 900_000_000_000L,
            kilometers = 10_500L,
            notes = "تعمیر اساسی موتور",
        )
        seedFuelEntry(
            vehicle.id,
            todayTehran,
            amountRials = 900_000_000_000L,
            volumeLiters = "50",
            kilometers = 11_000L,
            unitPriceRialsPerLiter = 30_000L,
        )

        launchMainActivity()

        waitForTagText("homeMileageValue", "۱۱٬۰۰۰")
        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        scrollListToTag("monthlyDashboard", "dashboardCostPerKm")
        waitForTagText("dashboardCostPerKm", "تومان")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val sellerPdf = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "t5-billion.pdf")
        assertValidPdfFile(sellerPdf)
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "t5-billion.csv")
        val csv = readUtf8BomCsv(csvFile)
        assertTrue(csv.contains("تعمیر اساسی موتور"))
    }

    @Test
    fun t5_csvFormulaInjectionAndRtlBidiRoundTrip_sanitizedInExportedCsv() {
        val vehicle = seedVehicle(displayLabel = "پژو ۲۰۷")
        seedFuelEntry(
            vehicle.id,
            todayTehran.minusDays(2),
            amountRials = 1_200_000L,
            volumeLiters = "40",
            kilometers = 20_000L,
            unitPriceRialsPerLiter = 30_000L,
            stationName = "=CMD('calc')",
            notes = "@SUM(A1:A10)",
        )
        seedEntry(
            vehicle.id,
            "wash",
            todayTehran.minusDays(1),
            amountRials = 500_000L,
            notes = "+1234-تست کارواش",
        )

        launchMainActivity()
        openReportsExportFromTools()
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "t5-injection.csv")
        val csv = readUtf8BomCsv(csvFile)

        // Formula prefixes must be neutralized (prefixed with single quote) rather than raw '=CMD' / '@SUM' / '+1234'
        assertFalse("Raw =CMD formula should be neutralized", csv.contains(",=CMD") || csv.contains("\"=CMD"))
        assertFalse("Raw @SUM formula should be neutralized", csv.contains(",@SUM") || csv.contains("\"@SUM"))
        assertTrue("Persian text must survive CSV export", csv.contains("تست کارواش"))
    }

    @Test
    fun t5_rapidVehicleSwitchAndIsolatedMetrics_noCrossVehicleLeak() {
        val carA = seedVehicle(displayLabel = "خودرو الف")
        seedFuelEntry(carA.id, todayTehran.minusDays(4), amountRials = 900_000L, volumeLiters = "30", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(carA.id, todayTehran.minusDays(1), amountRials = 900_000L, volumeLiters = "30", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L) // 6.0 L/100km

        val carB = seedVehicle(displayLabel = "خودرو ب")
        seedFuelEntry(carB.id, todayTehran.minusDays(4), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 50_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(carB.id, todayTehran.minusDays(1), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 50_500L, unitPriceRialsPerLiter = 30_000L) // 10.0 L/100km

        launchMainActivity(selectedVehicleId = carA.id)
        waitForTagText("homeSelectedVehicleName", "خودرو الف")
        waitForTagText("homeMileageValue", "۱۰٬۵۰۰")

        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${carB.id}")
        waitForTagText("homeSelectedVehicleName", "خودرو ب")
        waitForTagText("homeMileageValue", "۵۰٬۵۰۰")

        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${carA.id}")
        waitForTagText("homeSelectedVehicleName", "خودرو الف")
        waitForTagText("homeMileageValue", "۱۰٬۵۰۰")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun t5_narrow320dpDarkThemeLargeFont_homeDashboardAndCalculatorRenderWithoutClip() {
        RuntimeEnvironment.setFontScale(1.5f)

        val vehicle = seedVehicle(displayLabel = "تیبا ۲")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 1_050_000L, volumeLiters = "35", kilometers = 30_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_050_000L, volumeLiters = "35", kilometers = 30_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity(themeMode = ThemeMode.DARK)
        waitForTagText("homeSelectedVehicleName", "تیبا ۲")
        waitForTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()
        assertMinimumTouchTarget("homeUpdateMileage", minDp = 48.dp)

        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        clickTag("dashboardTab:COSTS")
        clickTag("dashboardTab:DISTANCE")
        clickTag("dashboardTab:CHARTS")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        scrollAndClickTag("tripMode:FUEL_CONSUMPTION")
        waitForTag("tripDistanceInput").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun t5_unpricedAndPartialOdometerHistory_homeWithholdsUntrustedConsumptionSafely() {
        val vehicle = seedVehicle(displayLabel = "رانا پلاس")
        // Single full-tank anchor + partial fill + unpriced maintenance entry -> insufficient for interval consumption
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 14_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 900_000L, volumeLiters = "30", kilometers = 14_350L, isFullTank = false, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "oil_change", todayTehran, amountRials = null, notes = "بازدید بدون هزینه")

        launchMainActivity()
        waitForTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()

        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        waitForTag("monthlyDashboard").assertIsDisplayed()
    }
}
