package org.unishiasy.vehiclelog.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
 * Tier 4: End-to-End Real-World Iranian Driver Application Scenarios (16 tests).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier4RealWorldScenariosE2eTest : E2eTestHarness() {

    @Test
    fun t4_rideHailingDriverMultiMonthWorkflow_fuelUpsCostsPerKmAndAnnualSummaryPdf() {
        val vehicle = seedVehicle(displayLabel = "پژو ۴۰۵ اس‌ال‌ایکس")
        val m2 = monthsAgoDate(2)
        val m1 = previousMonthDate(day = 10)
        val m0 = currentMonthStart()

        // High-mileage ride-hailing ledger across 3 Jalali months (220L total, 2,250 km)
        seedFuelEntry(vehicle.id, m2, amountRials = 900_000L, volumeLiters = "60", kilometers = 100_000L, unitPriceRialsPerLiter = 15_000L, stationName = "پمپ بنزین تهرانپارس")
        seedFuelEntry(vehicle.id, m2.plusDays(7), amountRials = 900_000L, volumeLiters = "60", kilometers = 100_750L, unitPriceRialsPerLiter = 15_000L)
        seedEntry(vehicle.id, "oil_change", m1, amountRials = 5_500_000L, kilometers = 101_000L, notes = "تعویض روغن اسنپ")
        seedFuelEntry(vehicle.id, m1.plusDays(4), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 101_500L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "wash", m0, amountRials = 1_200_000L, notes = "روشویی و صفرشویی")
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_500_000L, volumeLiters = "50", kilometers = 102_250L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()

        // 1. Home insights show odometer, fuel metrics, comparative costs, and 5 recent entries
        waitForTagText("homeMileageValue", "۱۰۲٬۲۵۰")
        assertParentContainsText("homeFuelLatestPrice", "۳٬۰۰۰")
        waitForTag("homeCostComparisonCard").performScrollTo().assertIsDisplayed()
        waitForTag("homeTrendsSparklineCard").performScrollTo().assertIsDisplayed()

        // 2. Dashboard Fill-ups, Costs (Toman/km), Distance, and Charts
        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        assertLazyListContainsAnyText("monthlyDashboard", "۲۲۰") // 60+60+50+50 = 220 L

        clickTag("dashboardTab:COSTS")
        scrollListToTag("monthlyDashboard", "dashboardCostPerKm")
        waitForTagText("dashboardCostPerKm", "تومان")

        clickTag("dashboardTab:DISTANCE")
        assertLazyListContainsAnyText("monthlyDashboard", "۲٬۲۵۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۰۲٬۲۵۰")

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
        waitForTag("dashboardSpendingChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        // 3. Export Annual Jalali Summary PDF
        openReportsExportFromTools()
        val annualPdf = performSafCreateDocument("exportAnnualPdfButton", "application/pdf", "ridehailing-annual.pdf")
        assertValidPdfFile(annualPdf)
        waitForTag("exportStatusBanner").assertIsDisplayed()
    }

    @Test
    fun t4_carSalePreparationWorkflow_maintenanceHistorySellerPdfAndFullCsv() {
        val vehicle = seedVehicle(displayLabel = "سمند سورن پلاس", productionYear = "1401")
        seedFuelEntry(vehicle.id, monthsAgoDate(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 45_000L, unitPriceRialsPerLiter = 30_000L)
        seedEntry(vehicle.id, "oil_change", monthsAgoDate(1), amountRials = 7_500_000L, kilometers = 46_000L, notes = "تعویض روغن و فیلتر کابین")
        seedEntry(vehicle.id, "parts", todayTehran.minusDays(5), amountRials = 18_000_000L, kilometers = 47_200L, notes = "تعویض دیسک و صفحه")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 47_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()

        // Log final sale-day odometer reading
        clickTag("homeUpdateMileage")
        replaceTextTag("odometerKilometersInput", "47800", scrollTo = true)
        scrollAndClickTag("odometerSave")
        waitForTagText("homeMileageValue", "۴۷٬۸۰۰")

        // Export Seller's & Maintenance History PDF + Full CSV
        openReportsExportFromTools()
        val sellerPdf = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "soren-seller.pdf")
        assertValidPdfFile(sellerPdf)

        val fullCsv = performSafCreateDocument("exportFullCsvButton", "text/csv", "soren-ledger.csv")
        val csv = readUtf8BomCsv(fullCsv)
        assertTrue(csv.contains("تعویض دیسک و صفحه"))
        assertTrue(csv.contains("تعویض روغن و فیلتر کابین"))
    }

    @Test
    fun t4_multiVehicleFleetDriverWorkflow_switchVehicleAndPlanIntercityTrip() {
        val peugeot = seedVehicle(displayLabel = "پژو ۲۰۶")
        seedFuelEntry(peugeot.id, todayTehran.minusDays(4), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 80_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(peugeot.id, todayTehran.minusDays(1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 80_500L, unitPriceRialsPerLiter = 30_000L) // 8.0 L/100km

        val pride = seedVehicle(displayLabel = "پراید ۱۱۱")
        seedFuelEntry(pride.id, todayTehran.minusDays(4), amountRials = 1_050_000L, volumeLiters = "35", kilometers = 120_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(pride.id, todayTehran.minusDays(1), amountRials = 1_050_000L, volumeLiters = "35", kilometers = 120_500L, unitPriceRialsPerLiter = 30_000L) // 7.0 L/100km

        launchMainActivity(selectedVehicleId = peugeot.id)

        // Switch from Peugeot 206 to Pride 111
        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${pride.id}")
        waitForTagText("homeSelectedVehicleName", "پراید ۱۱۱")

        // Plan Tehran -> Mashhad 900 km trip using Pride's pre-filled 7.0 L/100km & 3,000 Toman/L
        openTripCalculatorFromTools()
        replaceTextTag("tripDistanceInput", "900", scrollTo = true)
        // 900 * 7 / 100 = 63 L; 63 * 3000 = 189,000 Toman
        waitForTagText("tripTotalFuel", "۶۳", scrollTo = true)
        waitForTagText("tripTotalCost", "۱۸۹٬۰۰۰", scrollTo = true)

        // Switch to Reachable Distance with 300,000 Toman budget at 3,000 Toman/L -> 100 L -> ~1,428.6 km
        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "300000", scrollTo = true)
        waitForTagText("tripReachableDistance", "۱٬۴۲۸", scrollTo = true)
    }

    @Test
    fun t4_preventiveMaintenanceLifecycle_thresholdsServiceToggleAndRecurringCompletion() {
        val vehicle = seedVehicle(displayLabel = "کوییک R")
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(15), 25_000L)

        launchMainActivity()

        // 1. Configure 10-day / 400-km early-warning thresholds
        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningDays", "10", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "400", scrollTo = true)
        navigateBackViaTopBar()

        // 2. Log oil change at 25,200 km with next-service reminder toggle ON
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        replaceTextTag("ledgerAmount", "700000", scrollTo = true)
        replaceTextTag("ledgerMileage", "25200", scrollTo = true)
        scrollAndClickTag("entryCreateServiceReminderToggle")
        clickTag("ledgerSave")
        waitForTag("homeScreen")

        // 3. Verify active reminder & progress bar in Reminders screen and complete + schedule next cycle
        val created = runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first().single() }
        assertEquals("active", created.state)

        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminderProgressBar:${created.id}")
        waitForTag("reminderProgressBar:${created.id}").assertIsDisplayed()

        scrollListToTag("remindersScreen", "reminderComplete:${created.id}")
        clickTag("reminderComplete:${created.id}")
        waitForTag("reminderRecurringBanner").assertIsDisplayed()
        clickTag("reminderRecurringNext")
        scrollListToTag("remindersScreen", "reminderSave")
        clickTag("reminderSave")

        waitUntilCondition {
            runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first().count { it.state == "active" } == 1 }
        }
    }

    @Test
    fun t4_offlineColdRestartPersistenceWorkflow_allGoldenCoreFeaturesSurviveProcessRestart() {
        val vehicle = seedVehicle(displayLabel = "شاهین G")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 30_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 30_625L, unitPriceRialsPerLiter = 30_000L) // 8.0 L/100km
        seedReminder(vehicle.id, "فیلتر روغن", dueOn = todayTehran)

        launchMainActivity()
        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningDays", "21", scrollTo = true)
        replaceTextTag("settingsEarlyWarningKm", "750", scrollTo = true)

        // Cold restart of MainActivity offline
        restartMainActivity()

        waitForTagText("homeSelectedVehicleName", "شاهین G")
        waitForTagText("homeRemindersBadge", "۱")
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openSettingsFromTools()
        assertNodeTextMatchesAny("settingsEarlyWarningDays", "21", "۲۱", scrollTo = true)
        assertNodeTextMatchesAny("settingsEarlyWarningKm", "750", "۷۵۰", scrollTo = true)
    }

    @Test
    fun t4_mixedPricedAndUnpricedWorkshopLedgerWithInsuranceAndFuelWorkflow() {
        val vehicle = seedVehicle(displayLabel = "L90 تندر")
        val cur = currentMonthStart()

        // Full-tank baseline + partial fill + full-tank close -> 30 + 20 = 50L over 625 km = 8.0 L/100km
        seedFuelEntry(vehicle.id, cur, amountRials = 900_000L, volumeLiters = "30", kilometers = 70_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 480)
        seedFuelEntry(vehicle.id, cur, amountRials = 900_000L, volumeLiters = "30", kilometers = 70_300L, isFullTank = false, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 600)
        seedFuelEntry(vehicle.id, cur, amountRials = 600_000L, volumeLiters = "20", kilometers = 70_625L, isFullTank = true, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 720)

        // Unpriced warranty repair + priced parts + third-party insurance
        seedEntry(vehicle.id, "repair", cur, amountRials = null, notes = "تعمیر گارانتی رایگان")
        seedEntry(vehicle.id, "parts", cur, amountRials = 4_000_000L, notes = "شمع و وایر")
        seedEntry(vehicle.id, "insurance", cur, amountRials = 16_000_000L, policyType = "third_party", policyInsurer = "بیمه ایران")

        launchMainActivity()

        // Total priced spending: 90,000 + 90,000 + 60,000 + 400,000 + 1,600,000 = 2,240,000 Toman
        waitForTagText("homeMonthTotal", "۲٬۲۴۰٬۰۰۰ تومان")
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")

        openDashboardFromHome()
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۲٬۲۴۰٬۰۰۰ تومان")
        waitForTagText("dashboardUnpricedCount", "۱")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "l90-mixed.csv")
        val csv = readUtf8BomCsv(csvFile)
        assertTrue(csv.contains("تعمیر گارانتی رایگان"))
        assertTrue(csv.contains("شمع و وایر"))
    }

    @Test
    fun t4_newDriverFirstDayOnboarding_createVehicleLogFirstFuelAndPlanFirstTrip() {
        launchMainActivity()

        // First-run onboarding from zero vehicles
        scrollAndClickTag("vehicleAddButton")
        replaceTextTag("vehicleName", "پژو ۲۰۷ پانوراما", scrollTo = true)
        replaceTextTag("vehicleYear", "1403", scrollTo = true)
        waitForText(context.getString(R.string.vehicle_solar_hijri)).performScrollTo().performClick()
        compose.waitForIdle()
        clickTag("vehicleSave")

        waitForTagText("homeSelectedVehicleName", "پژو ۲۰۷ پانوراما")

        // Log first fuel entry
        openEntryFormFromFab("selectorOption:fuel")
        replaceTextTag("ledgerVolume", "40", scrollTo = true)
        scrollAndClickTag("fuelPrice:1500")
        scrollAndClickTag("ledgerFullTankSwitch")
        replaceTextTag("ledgerMileage", "1200", scrollTo = true)
        clickTag("ledgerSave")

        waitForTagText("homeMileageValue", "۱٬۲۰۰")
        assertParentContainsText("homeFuelLatestPrice", "۱٬۵۰۰")

        // Plan a trip with pre-filled 1,500 Toman/L fuel rate
        openTripCalculatorFromTools()
        assertNodeTextMatchesAny("tripRateInput", "1500", "۱۵۰۰", "۱٬۵۰۰", scrollTo = true)
        replaceTextTag("tripDistanceInput", "300", scrollTo = true)
        replaceTextTag("tripConsumptionInput", "7", scrollTo = true)
        waitForTagText("tripTotalFuel", "۲۱", scrollTo = true)
        waitForTagText("tripTotalCost", "۳۱٬۵۰۰", scrollTo = true)
    }

    @Test
    fun t4_annualCostAudit_multiYearJalaliComparisonAndBothYearAnnualPdfs() {
        val vehicle = seedVehicle(displayLabel = "دنا پلاس دنده‌ای")
        val prevYear = currentJalaliYear() - 1
        seedFuelEntry(vehicle.id, previousYearDate(month = 4, day = 5), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 30_000L)
        seedEntry(vehicle.id, "insurance", previousYearDate(month = 9, day = 12), amountRials = 11_000_000L, policyType = "third_party")
        seedFuelEntry(vehicle.id, currentMonthStart(), amountRials = 2_000_000L, volumeLiters = "40", kilometers = 31_000L)
        seedEntry(vehicle.id, "oil_change", currentMonthStart(), amountRials = 6_000_000L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۲۲۰٬۰۰۰") // prev year: 120k + 1,100k
        assertLazyListContainsAnyText("monthlyDashboard", "۸۰۰٬۰۰۰") // current year: 200k + 600k
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val curPdf = performSafCreateDocument("exportAnnualPdfButton", "application/pdf", "audit-cur.pdf")
        assertValidPdfFile(curPdf)

        scrollAndClickTag("exportAnnualYearSelector")
        waitForText(pNum(prevYear), substring = true).performClick()
        compose.waitForIdle()
        val prevPdf = performSafCreateDocument("exportAnnualPdfButton", "application/pdf", "audit-prev.pdf")
        assertValidPdfFile(prevPdf)
    }

    @Test
    fun t4_commercialPickupHeavyMileageAndLargeRepairsUseBigIntegerCostPerKm() {
        val pickup = seedVehicle(displayLabel = "نیسان زامیاد")
        val prev = previousMonthDate(day = 5)
        val cur = currentMonthStart()

        seedStandaloneOdometer(pickup.id, prev, 350_000L)
        seedEntry(pickup.id, "repair", prev, amountRials = 450_000_000L, kilometers = 352_000L, notes = "تعمیر موتور کامل")
        seedEntry(pickup.id, "parts", cur, amountRials = 150_000_000L, kilometers = 355_000L, notes = "لاستیک عقب")

        launchMainActivity()
        waitForTagText("homeMileageValue", "۳۵۵٬۰۰۰")

        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        // Total = 60,000,000 Toman, tracked distance = 5,000 km -> 12,000 Toman/km
        assertLazyListContainsAnyText("monthlyDashboard", "۶۰٬۰۰۰٬۰۰۰")
        scrollListToTag("monthlyDashboard", "dashboardCostPerKm")
        waitForTagText("dashboardCostPerKm", "۱۲٬۰۰۰")

        clickTag("dashboardTab:DISTANCE")
        assertLazyListContainsAnyText("monthlyDashboard", "۵٬۰۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۳۵۵٬۰۰۰")
    }

    @Test
    fun t4_fuelPriceShockScenario_quotaAndFreeMarketPriceTrackingAndBudgetTrip() {
        val vehicle = seedVehicle(displayLabel = "پژو پارس TU5")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(8), amountRials = 900_000L, volumeLiters = "60", kilometers = 60_000L, unitPriceRialsPerLiter = 15_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 60_600L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 4_000_000L, volumeLiters = "40", kilometers = 61_100L, unitPriceRialsPerLiter = 100_000L)

        launchMainActivity()
        assertParentContainsText("homeFuelLatestPrice", "۱۰٬۰۰۰")
        assertParentContainsText("homeFuelLatestPrice", "دیروز")

        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۵۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۱۰٬۰۰۰")

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardPriceChart")
        waitForTag("dashboardPriceChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        // Auto-fills latest 10,000 Toman/L into Reachable Distance budget mode
        openTripCalculatorFromTools()
        scrollAndClickTag("tripMode:REACHABLE_DISTANCE")
        scrollAndClickTag("tripDistanceSource:BUDGET")
        replaceTextTag("tripBudgetInput", "500000", scrollTo = true)
        // 500,000 / 10,000 = 50 L; at auto-filled ~8.2 L/100km -> ~611 km
        waitForTag("tripReachableDistance").performScrollTo().assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun t4_periodicOilAndBrakeServiceCycle_createToggleAdvanceMileageAndExportSellerPdf() {
        val vehicle = seedVehicle(displayLabel = "ال۹۰ E2")
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(10), 90_000L)

        launchMainActivity()

        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        replaceTextTag("ledgerAmount", "850000", scrollTo = true)
        replaceTextTag("ledgerMileage", "91000", scrollTo = true)
        scrollAndClickTag("ledgerDetailsToggle")
        replaceTextTag("ledgerNotes", "روغن ۱۰W۴۰ بهران", scrollTo = true)
        scrollAndClickTag("entryCreateServiceReminderToggle")
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:parts")
        replaceTextTag("ledgerAmount", "1200000", scrollTo = true)
        replaceTextTag("ledgerMileage", "91200", scrollTo = true)
        scrollAndClickTag("ledgerDetailsToggle")
        replaceTextTag("ledgerNotes", "لنت ترمز جلو", scrollTo = true)
        clickTag("ledgerSave")

        waitForTagText("homeMileageValue", "۹۱٬۲۰۰")
        openReportsExportFromTools()
        assertValidPdfFile(performSafCreateDocument("exportSellerPdfButton", "application/pdf", "l90-service.pdf"))
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "l90-service.csv"))
        assertTrue(csv.contains("روغن ۱۰W۴۰ بهران"))
        assertTrue(csv.contains("لنت ترمز جلو"))
    }

    @Test
    fun t4_emergencyRoadsideRepair_unpricedTowEditedWithInvoiceAndAuditedInCostsAndCsv() {
        val vehicle = seedVehicle(displayLabel = "تیبا صندوق‌دار")
        val cur = currentMonthStart()
        val towId = seedEntry(vehicle.id, "repair", cur, amountRials = null, kilometers = 75_000L, notes = "امداد خودرو جاده قم")

        launchMainActivity()
        waitForTagText("homeMonthTotal", "۰ تومان")

        openHistoryTab()
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$towId")
        clickTag("ledgerRecent:$towId")
        clickTag("entryDetailEdit")
        replaceTextTag("ledgerAmount", "1800000", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("ledgerHistoryList")

        openHomeTab()
        waitForTagText("homeMonthTotal", "۱٬۸۰۰٬۰۰۰ تومان")

        openReportsExportFromTools()
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "roadside.csv"))
        assertTrue(csv.contains("امداد خودرو جاده قم"))
    }

    @Test
    fun t4_seasonalLeapYearTransition_esfand30ToFarvardin1ChartsAndMonthSelector() {
        val vehicle = seedVehicle(displayLabel = "سمند EF7")
        val leapEnd = jalaliDate(1403, 12, 30)
        val newYearStart = jalaliDate(1404, 1, 1)

        seedFuelEntry(vehicle.id, leapEnd, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 40_000L)
        seedEntry(vehicle.id, "wash", newYearStart, amountRials = 2_500_000L, kilometers = 40_300L)

        launchMainActivity()
        openDashboardFromHome()

        scrollListToTag("monthlyDashboard", "dashboardMonth")
        clickTag("dashboardMonth")
        clickTag("dashboardMonth:1403-12")
        waitForTagText("dashboardTotal", "۱۲۰٬۰۰۰ تومان")

        clickTag("dashboardMonth")
        clickTag("dashboardMonth:1404-1")
        waitForTagText("dashboardTotal", "۲۵۰٬۰۰۰ تومان")

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardSpendingChart")
        waitForTag("dashboardSpendingChart").assertIsDisplayed()
    }

    @Test
    fun t4_familyTwoCarHousehold_isolatedBadgesDashboardsAndExports() {
        val carA = seedVehicle(displayLabel = "پژو ۲۰۶ خانواده")
        seedReminder(carA.id, "بیمه شخص ثالث ۲۰۶", dueOn = todayTehran)
        seedEntry(carA.id, "oil_change", todayTehran, amountRials = 7_000_000L, notes = "سرویس ۲۰۶")

        val carB = seedVehicle(displayLabel = "پراید کار")
        seedEntry(carB.id, "wash", todayTehran, amountRials = 1_000_000L, notes = "کارواش پراید")

        launchMainActivity(selectedVehicleId = carA.id)
        waitForTagText("homeRemindersBadge", "۱")
        waitForTagText("homeMonthTotal", "۷۰۰٬۰۰۰ تومان")

        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${carB.id}")
        waitForTagText("homeSelectedVehicleName", "پراید کار")
        waitForTagText("homeMonthTotal", "۱۰۰٬۰۰۰ تومان")
        assertTrue(compose.onAllNodesWithText("بیمه شخص ثالث ۲۰۶").fetchSemanticsNodes().isEmpty())

        openReportsExportFromTools()
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "family-carB.csv"))
        assertTrue(csv.contains("کارواش پراید"))
        assertFalse(csv.contains("سرویس ۲۰۶"))
    }

    @Test
    fun t4_safCancelRetryRecovery_preservesAllDriverDataAcrossCanceledExportsAndRestart() {
        val vehicle = seedVehicle(displayLabel = "تارا دستی")
        seedEntry(vehicle.id, "repair", todayTehran, amountRials = 9_500_000L, notes = "تعویض تسمه تایم")

        launchMainActivity()
        openReportsExportFromTools()

        // Cancel twice
        performSafCreateDocument("exportFullCsvButton", "text/csv", "cancel1.csv", cancel = true)
        performSafCreateDocument("exportSellerPdfButton", "application/pdf", "cancel2.pdf", cancel = true)

        // Retry both successfully
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "retry.csv"))
        assertTrue(csv.contains("تعویض تسمه تایم"))
        assertValidPdfFile(performSafCreateDocument("exportSellerPdfButton", "application/pdf", "retry.pdf"))

        restartMainActivity()
        waitForTagText("homeMonthTotal", "۹۵۰٬۰۰۰ تومان")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun t4_compactPhoneDriverAccessibility_darkModeLargeFontRtlFullJourney() {
        RuntimeEnvironment.setFontScale(1.5f)
        val vehicle = seedVehicle(displayLabel = "کوییک اتومات")
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 15_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 15_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity(themeMode = ThemeMode.DARK)
        assertMinimumTouchTarget("entryFab", 48.dp)
        assertMinimumTouchTarget("homeOpenDashboard", 48.dp, scrollTo = true)

        openDashboardFromHome()
        assertMinimumTouchTarget("dashboardTab:FILL_UPS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:COSTS", 48.dp)
        assertMinimumTouchTarget("dashboardTab:DISTANCE", 48.dp)
        assertMinimumTouchTarget("dashboardTab:CHARTS", 48.dp)
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        replaceTextTag("tripDistanceInput", "100", scrollTo = true)
        waitForTagText("tripTotalFuel", "۸", scrollTo = true)
        waitForTagText("tripTotalCost", "۲۴٬۰۰۰", scrollTo = true)
        clickTag("tripBackButton")

        scrollAndClickTag("toolsCard:reportsExport")
        assertMinimumTouchTarget("exportSellerPdfButton", 48.dp, scrollTo = true)
        assertMinimumTouchTarget("exportFullCsvButton", 48.dp, scrollTo = true)
    }
}
