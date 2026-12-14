package org.unishiasy.vehiclelog.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
 * Tier 2: Boundary & Corner Cases across R1–R6 (40 tests).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier2BoundaryE2eTest : E2eTestHarness() {

    // =========================================================================
    // Home & Sparse Data Boundaries (7 tests)
    // =========================================================================

    @Test
    fun t2_emptyVehicleNoEntriesShowsZeroHomeTotalsAndInsufficientConsumption() {
        seedVehicle()
        launchMainActivity()

        waitForTagText("homeMonthTotal", "۰ تومان")
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))
        waitForTag("homeHistoryEmpty").performScrollTo().assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_unpricedServiceEntriesExcludedFromSpendingTotalsWithHonestNotes() {
        val vehicle = seedVehicle()
        val cur = currentMonthStart()
        seedEntry(vehicle.id, "oil_change", cur, amountRials = null, kilometers = 20_000L, notes = "سرویس رایگان")
        seedEntry(vehicle.id, "repair", cur, amountRials = 5_000_000L, kilometers = 20_200L)

        launchMainActivity()

        waitForTagText("homeMonthTotal", "۵۰۰٬۰۰۰ تومان")
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۵۰۰٬۰۰۰ تومان")
        waitForTagText("dashboardPricedCount", "۱")
        waitForTagText("dashboardUnpricedCount", "۱")
        scrollListToTag("monthlyDashboard", "dashboardSpendingNote")
        waitForTag("dashboardSpendingNote").assertIsDisplayed()
    }

    @Test
    fun t2_amountOnlyFuelWithoutVolumeProducesNoConsumptionOrUnitPrice() {
        val vehicle = seedVehicle()
        seedFuelEntry(
            vehicleId = vehicle.id,
            occurredOn = todayTehran,
            amountRials = 1_000_000L,
            volumeLiters = null,
            kilometers = 15_000L,
            isFullTank = false,
            unitPriceRialsPerLiter = null,
        )

        launchMainActivity()

        waitForTagText("homeMonthTotal", "۱۰۰٬۰۰۰ تومان")
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))
        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        waitForTag("monthlyDashboard").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_singleFullTankFuelEntryInsufficientForIntervalConsumption() {
        val vehicle = seedVehicle()
        seedFuelEntry(
            vehicleId = vehicle.id,
            occurredOn = todayTehran,
            amountRials = 1_200_000L,
            volumeLiters = "40",
            kilometers = 10_000L,
            isFullTank = true,
            unitPriceRialsPerLiter = 30_000L,
        )

        launchMainActivity()

        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))
        assertParentContainsText("homeFuelLatestPrice", "۳٬۰۰۰")
    }

    @Test
    fun t2_nonFullTankEntriesDoNotCreateFalseConsumptionIntervals() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 600_000L, volumeLiters = "20", kilometers = 10_000L, isFullTank = false)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 600_000L, volumeLiters = "20", kilometers = 10_500L, isFullTank = false)

        launchMainActivity()

        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))
    }

    @Test
    fun t2_partialThenFullWithoutPriorFullTankProducesNoInterval() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 600_000L, volumeLiters = "20", kilometers = 10_000L, isFullTank = false)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, isFullTank = true)

        launchMainActivity()

        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))
    }

    @Test
    fun t2_sameDayMultipleFuelEntriesOrderedByOccurredAtMinuteAccurately() {
        val vehicle = seedVehicle()
        // Morning full-tank baseline -> midday 20L / 250km (8.0) -> evening 30L / 500km (6.0), latest price 5,000
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 480)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 600_000L, volumeLiters = "20", kilometers = 20_250L, isFullTank = true, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 720)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_500_000L, volumeLiters = "30", kilometers = 20_750L, isFullTank = true, unitPriceRialsPerLiter = 50_000L, occurredAtMinute = 1080)

        launchMainActivity()

        assertParentContainsAnyText("homeFuelLatestConsumption", "۶٫۰", "۶")
        assertParentContainsText("homeFuelLatestPrice", "۵٬۰۰۰")
        assertParentContainsText("homeFuelLatestPrice", "امروز")
    }

    // =========================================================================
    // Stats, Overflow & Calendar Boundaries (9 tests)
    // =========================================================================

    @Test
    fun t2_largeLegacyRialsAmountsDoNotOverflowInHomeOrCostsTab() {
        val vehicle = seedVehicle()
        val cur = currentMonthStart()
        // Two entries of 5,000,000,000,000,000,000 Rials (5e18) each -> sum exceeds Long.MAX_VALUE (~9.22e18)
        val hugeRials = 5_000_000_000_000_000_000L
        seedEntry(vehicle.id, "repair", cur, amountRials = hugeRials)
        seedEntry(vehicle.id, "parts", cur, amountRials = hugeRials)

        launchMainActivity()

        // Total = 10,000,000,000,000,000,000 Rials = 1,000,000,000,000,000,000 Toman
        waitForTagText("homeMonthTotal", "۱٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰ تومان")

        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        waitForTag("monthlyDashboard").assertIsDisplayed()
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۱٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰ تومان")
    }

    @Test
    fun t2_leapEsfand1403Day30AggregatesCleanlyAcrossStatsAndCharts() {
        val vehicle = seedVehicle()
        val leapEsfand = jalaliDate(1403, 12, 30) // 2025-03-20
        seedFuelEntry(vehicle.id, leapEsfand, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "oil_change", leapEsfand, amountRials = 4_500_000L, kilometers = 10_000L)

        launchMainActivity()
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardMonth")
        clickTag("dashboardMonth")
        clickTag("dashboardMonth:1403-12")
        waitForTagText("dashboardMonth", "اسفند ۱۴۰۳")
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۶۰۰٬۰۰۰ تومان")

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardTimeframe:ALL_TIME")
        clickTag("dashboardTimeframe:ALL_TIME")
        scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
        waitForTag("dashboardSpendingChart").assertIsDisplayed()
    }

    @Test
    fun t2_previousYearAndOutOfRangeDatesHandledCleanlyAcrossTimeframes() {
        val vehicle = seedVehicle()
        val outOfRangeId = seedEntry(vehicle.id, "other", LocalDate.of(1910, 1, 1), amountRials = 250_000L)
        seedFuelEntry(vehicle.id, previousYearDate(month = 4, day = 10), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)

        launchMainActivity()
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardUnassigned:$outOfRangeId")
        waitForTag("dashboardUnassigned:$outOfRangeId").assertIsDisplayed()

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardTimeframe:PREVIOUS_YEAR")
        clickTag("dashboardTimeframe:PREVIOUS_YEAR")
        waitForTag("monthlyDashboard").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_standaloneOdometerReadingsContributeToDistanceTabWithoutEntries() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, monthsAgoDate(1), 20_000L)
        seedStandaloneOdometer(vehicle.id, todayTehran, 21_750L)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:DISTANCE")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۷۵۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۲۱٬۷۵۰")
    }

    @Test
    fun t2_unpricedAndZeroDistanceIntervalsDoNotProduceNanOrInfinityInCostPerKm() {
        val vehicle = seedVehicle()
        seedEntry(vehicle.id, "repair", todayTehran, amountRials = null, kilometers = 10_000L)
        seedEntry(vehicle.id, "wash", todayTehran, amountRials = 1_000_000L, kilometers = 10_000L, occurredAtMinute = 600)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:COSTS")
        scrollListToTag("monthlyDashboard", "dashboardCostPerKm")
        waitForTag("dashboardCostPerKm").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
        // Zero tracked distance -> Cost/km must report insufficient data / dash, NOT 0 Toman
        assertTrue(
            compose.onAllNodes(
                (hasTestTag("dashboardCostPerKm") or hasAnyAncestor(hasTestTag("dashboardCostPerKm"))) and
                    hasText("۰ تومان", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isEmpty(),
        )
        assertNodeTextMatchesAny(
            "dashboardCostPerKm",
            context.getString(R.string.home_consumption_insufficient),
            "داده",
            "کافی",
            "—",
            "نامشخص",
        )
    }

    @Test
    fun t2_mileageConflictBetweenEntriesDoesNotCrashStatsOrCharts() {
        val vehicle = seedVehicle()
        // Same-day minute-ordered odometer reversal (higher odometer earlier, lower odometer later)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 50_000L, occurredAtMinute = 540)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 48_000L, occurredAtMinute = 600)

        launchMainActivity()
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
    }

    @Test
    fun t2_farvardin1NewYearBoundarySeparatesThisYearFromPreviousYearStats() {
        val vehicle = seedVehicle()
        val curYear = currentJalaliYear()
        val prevYear = curYear - 1
        val prevEsfandEnd = jalaliDate(prevYear, 12, 29)
        val curFarvardinStart = jalaliDate(curYear, 1, 1)

        seedEntry(vehicle.id, "wash", prevEsfandEnd, amountRials = 2_000_000L, kilometers = 10_000L)
        seedEntry(vehicle.id, "oil_change", curFarvardinStart, amountRials = 6_000_000L, kilometers = 10_400L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")

        // Previous year = 200,000 Toman; YTD = 600,000 Toman; Total = 800,000 Toman
        assertLazyListContainsAnyText("monthlyDashboard", "۲۰۰٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۶۰۰٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۸۰۰٬۰۰۰")
    }

    @Test
    fun t2_consumptionBelowDisplayPrecisionShowsSubPointOneLiterSafely() {
        val vehicle = seedVehicle()
        // 1L over 3,000 km = 0.033 L/100km (< 0.05)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 30_000L, volumeLiters = "1", kilometers = 10_000L, isFullTank = true)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 30_000L, volumeLiters = "1", kilometers = 13_000L, isFullTank = true)

        launchMainActivity()
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_below_display_precision))
    }

    @Test
    fun t2_zeroTimeSpanSameDayReadingsUseSafeOneDayMinimumInDistanceTab() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 10_000L)
        seedStandaloneOdometer(vehicle.id, todayTehran, 10_350L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:DISTANCE")

        assertLazyListContainsAnyText("monthlyDashboard", "۳۵۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۰٬۳۵۰")
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
    }

    // =========================================================================
    // Calculator Digit Normalization & Invalid Input Boundaries (8 tests)
    // =========================================================================

    @Test
    fun t2_calculatorAcceptsPersianAndArabicIndicDigitsAndMixedSeparators() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:TRIP_COST")
        // Persian digits + Persian decimal separator ٫ + Arabic-Indic digits
        replaceTextTag("tripDistanceInput", "۲۰۰", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "٧٫٥", scrollTo = true)
        replaceTextTag("tripRateInput", "۳٬۰۰۰", scrollTo = true)

        // 200 * 7.5 / 100 = 15 L; 15 * 3,000 = 45,000 Toman
        waitForTagText("tripTotalFuel", "۱۵", scrollTo = true)
        waitForTagText("tripTotalCost", "۴۵٬۰۰۰", scrollTo = true)
    }

    @Test
    fun t2_calculatorRejectsZeroNegativeAndNonNumericInputsAcrossAllModes() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        // Trip cost: zero & negative & non-numeric
        scrollAndClickTag("tripMode:TRIP_COST")
        replaceTextTag("tripDistanceInput", "0", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "-5", scrollTo = true)
        replaceTextTag("tripRateInput", "abc", scrollTo = true)
        waitForTagText("tripTotalFuel", context.getString(R.string.trip_distance_invalid), scrollTo = true)

        // Reachable distance: zero budget
        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "0", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "8", scrollTo = true)
        scrollAndClickTag("ratePreset:3000")
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())

        // Fuel consumption: zero distance
        scrollAndClickTag("tripMode:FUEL_CONSUMPTION")
        replaceTextTag("tripDistanceInput", "0", scrollTo = true)
        replaceTextTag("tripFuelUsedInput", "20", scrollTo = true)
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_calculatorHandlesExtremeBudgetAndDecimalConsumptionWithoutOverflow() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "90000000", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "0.5", scrollTo = true)
        scrollAndClickTag("ratePreset:1500")

        // 90,000,000 / 1,500 = 60,000 L; at 0.5 L/100km -> 12,000,000 km
        waitForTagText("tripReachableDistance", "۱۲٬۰۰۰٬۰۰۰", scrollTo = true)
    }

    @Test
    fun t2_calculatorSwitchingModesPreservesOrResetsCompatibleFieldsCleanly() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REQUIRED_FUEL")
        replaceTextTag("tripDistanceInput", "100", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "8", scrollTo = true)
        waitForTagText("tripTotalFuel", "۸", scrollTo = true)

        scrollAndClickTag("tripMode:TRIP_COST")
        scrollAndClickTag("ratePreset:10000")
        waitForTagText("tripTotalCost", "۸۰٬۰۰۰", scrollTo = true)

        scrollAndClickTag("tripResetButton")
        waitForTagText("tripTotalCost", context.getString(R.string.trip_cost_prompt), scrollTo = true)
    }

    @Test
    fun t2_calculatorEmptyInputsShowPromptsInsteadOfZeros() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        waitForTagText("tripTotalFuel", context.getString(R.string.trip_fuel_prompt), scrollTo = true)
        waitForTagText("tripTotalCost", context.getString(R.string.trip_cost_prompt), scrollTo = true)
    }

    @Test
    fun t2_calculatorReachableDistanceRejectsZeroConsumptionAndNegativeLiters() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:LITERS")
        replaceTextTag("tripFuelUsedInput", "-10", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "0", scrollTo = true)

        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_calculatorRequiredFuelRejectsNegativeDistanceAndZeroConsumption() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REQUIRED_FUEL")
        replaceTextTag("tripDistanceInput", "-100", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "0", scrollTo = true)

        waitForTagText("tripTotalFuel", context.getString(R.string.trip_distance_invalid), scrollTo = true)
    }

    @Test
    fun t2_calculatorGroupedThousandsWithPersianAndLatinCommasComputeIdentically() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "۱٬۵۰۰٬۰۰۰", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "10", scrollTo = true)
        replaceTextTag("tripRateInput", "3,000", scrollTo = true)

        // 1,500,000 / 3,000 = 500 L; at 10 L/100km -> 5,000 km
        waitForTagText("tripReachableDistance", "۵٬۰۰۰", scrollTo = true)
    }

    // =========================================================================
    // Export CSV Injection, Special Characters & Empty Data Boundaries (8 tests)
    // =========================================================================

    @Test
    fun t2_csvExportEscapesQuotesCommasNewlinesAndFormulaInjectionPrefixes() {
        val vehicle = seedVehicle()
        // Unquoted injection payloads (would NOT be RFC-4180 quoted unless sanitized)
        seedFuelEntry(
            vehicleId = vehicle.id,
            occurredOn = todayTehran.minusDays(1),
            amountRials = 1_500_000L,
            volumeLiters = "50",
            kilometers = 12_000L,
            stationName = "=1+1",
            notes = "-2+3",
        )
        seedEntry(
            vehicleId = vehicle.id,
            category = "other",
            occurredOn = todayTehran.minusDays(1),
            amountRials = 200_000L,
            notes = "@SUM",
        )
        seedEntry(
            vehicleId = vehicle.id,
            category = "wash",
            occurredOn = todayTehran.minusDays(1),
            amountRials = 250_000L,
            notes = "+123",
        )
        // Quoted + newline payloads containing commas/quotes/newlines
        seedFuelEntry(
            vehicleId = vehicle.id,
            occurredOn = todayTehran,
            amountRials = 1_500_000L,
            volumeLiters = "50",
            kilometers = 12_500L,
            stationName = "=SUM(A1),\"آزادی\"",
            notes = "+cmd|' /C calc'!A0\nخط دوم",
        )

        launchMainActivity()
        openReportsExportFromTools()

        val csvFile = performSafCreateDocument(
            triggerButtonTag = "exportFullCsvButton",
            expectedMimeType = "text/csv",
            fileName = "injection-check.csv",
        )
        val csv = readUtf8BomCsv(csvFile)
        val rows = parseCsvRows(csv)
        assertTrue("Expected header + 4 rows, got ${rows.size}", rows.size >= 5)

        // Verify raw CSV has no unguarded formula prefixes even inside quotes
        listOf(",=1+1", ",\"=1+1", ",-2+3", ",\"-2+3", ",@SUM", ",\"@SUM", ",+123", ",\"+123", ",\"=SUM(", ",\"+cmd").forEach { bad ->
            assertFalse("Raw CSV must neutralize formula prefix '$bad'", csv.contains(bad))
        }

        // Verify parsed cells neutralize leading =, +, -, @ with a safe prefix (e.g. ')
        val dataCells = rows.drop(1).flatten()
        val suspiciousCells = dataCells.filter {
            it.contains("1+1") || it.contains("2+3") || it.contains("SUM") || it.contains("123") || it.contains("cmd")
        }
        assertTrue("Expected all 5 injection test payloads present in parsed CSV cells", suspiciousCells.size >= 5)
        for (cell in suspiciousCells) {
            val trimmed = cell.trimStart()
            assertFalse("Cell '$cell' must not start with '='", trimmed.startsWith("="))
            assertFalse("Cell '$cell' must not start with '+'", trimmed.startsWith("+"))
            assertFalse("Cell '$cell' must not start with '-'", trimmed.startsWith("-"))
            assertFalse("Cell '$cell' must not start with '@'", trimmed.startsWith("@"))
        }
        assertTrue("Station text must still be preserved safely", csv.contains("آزادی"))
        assertTrue("Quoted/escaped newline note must preserve second line", csv.contains("خط دوم"))
    }

    @Test
    fun t2_csvAndPdfExportHandleEmptyVehicleLedgerWithoutCrashing() {
        seedVehicle(displayLabel = "خودرو بدون ثبت")
        launchMainActivity()
        openReportsExportFromTools()

        val csvFile = performSafCreateDocument(
            triggerButtonTag = "exportFullCsvButton",
            expectedMimeType = "text/csv",
            fileName = "empty.csv",
        )
        val csv = readUtf8BomCsv(csvFile)
        assertTrue("Empty CSV should still emit header line", csv.lines().first().isNotBlank())

        val pdfFile = performSafCreateDocument(
            triggerButtonTag = "exportSellerPdfButton",
            expectedMimeType = "application/pdf",
            fileName = "empty-seller.pdf",
        )
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun t2_sellerPdfExportHandlesVehicleWithOnlyFuelAndNoServiceEntries() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L)

        launchMainActivity()
        openReportsExportFromTools()

        val pdfFile = performSafCreateDocument(
            triggerButtonTag = "exportSellerPdfButton",
            expectedMimeType = "application/pdf",
            fileName = "fuel-only-seller.pdf",
        )
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun t2_annualPdfExportHandlesYearWithNoEntriesGracefully() {
        val vehicle = seedVehicle()
        seedEntry(vehicle.id, "wash", currentMonthStart(), amountRials = 1_000_000L)

        launchMainActivity()
        openReportsExportFromTools()

        val pdfFile = performSafCreateDocument(
            triggerButtonTag = "exportAnnualPdfButton",
            expectedMimeType = "application/pdf",
            fileName = "annual-sparse.pdf",
        )
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun t2_csvExportPreservesUtf8BomAndMixedDirectionLatinPlatesOrModels() {
        val vehicle = seedVehicle(displayLabel = "Peugeot 206 - پژو ۲۰۶")
        seedEntry(vehicle.id, "parts", todayTehran, amountRials = 4_500_000L, notes = "Bosch 12V باتری")

        launchMainActivity()
        openReportsExportFromTools()

        val csvFile = performSafCreateDocument(
            triggerButtonTag = "exportFullCsvButton",
            expectedMimeType = "text/csv",
            fileName = "bidi.csv",
        )
        val csv = readUtf8BomCsv(csvFile)
        assertTrue(csv.contains("Bosch 12V باتری"))
    }

    @Test
    fun t2_csvExportNeutralizesTabCarriageReturnFormulaVariantsAndEscapesQuotes() {
        val vehicle = seedVehicle()
        seedEntry(vehicle.id, "other", todayTehran, amountRials = 100_000L, notes = "\t=HYPERLINK(\"x\")")
        seedEntry(vehicle.id, "wash", todayTehran, amountRials = 150_000L, notes = "سرویس \"ویژه\" با\r\nدو خط")

        launchMainActivity()
        openReportsExportFromTools()

        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "tab-quote.csv")
        val csv = readUtf8BomCsv(csvFile)
        val rows = parseCsvRows(csv)
        val cells = rows.drop(1).flatten()
        val formulaCell = cells.first { it.contains("HYPERLINK") }
        assertFalse("Leading tab formula must be neutralized", formulaCell.trimStart().startsWith("="))
        assertTrue("Doubled quotes and multiline note must round-trip via RFC 4180", cells.any { it.contains("\"ویژه\"") && it.contains("دو خط") })
    }

    @Test
    fun t2_sellerPdfExportPaginatesCleanlyAcross35ServiceEntries() {
        val vehicle = seedVehicle(displayLabel = "پژو ۴۰۵ طولانی")
        for (i in 1..35) {
            seedEntry(
                vehicle.id,
                if (i % 2 == 0) "oil_change" else "repair",
                todayTehran.minusDays((36 - i).toLong()),
                amountRials = 3_000_000L + i * 100_000L,
                kilometers = 50_000L + i * 250L,
                notes = "گزارش سرویس دوره‌ای شماره $i با توضیحات کامل فنی خودرو",
            )
        }

        launchMainActivity()
        openReportsExportFromTools()

        val pdfFile = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "multipage-seller.pdf")
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun t2_annualPdfExportHandlesLeapYearEsfand30AndAllSevenCategories() {
        val vehicle = seedVehicle()
        val leapDate = jalaliDate(1403, 12, 30)
        seedFuelEntry(vehicle.id, leapDate, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)
        listOf("oil_change", "repair", "insurance", "wash", "parts", "other").forEachIndexed { idx, cat ->
            seedEntry(vehicle.id, cat, jalaliDate(1403, (idx % 12) + 1, 15), amountRials = 1_000_000L * (idx + 1))
        }

        launchMainActivity()
        openReportsExportFromTools()

        scrollAndClickTag("exportAnnualYearSelector")
        scrollAndClickTag("exportAnnualYearOption:1403")
        compose.waitForIdle()

        val pdfFile = performSafCreateDocument("exportAnnualPdfButton", "application/pdf", "1403-all-cats.pdf")
        assertValidPdfFile(pdfFile)
    }

    // =========================================================================
    // Reminders Thresholds, Theme & Compact Accessibility Boundaries (8 tests)
    // =========================================================================

    @Test
    fun t2_settingsThresholdsClampNegativeOrInvalidInputsSafely() {
        seedVehicle()
        launchMainActivity()
        openSettingsFromHome()

        replaceTextTag("settingsEarlyWarningDays", "-10", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "-500", scrollTo = true)

        restartMainActivity()
        openSettingsFromHome()
        waitForTag("settingsEarlyWarningDays").performScrollTo()
        assertTrue(compose.onAllNodesWithText("-10").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("-500").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t2_mileageReminderWithoutVehicleOdometerShowsMissingMileageWarning() {
        val vehicle = seedVehicle()
        seedReminder(vehicle.id, "تعویض شمع", dueKilometers = 30_000L)

        launchMainActivity()
        openRemindersFromHome()

        scrollListToTag("remindersScreen", "reminders_upcoming_section")
        waitForText(context.getString(R.string.reminder_missing_mileage), substring = true).assertIsDisplayed()
    }

    @Test
    fun t2_darkThemeRendersHomeChartsCalculatorAndRemindersWithoutCrash() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_600L, unitPriceRialsPerLiter = 30_000L)
        seedReminder(vehicle.id, "روغن", dueKilometers = 15_000L)

        launchMainActivity(themeMode = ThemeMode.DARK)
        waitForTag("homeScreen").assertIsDisplayed()
        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        waitForTag("tripCalculatorScreen").assertIsDisplayed()
        scrollAndClickTag("tripBackButton")

        openHomeTab()
        openRemindersFromHome()
        waitForTag("remindersScreen").assertIsDisplayed()
    }

    @Test
    fun t2_lightThemeRendersHomeChartsCalculatorAndRemindersWithoutCrash() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_600L, unitPriceRialsPerLiter = 30_000L)
        seedReminder(vehicle.id, "فیلتر هوا", dueOn = todayTehran.plusDays(10))

        launchMainActivity(themeMode = ThemeMode.LIGHT)
        waitForTag("homeScreen").assertIsDisplayed()
        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
        waitForTag("dashboardSpendingChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        waitForTag("tripCalculatorScreen").assertIsDisplayed()
        scrollAndClickTag("tripBackButton")

        openHomeTab()
        openRemindersFromHome()
        waitForTag("remindersScreen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun t2_compact320dpAnd150PercentFontScaleRtlMeets48dpTargetsAcrossAllGoldenCoreScreens() {
        RuntimeEnvironment.setFontScale(1.5f)
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)
        val remId = seedReminder(vehicle.id, "تعویض روغن", dueKilometers = 12_000L)

        launchMainActivity(themeMode = ThemeMode.DARK)

        // 1. Home touch targets >= 48dp
        assertMinimumTouchTarget("entryFab", 48.dp)
        assertMinimumTouchTarget("homeOpenVehicleSwitcher", 48.dp)
        assertMinimumTouchTarget("homeRemindersAction", 48.dp)
        assertMinimumTouchTarget("homeOpenDashboard", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("homeTrendsSparklineCard", 48.dp, scrollTo = true)

        // 2. MonthlyDashboardScreen touch targets >= 48dp
        openDashboardFromHome()
        assertMinimumTouchTarget("dashboardTab:FILL_UPS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:COSTS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:DISTANCE", 48.dp)
        assertMinimumTouchTarget("dashboardTab:CHARTS", 48.dp)
        assertMinimumTouchTarget("dashboardMonth", 48.dp, listTag = "monthlyDashboard")
        clickTag("dashboardTab:CHARTS")
        assertMinimumTouchTarget("dashboardTimeframe:ALL_TIME", 48.dp, listTag = "monthlyDashboard")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        // 3. TripCalculatorScreen touch targets >= 48dp (scrolled)
        openTripCalculatorFromTools()
        assertMinimumTouchTarget("tripBackButton", 48.dp)
        assertMinimumTouchTarget("tripMode:TRIP_COST", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("ratePreset:3000", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("tripResetButton", 48.dp, scrollTo = true)
        scrollAndClickTag("tripBackButton")

        // 4. ReportsExportScreen touch targets >= 48dp
        scrollAndClickTag("toolsCard:reportsExport")
        waitForTag("reportsExportScreen")
        assertMinimumTouchTarget("exportSellerPdfButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportAnnualPdfButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportFullCsvButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportAnnualYearSelector", 48.dp, scrollTo = true)
        navigateBackViaAnyTopBar()
        waitForTag("toolsHubScreen")

        // 5. BackupSettingsScreen touch targets >= 48dp
        scrollAndClickTag("toolsCard:settingsBackup")
        waitForTag("backupSettings")
        assertMinimumTouchTarget("themeMode:DARK", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("settingsEarlyWarningDays", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("settingsEarlyWarningKm", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("backupExport", 48.dp, scrollTo = true)
        navigateBackViaTopBar()

        // 6. RemindersScreen touch targets >= 48dp
        openHomeTab()
        openRemindersFromHome()
        assertMinimumTouchTarget("reminderComplete:$remId", 48.dp, listTag = "remindersScreen")
    }

    @Test
    fun t2_zeroEarlyWarningThresholdsDisableApproachingUntilExactDue() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 50_000L)
        val kmRemId = seedReminder(vehicle.id, "فیلتر بنزین", dueKilometers = 50_001L)
        val dateRemId = seedReminder(vehicle.id, "بیمه فردا", dueOn = todayTehran.plusDays(1))

        launchMainActivity()
        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningDays", "0", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "0", scrollTo = true)
        navigateBackViaTopBar()

        openRemindersFromHome()
        // With 0 warning window, remaining > 0 stays NORMAL (fraction == 0f)
        assertReminderProgressFraction(kmRemId, 0.0f..0.05f)
        assertReminderProgressFraction(dateRemId, 0.0f..0.05f)
    }

    @Test
    fun t2_nonNumericThresholdInputInSettingsSafelyIgnoredWithoutCrash() {
        seedVehicle()
        launchMainActivity()
        openSettingsFromHome()

        replaceTextTag("settingsEarlyWarningDays", "abc", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "", scrollTo = true)

        restartMainActivity()
        openSettingsFromHome()
        waitForTag("settingsEarlyWarningDays").performScrollTo().assertIsDisplayed()
        waitForTag("settingsEarlyWarningKm").performScrollTo().assertIsDisplayed()
        assertTrue(container.reminderPreferences.thresholds.value.earlyWarningDays >= 0)
        assertTrue(container.reminderPreferences.thresholds.value.earlyWarningKm >= 0L)
    }

    @Test
    fun t2_serviceReminderToggleWithoutMileageOnVehicleWithNoOdometerSavesCleanly() {
        val vehicle = seedVehicle()
        launchMainActivity()

        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        replaceTextTag("ledgerAmount", "500000", scrollTo = true)
        scrollAndClickTag("entryCreateServiceReminderToggle")
        clickTag("ledgerSave")

        waitForTag("homeScreen").assertIsDisplayed()
        val reminders = runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first() }
        assertTrue("Expected date-based fallback reminder or clean save", reminders.all { it.state == "active" })
    }
}
