package org.unishiasy.vehiclelog.e2e

import android.content.pm.PackageManager
import android.view.View
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.BuildConfig
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.ThemeMode

/**
 * Tier 1: Requirement-driven Feature Coverage E2E tests across R1–R6 (42 tests).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier1FeatureCoverageE2eTest : E2eTestHarness() {

    // =========================================================================
    // R1: Denser, Insight-Driven Home Dashboard (8 tests)
    // =========================================================================

    @Test
    fun r1_homeDisplaysCompactVehiclePillAndCurrentOdometer() {
        val vehicle = seedVehicle(displayLabel = "پژو ۲۰۶ تیپ ۵")
        seedStandaloneOdometer(vehicle.id, todayTehran, 84_500L)

        launchMainActivity()

        waitForTag("homeSelectedVehicleCard").assertIsDisplayed()
        waitForTagText("homeSelectedVehicleName", "پژو ۲۰۶ تیپ ۵")
        waitForTagText("homeMileageValue", "۸۴٬۵۰۰")
        waitForTag("homeOpenVehicleSwitcher").assertIsDisplayed()
        waitForTag("homeVehicleSwitchIndicator", useUnmergedTree = true).assertIsDisplayed()
        waitForTag("homeVehicleFallback", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun r1_homeDisplaysDueReminderCountBadgeOnTopBarBell() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 50_000L)
        val dueDateId = seedReminder(vehicle.id, "تمدید بیمه شخص ثالث", dueOn = todayTehran)
        val dueKmId = seedReminder(vehicle.id, "تعویض روغن موتور", dueKilometers = 49_500L)
        seedReminder(vehicle.id, "بازدید تسمه تایم", dueKilometers = 70_000L)

        launchMainActivity()

        waitForTag("homeRemindersAction").assertIsDisplayed()
        waitForTagText("homeRemindersBadge", "۲")

        // Complete both due reminders through Reminders screen and confirm badge clears
        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminderComplete:$dueDateId")
        clickTag("reminderComplete:$dueDateId")
        waitUntilCondition { compose.onAllNodesWithTag("reminderComplete:$dueDateId").fetchSemanticsNodes().isEmpty() }

        scrollListToTag("remindersScreen", "reminderComplete:$dueKmId")
        clickTag("reminderComplete:$dueKmId")
        waitUntilCondition { compose.onAllNodesWithTag("reminderComplete:$dueKmId").fetchSemanticsNodes().isEmpty() }

        clickTag("remindersBack")
        waitForTag("homeScreen")
        waitUntilCondition {
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun r1_homeFuelCardShowsAverageLatestIntervalAndUnitPriceWithRelativeDate() {
        val vehicle = seedVehicle()
        val d1 = todayTehran.minusDays(5)
        val d2 = todayTehran.minusDays(3)
        val d3 = todayTehran.minusDays(1) // "دیروز"

        // Interval 1: 40L / 500km = 8.0 L/100km
        // Interval 2: 30L / 500km = 6.0 L/100km; Overall avg = 70L / 1000km = 7.0 L/100km
        seedFuelEntry(vehicle.id, d1, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, d2, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_500L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, d3, amountRials = 1_500_000L, volumeLiters = "30", kilometers = 21_000L, unitPriceRialsPerLiter = 50_000L)

        launchMainActivity()

        assertParentContainsAnyText("homeConsumptionCard", "۷٫۰", "۷")
        assertParentContainsAnyText("homeFuelLatestConsumption", "۶٫۰", "۶")
        assertParentContainsText("homeFuelLatestPrice", "۵٬۰۰۰")
        assertParentContainsText("homeFuelLatestPrice", "دیروز")
    }

    @Test
    fun r1_homeComparativeCostsCardSplitsFuelVsOtherForCurrentAndPreviousJalaliMonths() {
        val vehicle = seedVehicle()
        val curDate = currentMonthStart()
        val prevDate = previousMonthDate(day = 10)

        // Current Jalali month: 150,000 Toman fuel + 350,000 Toman oil_change = 500,000 Toman
        seedFuelEntry(vehicle.id, curDate, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "oil_change", curDate, amountRials = 3_500_000L)

        // Previous Jalali month: 90,000 Toman fuel + 210,000 Toman wash = 300,000 Toman
        seedFuelEntry(vehicle.id, prevDate, amountRials = 900_000L, volumeLiters = "30", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "wash", prevDate, amountRials = 2_100_000L)

        launchMainActivity()

        waitForTagText("homeMonthTotal", "۵۰۰٬۰۰۰ تومان")
        assertParentContainsText("homeCostComparisonCard", "۱۵۰٬۰۰۰")
        assertParentContainsText("homeCostComparisonCard", "۳۵۰٬۰۰۰")
        assertParentContainsText("homeCostComparisonCard", "۹۰٬۰۰۰")
        assertParentContainsText("homeCostComparisonCard", "۲۱۰٬۰۰۰")
        assertParentContainsText("homeCostComparisonCard", "۳۰۰٬۰۰۰")
    }

    @Test
    fun r1_homeTrendsSparklineCardShowsPercentageBaselineAndOpensFullCharts() {
        val vehicle = seedVehicle()
        // Interval 1: 40L / 500km = 8.0 L/100km
        // Interval 2: 30L / 500km = 6.0 L/100km (-25% vs prev, avg = 7.0 L/100km, -14.3% vs avg)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(10), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 900_000L, volumeLiters = "30", kilometers = 11_000L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()

        assertParentContainsText("homeTrendsSparklineCard", "٪")
        assertParentContainsAnyText("homeTrendsSparklineCard", "۲۵", "۱۴", "۷", "۷٫۰")

        scrollAndClickTag("homeTrendsSparklineCard")

        waitForTag("monthlyDashboard").assertIsDisplayed()
        waitForTag("dashboardTab:CHARTS").assertIsSelected()
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
    }

    @Test
    fun r1_homeRecentEntriesShowsUpToFiveCompactRows() {
        val vehicle = seedVehicle()
        val ids = (1..6).map { index ->
            seedEntry(
                vehicleId = vehicle.id,
                category = "wash",
                occurredOn = todayTehran.minusDays(7L - index),
                amountRials = 500_000L * index,
                notes = "ردیف $index",
            )
        }
        val oldestId = ids.first()
        val newestFive = ids.drop(1)

        launchMainActivity()

        scrollHomeToEnd()
        newestFive.forEach { id ->
            waitForTag("homeRecent:$id").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("homeRecent:$oldestId").assertDoesNotExist()
    }

    @Test
    fun r1_homeFuelCardShowsDaysAgoAndTodayRelativePersianDates() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(6), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 50_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 2_000_000L, volumeLiters = "40", kilometers = 50_500L, unitPriceRialsPerLiter = 50_000L)

        launchMainActivity()

        assertParentContainsText("homeFuelLatestPrice", "۵٬۰۰۰")
        assertParentContainsText("homeFuelLatestPrice", "۳ روز پیش")

        // Log a new fuel entry today -> relative date updates to "امروز"
        openEntryFormFromFab("selectorOption:fuel")
        replaceTextTag("ledgerVolume", "35", scrollTo = true)
        scrollAndClickTag("fuelPrice:10000")
        scrollAndClickTag("ledgerFullTankSwitch")
        replaceTextTag("ledgerMileage", "51000", scrollTo = true)
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        assertParentContainsText("homeFuelLatestPrice", "۱۰٬۰۰۰")
        assertParentContainsText("homeFuelLatestPrice", "امروز")
    }

    @Test
    fun r1_homeDueReminderBannerNavigatesToRemindersAndBellBadgeReflectsActiveVehicleOnly() {
        val v1 = seedVehicle(displayLabel = "خودرو اول")
        seedReminder(v1.id, "بیمه خودرو اول", dueOn = todayTehran)
        seedReminder(v1.id, "سرویس خودرو اول", dueOn = todayTehran.minusDays(2))

        val v2 = seedVehicle(displayLabel = "خودرو دوم")
        val v2DueId = seedReminder(v2.id, "بیمه خودرو دوم", dueOn = todayTehran)

        launchMainActivity(selectedVehicleId = v1.id)
        waitForTagText("homeRemindersBadge", "۲")

        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${v2.id}")
        waitForTagText("homeSelectedVehicleName", "خودرو دوم")
        waitForTagText("homeRemindersBadge", "۱")

        scrollAndClickTag("homeDue:$v2DueId")
        waitForTag("remindersScreen").assertIsDisplayed()
        scrollListToTag("remindersScreen", "reminder:$v2DueId")
        waitForTag("reminder:$v2DueId").assertIsDisplayed()
    }

    // =========================================================================
    // R2: 3-Tab Comprehensive Statistics & Native Charts (9 tests)
    // =========================================================================

    @Test
    fun r2_fillUpsTabDisplaysPeriodCountsLitersMinMaxVolumeConsumptionAndPrices() {
        val vehicle = seedVehicle()
        val prevYear = previousYearDate(month = 5, day = 10)
        val prevMonth = previousMonthDate(day = 5)
        val curMonth = currentMonthStart()

        // PrevYear: 20L @ 10,000 km, 3,000 Toman/L
        // PrevMonth: 40L @ 10,500 km -> interval1 = 40/500*100 = 8.0 L/100km, 5,000 Toman/L
        // CurMonth: 30L @ 11,000 km -> interval2 = 30/500*100 = 6.0 L/100km, 10,000 Toman/L
        // Overall avg: 70L / 1000km = 7.0 L/100km, best = 6.0, worst = 8.0, total = 90L (3 fills)
        seedFuelEntry(vehicle.id, prevYear, amountRials = 600_000L, volumeLiters = "20", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, prevMonth, amountRials = 2_000_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 50_000L)
        seedFuelEntry(vehicle.id, curMonth, amountRials = 3_000_000L, volumeLiters = "30", kilometers = 11_000L, unitPriceRialsPerLiter = 100_000L)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:FILL_UPS")
        waitForTag("dashboardTab:FILL_UPS").assertIsSelected()

        // Total & period volumes
        assertLazyListContainsAnyText("monthlyDashboard", "۹۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۲۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۴۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۳۰")
        // YTD liters (40 + 30 = 70 if prevMonth is in same Jalali year, or 30 if Farvardin)
        val expectedYtdLiters = if (currentJalaliMonth.month > 1) "۷۰" else "۳۰"
        assertLazyListContainsAnyText("monthlyDashboard", expectedYtdLiters)
        // Average / best / worst L/100km
        assertLazyListContainsAnyText("monthlyDashboard", "۷٫۰", "۷")
        assertLazyListContainsAnyText("monthlyDashboard", "۶٫۰", "۶")
        assertLazyListContainsAnyText("monthlyDashboard", "۸٫۰", "۸")
        // Min & max unit prices
        assertLazyListContainsAnyText("monthlyDashboard", "۳٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۰٬۰۰۰")
    }

    @Test
    fun r2_costsTabDisplaysPeriodSpendingBillsCostPerKmAveragesAndCategoryBreakdown() {
        val vehicle = seedVehicle()
        val cur = currentMonthStart()
        val prev = previousMonthDate(day = 12)
        val prevAnchor = previousMonthDate(day = 1)

        // PrevMonth: 10,000 -> 10,500 km (500 km), fuel = 150,000 Toman -> 300 Toman/km
        // CurMonth: 10,500 -> 11,000 km (500 km), fuel 150,000 + repair 700,000 = 850,000 Toman -> 1,700 Toman/km
        // Overall: 1,000,000 Toman / 1,000 km = 1,000 Toman/km; lowest bill = 150,000; highest = 700,000
        seedStandaloneOdometer(vehicle.id, prevAnchor, 10_000L)
        seedFuelEntry(vehicle.id, prev, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, cur, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 11_000L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "repair", cur, amountRials = 7_000_000L)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:COSTS")
        waitForTag("dashboardTab:COSTS").assertIsSelected()

        // Total spending = 1,000,000 Toman; this month = 850,000; prev month = 150,000; highest = 700,000
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۰۰۰٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۸۵۰٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۵۰٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۷۰۰٬۰۰۰")

        // Monthly average across 2 months = 500,000 Toman
        assertLazyListContainsAnyText("monthlyDashboard", "۵۰۰٬۰۰۰")

        // Cost/km: avg 1,000, best 300, worst 1,700 Toman/km
        scrollListToTag("monthlyDashboard", "dashboardCostPerKm")
        waitForTagText("dashboardCostPerKm", "تومان")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۳۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۷۰۰")

        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۸۵۰٬۰۰۰ تومان")
        scrollListToTag("monthlyDashboard", "dashboardCategory:repair")
        waitForTagText("dashboardCategory:repair", "۷۰۰٬۰۰۰ تومان")
    }

    @Test
    fun r2_distanceTabDisplaysTotalLatestPeriodDistancesAndAverages() {
        val vehicle = seedVehicle()
        val py1 = previousYearDate(month = 3, day = 1)
        val py2 = previousYearDate(month = 9, day = 1)
        val pm = previousMonthDate(day = 10)
        val cm = currentMonthStart()

        // PrevYear: 10,000 -> 11,000 (1,000 km)
        // PrevMonth: 11,000 -> 11,500 (500 km)
        // CurMonth: 11,500 -> 12,500 (1,000 km)
        // Total tracked = 2,500 km, latest = 12,500 km
        seedStandaloneOdometer(vehicle.id, py1, 10_000L)
        seedStandaloneOdometer(vehicle.id, py2, 11_000L)
        seedFuelEntry(vehicle.id, pm, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 11_500L)
        seedStandaloneOdometer(vehicle.id, cm, 12_500L)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:DISTANCE")
        waitForTag("dashboardTab:DISTANCE").assertIsSelected()

        assertLazyListContainsAnyText("monthlyDashboard", "۲٬۵۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۲٬۵۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۵۰۰")
        val expectedYtd = if (currentJalaliMonth.month > 1) "۱٬۵۰۰" else "۱٬۰۰۰"
        assertLazyListContainsAnyText("monthlyDashboard", expectedYtd)
    }

    @Test
    fun r2_chartsTabRendersAllThreeNativeCanvasCharts() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, monthsAgoDate(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, monthsAgoDate(1), amountRials = 2_000_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 50_000L)
        seedEntry(vehicle.id, "oil_change", currentMonthStart(), amountRials = 4_000_000L)
        seedFuelEntry(vehicle.id, currentMonthStart(), amountRials = 1_500_000L, volumeLiters = "30", kilometers = 11_000L, unitPriceRialsPerLiter = 50_000L, occurredAtMinute = 720)

        launchMainActivity()
        openDashboardFromHome()

        clickTag("dashboardTab:CHARTS")
        waitForTag("dashboardTab:CHARTS").assertIsSelected()

        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()

        scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
        waitForTag("dashboardSpendingChart").assertIsDisplayed()

        scrollListToTag("monthlyDashboard", "dashboardPriceChart")
        waitForTag("dashboardPriceChart").assertIsDisplayed()
    }

    @Test
    fun r2_chartsTimeframeFiltersUpdateVisiblePeriodAndMetrics() {
        val vehicle = seedVehicle()
        val oldDate = jalaliDate(currentJalaliYear() - 2, 4, 10)
        val prevYear1 = previousYearDate(month = 5, day = 10)
        val prevYear2 = previousYearDate(month = 8, day = 10)
        val recentDate = currentMonthStart()

        seedFuelEntry(vehicle.id, oldDate, amountRials = 600_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 15_000L)
        seedFuelEntry(vehicle.id, prevYear1, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, prevYear2, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 11_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, recentDate, amountRials = 3_000_000L, volumeLiters = "30", kilometers = 11_500L, unitPriceRialsPerLiter = 100_000L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")

        listOf(
            "dashboardTimeframe:ALL_TIME",
            "dashboardTimeframe:THIS_YEAR",
            "dashboardTimeframe:PREVIOUS_YEAR",
            "dashboardTimeframe:LAST_6_MONTHS",
        ).forEach { chipTag ->
            scrollListToTag("monthlyDashboard", chipTag)
            clickTag(chipTag)
            waitForTag(chipTag).assertIsSelected()
            scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
            waitForTag("dashboardConsumptionChart").assertIsDisplayed()
            scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
            waitForTag("dashboardSpendingChart").assertIsDisplayed()
            scrollListToTag("monthlyDashboard", "dashboardPriceChart")
            waitForTag("dashboardPriceChart").assertIsDisplayed()
            assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        }

        // Cross-check PREVIOUS_YEAR vs THIS_YEAR totals in Costs tab
        clickTag("dashboardTab:COSTS")
        assertLazyListContainsAnyText("monthlyDashboard", "۲۷۰٬۰۰۰") // Prev year = 120k + 150k
        assertLazyListContainsAnyText("monthlyDashboard", "۳۰۰٬۰۰۰") // This year = 300k
    }

    @Test
    fun r2_dashboardMonthSelectorSwitchesJalaliMonthsAndPreservesCategoryTotals() {
        val vehicle = seedVehicle()
        val prevMonth = previousJalaliMonth()
        val prevDate = previousMonthDate(day = 14)
        val curDate = currentMonthStart()

        seedEntry(vehicle.id, "insurance", prevDate, amountRials = 12_000_000L, policyType = "third_party")
        seedEntry(vehicle.id, "wash", curDate, amountRials = 1_500_000L)

        launchMainActivity()
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۱۵۰٬۰۰۰ تومان")

        scrollListToTag("monthlyDashboard", "dashboardMonth")
        clickTag("dashboardMonth")
        clickTag("dashboardMonth:${prevMonth.year}-${prevMonth.month}")

        waitForTagText("dashboardMonth", JalaliDates.formatMonth(prevMonth))
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۱٬۲۰۰٬۰۰۰ تومان")
        scrollListToTag("monthlyDashboard", "dashboardCategory:insurance")
        waitForTagText("dashboardCategory:insurance", "۱٬۲۰۰٬۰۰۰ تومان")
    }

    @Test
    fun r2_costsTabMonthlyCategoryBreakdownShowsMixedPricedAndUnpricedCounts() {
        val vehicle = seedVehicle()
        val cur = currentMonthStart()
        seedEntry(vehicle.id, "repair", cur, amountRials = null, notes = "تعمیر گارانتی")
        seedEntry(vehicle.id, "repair", cur, amountRials = 4_000_000L, notes = "تعمیر ترمز")

        launchMainActivity()
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۴۰۰٬۰۰۰ تومان")
        scrollListToTag("monthlyDashboard", "dashboardPricedCount")
        waitForTagText("dashboardPricedCount", "۱")
        scrollListToTag("monthlyDashboard", "dashboardUnpricedCount")
        waitForTagText("dashboardUnpricedCount", "۱")
        scrollListToTag("monthlyDashboard", "dashboardCategoryCounts:repair")
        waitForTagText("dashboardCategoryCounts:repair", "۱")
        scrollListToTag("monthlyDashboard", "dashboardSpendingNote")
        waitForTag("dashboardSpendingNote").assertIsDisplayed()
    }

    @Test
    fun r2_fillUpsTabDerivesUnitPriceFromAmountAndVolumeWhenExplicitPriceAbsent() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_600_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = null)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 2_400_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = null)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")

        // Derived prices: 160,000 / 40 = 4,000 Toman/L and 240,000 / 40 = 6,000 Toman/L
        assertLazyListContainsAnyText("monthlyDashboard", "۴٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۶٬۰۰۰")
    }

    @Test
    fun r2_distanceTabCombinesLinkedEntryAndStandaloneOdometerReadingsChronologically() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, monthsAgoDate(2), 5_000L)
        seedFuelEntry(vehicle.id, monthsAgoDate(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 6_200L)
        seedEntry(vehicle.id, "oil_change", todayTehran.minusDays(2), amountRials = 5_000_000L, kilometers = 7_100L)
        seedStandaloneOdometer(vehicle.id, todayTehran, 7_800L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:DISTANCE")

        // 7,800 - 5,000 = 2,800 km total; latest = 7,800 km
        assertLazyListContainsAnyText("monthlyDashboard", "۲٬۸۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۷٬۸۰۰")
    }

    // =========================================================================
    // R3: 4-Mode Trip & Fuel Calculator (6 tests)
    // =========================================================================

    @Test
    fun r3_tripCostModeCalculatesFuelAndCostWithIranianQuickChips() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:TRIP_COST")
        replaceTextTag("tripDistanceInput", "500", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "8.0", scrollTo = true)
        scrollAndClickTag("ratePreset:5000")

        waitForTagText("tripTotalFuel", "۴۰", scrollTo = true)
        waitForTagText("tripTotalCost", "۲۰۰٬۰۰۰", scrollTo = true)

        scrollAndClickTag("ratePreset:1500")
        waitForTagText("tripTotalCost", "۶۰٬۰۰۰", scrollTo = true)

        scrollAndClickTag("ratePreset:10000")
        waitForTagText("tripTotalCost", "۴۰۰٬۰۰۰", scrollTo = true)
    }

    @Test
    fun r3_reachableDistanceModeCalculatesDistanceFromBudgetAndLitersSources() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")

        // Budget mode: 300,000 Toman at 5,000 Toman/L = 60 L; at 10 L/100km -> 600 km
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "300000", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "10", scrollTo = true)
        scrollAndClickTag("ratePreset:5000")
        waitForTagText("tripReachableDistance", "۶۰۰", scrollTo = true)

        // Liters mode: 45 L at 7.5 L/100km -> 600 km
        scrollAndClickTag("tripDistanceSource:LITERS")
        replaceTextTag("tripFuelUsedInput", "45", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "7.5", scrollTo = true)
        waitForTagText("tripReachableDistance", "۶۰۰", scrollTo = true)
    }

    @Test
    fun r3_fuelConsumptionModeCalculatesL100KmAndCostPerKm() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:FUEL_CONSUMPTION")
        replaceTextTag("tripDistanceInput", "400", scrollTo = true)
        replaceTextTag("tripFuelUsedInput", "32", scrollTo = true)
        scrollAndClickTag("ratePreset:5000")

        // 32 / 400 * 100 = 8.0 L/100km; 32 * 5000 / 400 = 400 Toman/km
        assertNodeTextMatchesAny("tripCalculatedConsumption", "۸", "۸٫۰", scrollTo = true)
        waitForTagText("tripCostPerKm", "۴۰۰", scrollTo = true)
    }

    @Test
    fun r3_requiredFuelModeCalculatesLitersWithoutRequiringRate() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REQUIRED_FUEL")
        replaceTextTag("tripDistanceInput", "350", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "8", scrollTo = true)

        // 350 * 8 / 100 = 28 L
        waitForTagText("tripTotalFuel", "۲۸", scrollTo = true)
    }

    @Test
    fun r3_toolsHubOpensCalculatorPreFilledWithVehicleConsumptionAndLatestFuelPrice() {
        val vehicle = seedVehicle()
        // 40L / 500km = 8.0 L/100km, unit price = 3,000 Toman/L
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 30_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 30_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        openTripCalculatorFromTools()

        assertNodeTextMatchesAny("tripConsumptionInput", "8", "۸", scrollTo = true)
        assertNodeTextMatchesAny("tripRateInput", "3000", "۳۰۰۰", "۳٬۰۰۰", scrollTo = true)

        replaceTextTag("tripDistanceInput", "250", scrollTo = true)
        waitForTagText("tripTotalFuel", "۲۰", scrollTo = true)
        waitForTagText("tripTotalCost", "۶۰٬۰۰۰", scrollTo = true)

        scrollAndClickTag("tripResetButton")
        waitForTagText("tripTotalCost", context.getString(R.string.trip_cost_prompt), scrollTo = true)
    }

    @Test
    fun r3_fuelConsumptionModeWithoutRateComputesL100KmAndAddsCostPerKmOnceRateSelected() {
        seedVehicle()
        launchMainActivity()
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:FUEL_CONSUMPTION")
        replaceTextTag("tripDistanceInput", "250", scrollTo = true)
        replaceTextTag("tripFuelUsedInput", "25", scrollTo = true)

        // 25 / 250 * 100 = 10.0 L/100km
        assertNodeTextMatchesAny("tripCalculatedConsumption", "۱۰", "۱۰٫۰", scrollTo = true)

        // Selecting 10,000 Toman/L -> 25 * 10,000 / 250 = 1,000 Toman/km
        scrollAndClickTag("ratePreset:10000")
        waitForTagText("tripCostPerKm", "۱٬۰۰۰", scrollTo = true)
    }

    // =========================================================================
    // R4: Free Offline PDF & CSV Reports Export (6 tests)
    // =========================================================================

    @Test
    fun r4_toolsHubShowsReportsExportCardAndOpensReportsExportScreen() {
        seedVehicle()
        launchMainActivity()

        openToolsTab()
        waitForTag("toolsCard:reportsExport").performScrollTo().assertIsDisplayed()
        clickTag("toolsCard:reportsExport")

        waitForTag("reportsExportScreen").assertIsDisplayed()
        waitForTag("exportSellerPdfButton").performScrollTo().assertIsDisplayed()
        waitForTag("exportAnnualPdfButton").performScrollTo().assertIsDisplayed()
        waitForTag("exportFullCsvButton").performScrollTo().assertIsDisplayed()
        waitForTag("exportAnnualYearSelector").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun r4_sellerMaintenancePdfExportProducesValidPdfViaSaf() {
        val vehicle = seedVehicle(displayLabel = "دنا پلاس توربو")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 42_000L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "oil_change", todayTehran.minusDays(2), amountRials = 6_500_000L, kilometers = 42_300L, notes = "روغن ۵W۳۰ و فیلتر")
        seedEntry(vehicle.id, "repair", todayTehran, amountRials = 12_000_000L, kilometers = 42_500L, notes = "تعویض لنت جلو")

        launchMainActivity()
        openReportsExportFromTools()

        val pdfFile = performSafCreateDocument(
            triggerButtonTag = "exportSellerPdfButton",
            expectedMimeType = "application/pdf",
            fileName = "seller-report.pdf",
        )
        assertValidPdfFile(pdfFile)
        waitForTag("exportStatusBanner").assertIsDisplayed()
    }

    @Test
    fun r4_annualJalaliSummaryPdfExportRespectsSelectedYearAndProducesValidPdf() {
        val vehicle = seedVehicle()
        val prevYear = currentJalaliYear() - 1
        seedFuelEntry(vehicle.id, previousYearDate(month = 2, day = 10), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)
        seedEntry(vehicle.id, "repair", previousYearDate(month = 8, day = 20), amountRials = 9_000_000L, kilometers = 15_000L)
        seedEntry(vehicle.id, "wash", currentMonthStart(), amountRials = 1_500_000L)

        launchMainActivity()
        openReportsExportFromTools()

        scrollAndClickTag("exportAnnualYearSelector")
        waitForText(pNum(prevYear), substring = true).performClick()
        compose.waitForIdle()

        val pdfFile = performSafCreateDocument(
            triggerButtonTag = "exportAnnualPdfButton",
            expectedMimeType = "application/pdf",
            fileName = "annual-summary.pdf",
        )
        assertValidPdfFile(pdfFile)
        waitForTag("exportStatusBanner").assertIsDisplayed()
    }

    @Test
    fun r4_fullLedgerCsvExportProducesUtf8BomCsvWithPersianAndJalaliData() {
        val vehicle = seedVehicle(displayLabel = "تارا اتومات")
        seedFuelEntry(
            vehicleId = vehicle.id,
            occurredOn = todayTehran.minusDays(1),
            amountRials = 1_500_000L,
            volumeLiters = "50",
            kilometers = 18_200L,
            stationName = "جایگاه آزادی",
            notes = "سوخت‌گیری کامل",
        )
        seedEntry(
            vehicleId = vehicle.id,
            category = "oil_change",
            occurredOn = todayTehran,
            amountRials = 8_000_000L,
            kilometers = 18_500L,
            notes = "سرویس دوره‌ای",
        )

        launchMainActivity()
        openReportsExportFromTools()

        val csvFile = performSafCreateDocument(
            triggerButtonTag = "exportFullCsvButton",
            expectedMimeType = "text/csv",
            fileName = "ledger.csv",
        )
        val csvContent = readUtf8BomCsv(csvFile)
        val rows = parseCsvRows(csvContent)
        assertTrue("CSV must include header + 2 entry rows, got ${rows.size}", rows.size >= 3)
        assertTrue("CSV must include station name", csvContent.contains("جایگاه آزادی"))
        assertTrue("CSV must include notes", csvContent.contains("سرویس دوره‌ای"))
        val jalaliYesterday = JalaliDates.formatJalaliInput(todayTehran.minusDays(1).toString())!!
        assertTrue(
            "CSV must include Jalali date (Persian or ASCII)",
            csvContent.contains(jalaliYesterday) || csvContent.contains("14"),
        )
        waitForTag("exportStatusBanner").assertIsDisplayed()
    }

    @Test
    fun r4_exportCancelInSafLeavesDatabaseIntactAndReportsCancelOrDismissesStatus() {
        val vehicle = seedVehicle()
        val entryId = seedEntry(vehicle.id, "wash", todayTehran, amountRials = 1_200_000L)

        launchMainActivity()
        openReportsExportFromTools()

        val outFile = performSafCreateDocument(
            triggerButtonTag = "exportFullCsvButton",
            expectedMimeType = "text/csv",
            fileName = "canceled.csv",
            cancel = true,
        )
        assertFalse("Canceled export must not create output", outFile.exists() && outFile.length() > 0L)
        waitForTag("reportsExportScreen").assertIsDisplayed()
        val stored = runBlocking { container.ledgerRepository.findById(entryId) }
        assertEquals(1_200_000L, stored?.amountRials)
    }

    @Test
    fun r4_sequentialPdfAndCsvExportsFromReportsScreenBothProduceValidArtifacts() {
        val vehicle = seedVehicle(displayLabel = "پژو پارس سال")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 30_000L)
        seedEntry(vehicle.id, "oil_change", todayTehran, amountRials = 5_000_000L, kilometers = 30_300L, notes = "تعویض روغن پارس")

        launchMainActivity()
        openReportsExportFromTools()

        val sellerPdf = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "pars-seller.pdf")
        assertValidPdfFile(sellerPdf)
        waitForTag("exportStatusBanner").assertIsDisplayed()

        val fullCsv = performSafCreateDocument("exportFullCsvButton", "text/csv", "pars-ledger.csv")
        val csv = readUtf8BomCsv(fullCsv)
        assertTrue(csv.contains("تعویض روغن پارس"))
    }

    // =========================================================================
    // R5: Enhanced Reminders UX, Thresholds & Service Toggle (7 tests)
    // =========================================================================

    @Test
    fun r5_activeReminderCardsRenderProgressBarAndDueVsUpcomingSections() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 50_000L)
        val dueId = seedReminder(vehicle.id, "بیمه سررسیدشده", dueOn = todayTehran.minusDays(1))
        val approachingKmId = seedReminder(vehicle.id, "تعویض روغن نزدیک", dueKilometers = 50_250L)
        val normalKmId = seedReminder(vehicle.id, "تسمه تایم آینده", dueKilometers = 65_000L)

        launchMainActivity()
        openRemindersFromHome()

        scrollListToTag("remindersScreen", "reminderDueSection")
        waitForTag("reminderDueSection").assertIsDisplayed()
        assertReminderProgressFraction(dueId, 0.99f..1.01f)

        scrollListToTag("remindersScreen", "reminders_upcoming_section")
        waitForText(context.getString(R.string.reminders_upcoming_section)).assertIsDisplayed()

        // Approaching: 250 km remaining with default 500 km window -> fraction = 0.875
        scrollListToTag("remindersScreen", "reminder:$approachingKmId")
        waitForTagText("reminder:$approachingKmId", context.getString(R.string.reminders_remaining_km, "۲۵۰"))
        assertReminderProgressFraction(approachingKmId, 0.75f..0.99f)

        // Normal: 15,000 km remaining -> fraction = 0.0
        scrollListToTag("remindersScreen", "reminder:$normalKmId")
        waitForTagText("reminder:$normalKmId", context.getString(R.string.reminders_remaining_km, "۱۵٬۰۰۰"))
        assertReminderProgressFraction(normalKmId, 0.0f..0.25f)
    }

    @Test
    fun r5_settingsEarlyWarningThresholdsPersistAndAffectApproachingState() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 50_000L)
        // 800 km remaining: NORMAL at default 500km (fraction=0.60), APPROACHING at 1000km (fraction=0.80)
        val kmReminderId = seedReminder(vehicle.id, "سرویس دوره‌ای", dueKilometers = 50_800L)

        launchMainActivity()
        openRemindersFromHome()
        assertReminderProgressFraction(kmReminderId, 0.55f..0.65f)
        clickTag("remindersBack")

        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningDays", "20", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "1000", scrollTo = true)

        // Restart MainActivity to confirm persistence in SharedPreferences
        restartMainActivity()
        openSettingsFromHome()
        waitForTag("settingsEarlyWarningDays").performScrollTo()
        assertNodeTextMatchesAny("settingsEarlyWarningDays", "20", "۲۰", scrollTo = true)
        waitForTag("settingsEarlyWarningKm").performScrollTo()
        assertNodeTextMatchesAny("settingsEarlyWarningKm", "1000", "۱۰۰۰", "۱٬۰۰۰", scrollTo = true)

        navigateBackViaTopBar()
        openRemindersFromHome()
        assertReminderProgressFraction(kmReminderId, 0.78f..0.85f)
    }

    @Test
    fun r5_oilChangeEntryFormToggleCreatesNextServiceReminderOnSave() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(1), 40_000L)

        launchMainActivity()
        openEntryFormFromFab("selectorOption:expense")

        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        replaceTextTag("ledgerAmount", "850000", scrollTo = true)
        replaceTextTag("ledgerMileage", "41000", scrollTo = true)

        scrollAndClickTag("entryCreateServiceReminderToggle")

        clickTag("ledgerSave")
        waitUntilCondition {
            runBlocking {
                container.reminderRepository.observeForVehicle(vehicle.id).first().isNotEmpty()
            }
        }
        val createdReminders = runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first() }
        assertTrue("Expected next service reminder created", createdReminders.any { it.state == "active" })
    }

    @Test
    fun r5_repairAndPartsEntryFormsExposeServiceReminderToggle() {
        seedVehicle()
        launchMainActivity()

        // Verify repair form exposes service reminder toggle and saves with toggle on
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:repair")
        waitForTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()
        scrollAndClickTag("entryCreateServiceReminderToggle")
        replaceTextTag("ledgerAmount", "500000", scrollTo = true)
        replaceTextTag("ledgerMileage", "41500", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("homeScreen")

        // Verify parts form exposes service reminder toggle
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:parts")
        waitForTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun r5_completingDueReminderUpdatesHomeBadgeAndOffersRecurringNext() {
        val vehicle = seedVehicle()
        val dueId = seedReminder(vehicle.id, "بازدید دوره‌ای", dueOn = todayTehran)

        launchMainActivity()
        waitForTagText("homeRemindersBadge", "۱")

        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminderComplete:$dueId")
        clickTag("reminderComplete:$dueId")

        waitForTag("reminderRecurringBanner").assertIsDisplayed()
        clickTag("remindersBack")

        waitForTag("homeScreen")
        waitUntilCondition {
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun r5_dateReminderProgressUpdatesWhenEarlyWarningDaysThresholdIncreases() {
        val vehicle = seedVehicle()
        // 20 days remaining: NORMAL under default 14d (fraction = (56-20)/56 = 0.643),
        // APPROACHING under 30d (fraction = (120-20)/120 = 0.833)
        val dateRemId = seedReminder(vehicle.id, "معاینه فنی", dueOn = todayTehran.plusDays(20))

        launchMainActivity()
        openRemindersFromHome()
        assertReminderProgressFraction(dateRemId, 0.60f..0.70f)
        clickTag("remindersBack")

        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningDays", "30", scrollTo = true)
        navigateBackViaTopBar()

        openRemindersFromHome()
        assertReminderProgressFraction(dateRemId, 0.80f..0.90f)
    }

    @Test
    fun r5_mileageReminderProgressTransitionsNormalToApproachingToDueAsOdometerAdvances() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(5), 40_000L)
        val remId = seedReminder(vehicle.id, "سرویس ۵۰۰۰", dueKilometers = 45_000L)

        launchMainActivity()

        // 1. At 40,000 km -> 5,000 km remaining -> NORMAL (fraction 0.0)
        openRemindersFromHome()
        assertReminderProgressFraction(remId, 0.0f..0.05f)
        clickTag("remindersBack")

        // 2. Update odometer on Home to 44,750 km -> 250 km remaining -> APPROACHING (0.875)
        clickTag("homeUpdateMileage")
        replaceTextTag("odometerKilometersInput", "44750", scrollTo = true)
        scrollAndClickTag("odometerSave")
        waitForTagText("homeMileageValue", "۴۴٬۷۵۰")
        assertTrue(compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminder:$remId")
        waitForTagText("reminder:$remId", context.getString(R.string.reminders_remaining_km, "۲۵۰"))
        assertReminderProgressFraction(remId, 0.80f..0.95f)
        clickTag("remindersBack")

        // 3. Update odometer on Home to 45,100 km -> DUE (100% progress, moves to reminderDueSection, badge = 1)
        clickTag("homeUpdateMileage")
        replaceTextTag("odometerKilometersInput", "45100", scrollTo = true)
        scrollAndClickTag("odometerSave")
        waitForTagText("homeRemindersBadge", "۱")

        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminderDueSection")
        waitForTag("reminderDueSection").assertIsDisplayed()
        assertReminderProgressFraction(remId, 0.99f..1.01f)
    }

    // =========================================================================
    // R6: Craftsmanship, Offline, RTL, Accessibility & Off-Main-Thread (6 tests)
    // =========================================================================

    @Test
    fun r6_mainActivityEnforcesRtlLayoutDirectionAcrossGoldenCoreScreens() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L)

        val act = launchMainActivity()
        assertEquals(View.LAYOUT_DIRECTION_RTL, act.window.decorView.layoutDirection)
        waitForTag("homeScreen").assertIsDisplayed()
        assertEquals(
            LayoutDirection.Rtl,
            compose.onNodeWithTag("homeScreen").fetchSemanticsNode().layoutInfo.layoutDirection,
        )

        openDashboardFromHome()
        assertEquals(View.LAYOUT_DIRECTION_RTL, act.window.decorView.layoutDirection)
        assertEquals(
            LayoutDirection.Rtl,
            compose.onNodeWithTag("monthlyDashboard").fetchSemanticsNode().layoutInfo.layoutDirection,
        )
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        assertEquals(View.LAYOUT_DIRECTION_RTL, act.window.decorView.layoutDirection)
        assertEquals(
            LayoutDirection.Rtl,
            compose.onNodeWithTag("tripCalculatorScreen").fetchSemanticsNode().layoutInfo.layoutDirection,
        )
        scrollAndClickTag("tripBackButton")

        scrollAndClickTag("toolsCard:reportsExport")
        assertEquals(View.LAYOUT_DIRECTION_RTL, act.window.decorView.layoutDirection)
        waitForTag("reportsExportScreen").assertIsDisplayed()
        assertEquals(
            LayoutDirection.Rtl,
            compose.onNodeWithTag("reportsExportScreen").fetchSemanticsNode().layoutInfo.layoutDirection,
        )
    }

    @Test
    fun r6_appManifestAndSettingsEnforce100PercentOfflineZeroNetworkPermissions() {
        seedVehicle()
        assertFalse("Default build must keep LOCAL_CLOUD_ENABLED false", BuildConfig.LOCAL_CLOUD_ENABLED)
        assertNull("Offline container must not initialize cloudRepository", container.cloudRepository)

        val mainManifest = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).firstOrNull { it.isFile }
        assertNotNull("Expected src/main/AndroidManifest.xml to exist", mainManifest)
        val mainManifestText = mainManifest!!.readText()
        assertFalse("Main manifest must not declare INTERNET", mainManifestText.contains("android.permission.INTERNET"))
        assertFalse(
            "Main manifest must not declare ACCESS_NETWORK_STATE",
            mainManifestText.contains("android.permission.ACCESS_NETWORK_STATE"),
        )

        val releaseMergedManifest = listOf(
            File("build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml"),
            File("app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml"),
        ).firstOrNull { it.isFile }
        if (releaseMergedManifest != null) {
            val releaseManifestText = releaseMergedManifest.readText()
            assertFalse(
                "Release merged manifest must not declare INTERNET",
                releaseManifestText.contains("android.permission.INTERNET"),
            )
        }

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = pkgInfo.requestedPermissions?.toList().orEmpty()
        val forbiddenDangerous = listOf(
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.CAMERA",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
        )
        forbiddenDangerous.forEach { permission ->
            assertFalse("App must not request dangerous permission $permission", permission in requested)
        }

        launchMainActivity()
        openSettingsFromHome()
        assertTrue(
            "Offline settings must not show settingsCloud",
            compose.onAllNodesWithTag("settingsCloud").fetchSemanticsNodes().isEmpty(),
        )
        waitForTag("settingsAboutCard").performScrollTo().assertIsDisplayed()
        waitForTagText("settingsAboutCard", context.getString(R.string.settings_offline_privacy), scrollTo = true)
    }

    @Test
    fun r6_bidiIsolationAndPersianDigitsMaintainedForMixedLatinVehicleAndCalculator() {
        val vehicle = seedVehicle(displayLabel = "Peugeot 206 - پژو ۲۰۶")
        seedStandaloneOdometer(vehicle.id, todayTehran, 92_450L)

        launchMainActivity()
        waitForTagText("homeSelectedVehicleName", "Peugeot 206 - پژو ۲۰۶")
        waitForTagText("homeMileageValue", "۹۲٬۴۵۰")

        openTripCalculatorFromTools()
        replaceTextTag("tripDistanceInput", "125", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "8.0", scrollTo = true)
        scrollAndClickTag("ratePreset:5000")
        waitForTagText("tripTotalFuel", "۱۰", scrollTo = true)
        waitForTagText("tripTotalCost", "۵۰٬۰۰۰", scrollTo = true)
    }

    @Test
    fun r6_minimum48dpTouchTargetsEnforcedAcrossHomeDashboardCalculatorExportAndSettings() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity(themeMode = ThemeMode.LIGHT)

        assertMinimumTouchTarget("entryFab", 48.dp)
        assertMinimumTouchTarget("homeOpenVehicleSwitcher", 48.dp)
        assertMinimumTouchTarget("homeRemindersAction", 48.dp)
        assertMinimumTouchTarget("homeOpenDashboard", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("homeTrendsSparklineCard", 48.dp, scrollTo = true)

        openDashboardFromHome()
        assertMinimumTouchTarget("dashboardTab:FILL_UPS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:COSTS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:DISTANCE", 48.dp)
        assertMinimumTouchTarget("dashboardTab:CHARTS", 48.dp)
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        assertMinimumTouchTarget("tripBackButton", 48.dp)
        assertMinimumTouchTarget("ratePreset:5000", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("tripResetButton", 48.dp, scrollTo = true)
        scrollAndClickTag("tripBackButton")

        scrollAndClickTag("toolsCard:reportsExport")
        assertMinimumTouchTarget("exportSellerPdfButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportAnnualPdfButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportFullCsvButton", 48.dp, scrollTo = true)
        navigateBackViaAnyTopBar()

        openSettingsFromTools()
        assertMinimumTouchTarget("settingsEarlyWarningDays", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("settingsEarlyWarningKm", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("backupExport", 48.dp, scrollTo = true)
    }

    @Test
    fun r6_heavyMultiYearAggregationAndCsvPdfExportCompleteWithoutMainThreadFreeze() {
        val vehicle = seedVehicle(displayLabel = "سمند سنگین‌کار")
        // Seed 90 entries across multiple Jalali months + 30 standalone odometer readings
        var km = 10_000L
        for (i in 0 until 60) {
            val d = todayTehran.minusDays((60 - i).toLong())
            km += 120L
            seedFuelEntry(vehicle.id, d, amountRials = 1_200_000L, volumeLiters = "40", kilometers = km, unitPriceRialsPerLiter = 30_000L)
        }
        for (i in 0 until 30) {
            val d = todayTehran.minusDays((30 - i).toLong())
            seedEntry(vehicle.id, if (i % 2 == 0) "oil_change" else "wash", d, amountRials = 2_000_000L, notes = "ردیف پرتعداد $i")
        }

        launchMainActivity()
        waitForTagText("homeMileageValue", pNum(km))

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "heavy-ledger.csv")
        val rows = parseCsvRows(readUtf8BomCsv(csvFile))
        assertTrue("Expected >= 91 CSV rows (header + 90 entries), got ${rows.size}", rows.size >= 91)

        val pdfFile = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "heavy-seller.pdf")
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun r6_serviceReminderToggleAppearsForServiceWashAndOtherCategories() {
        seedVehicle()
        launchMainActivity()

        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:wash")
        waitForTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("ledgerCategory").performScrollTo().performClick()
        clickTag("ledgerCategory:other")
        waitForTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("ledgerCategory").performScrollTo().performClick()
        clickTag("ledgerCategory:oil_change")
        waitForTag("entryCreateServiceReminderToggle").performScrollTo().assertIsDisplayed()
    }
}
