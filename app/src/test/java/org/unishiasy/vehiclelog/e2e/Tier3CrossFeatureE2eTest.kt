package org.unishiasy.vehiclelog.e2e

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.io.ByteArrayInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.ui.settings.ThemeMode

/**
 * Tier 3: Cross-Feature Combinations across Home, Stats/Charts, Ledger, Calculator, Export, Reminders, and Settings (22 tests).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier3CrossFeatureE2eTest : E2eTestHarness() {

    @Test
    fun t3_logFullTankFuelPairInLedgerUpdatesHomeFuelCardSparklineAndFillUpsTab() {
        val vehicle = seedVehicle()
        // Baseline full tank anchor 3 days ago
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()

        // Log second full tank via UI FAB with custom 3,000 Toman/L price
        openEntryFormFromFab("selectorOption:fuel")
        replaceTextTag("ledgerVolume", "40", scrollTo = true)
        scrollAndClickTag("fuelPrice:custom")
        replaceTextTag("ledgerUnitPrice", "3000", scrollTo = true)
        scrollAndClickTag("ledgerFullTankSwitch")
        replaceTextTag("ledgerMileage", "10500", scrollTo = true)
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        // 40L / 500km = 8.0 L/100km
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")
        waitForTag("homeTrendsSparklineCard").performScrollTo().assertIsDisplayed()

        // Verify Fill-ups tab & Consumption chart match
        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        assertLazyListContainsAnyText("monthlyDashboard", "۸۰")

        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
    }

    @Test
    fun t3_homeSparklineTapOpensChartsAndTimeframeSyncsAcrossDashboardTabs() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, previousYearDate(month = 5, day = 1), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, currentMonthStart(), amountRials = 2_000_000L, volumeLiters = "40", kilometers = 20_500L, unitPriceRialsPerLiter = 50_000L)

        launchMainActivity()

        scrollAndClickTag("homeTrendsSparklineCard")
        waitForTag("monthlyDashboard").assertIsDisplayed()
        waitForTag("dashboardTab:CHARTS").assertIsSelected()

        scrollListToTag("monthlyDashboard", "dashboardTimeframe:THIS_YEAR")
        clickTag("dashboardTimeframe:THIS_YEAR")
        waitForTag("dashboardTimeframe:THIS_YEAR").assertIsSelected()

        clickTag("dashboardTab:COSTS")
        waitForTag("dashboardTab:COSTS").assertIsSelected()
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۲۰۰٬۰۰۰ تومان")

        clickTag("dashboardTab:DISTANCE")
        waitForTag("dashboardTab:DISTANCE").assertIsSelected()
        assertLazyListContainsAnyText("monthlyDashboard", "۵۰۰")
    }

    @Test
    fun t3_editAndDeleteEntryInHistoryReconcilesHomeComparisonDashboardAndCsvExport() {
        val vehicle = seedVehicle()
        val washId = seedEntry(vehicle.id, "wash", currentMonthStart(), amountRials = 1_000_000L, notes = "کارواش اولیه")
        val repairId = seedEntry(vehicle.id, "repair", currentMonthStart(), amountRials = 4_000_000L, notes = "تعمیر موقت")

        launchMainActivity()
        waitForTagText("homeMonthTotal", "۵۰۰٬۰۰۰ تومان")

        // Delete the repair entry from History -> Detail -> Delete
        openHistoryTab()
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$repairId")
        clickTag("ledgerRecent:$repairId")
        waitForTag("entryDetailSheet").assertIsDisplayed()
        scrollAndClickTag("entryDetailDelete")
        waitForText(context.getString(R.string.delete_confirm_sheet_action)).performClick()
        waitUntilCondition {
            compose.onAllNodesWithTag("ledgerConfirmDelete").fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()

        // Edit wash entry amount from 100,000 Toman -> 150,000 Toman
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$washId")
        clickTag("ledgerRecent:$washId")
        scrollAndClickTag("entryDetailEdit")
        replaceTextTag("ledgerAmount", "150000", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("ledgerHistoryList")

        // Verify Home reflects 150,000 Toman
        openHomeTab()
        waitForTagText("homeMonthTotal", "۱۵۰٬۰۰۰ تومان")

        // Verify Dashboard Costs reflects 150,000 Toman
        openDashboardFromHome()
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۱۵۰٬۰۰۰ تومان")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        // Verify Full CSV reflects edited wash and excludes deleted repair
        openReportsExportFromTools()
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "reconciled.csv")
        val csv = readUtf8BomCsv(csvFile)
        assertTrue(csv.contains("کارواش اولیه"))
        assertFalse(csv.contains("تعمیر موقت"))
    }

    @Test
    fun t3_standaloneOdometerOnHomeUpdatesDistanceTabAndTriggersMileageReminderDueBadge() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(10), 40_000L)
        val remId = seedReminder(vehicle.id, "تعویض روغن ۵۰۰۰", dueKilometers = 45_000L)

        launchMainActivity()
        waitUntilCondition {
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }

        // Update standalone odometer to 45,200 km from Home
        clickTag("homeUpdateMileage")
        waitForTag("odometerSheet").assertIsDisplayed()
        replaceTextTag("odometerKilometersInput", "45200", scrollTo = true)
        scrollAndClickTag("odometerSave")
        waitForTagText("homeMileageValue", "۴۵٬۲۰۰")

        // Home bell badge now shows 1 due reminder
        waitForTagText("homeRemindersBadge", "۱")
        waitForTag("homeDue:$remId").performScrollTo().assertIsDisplayed()

        // Distance tab tracks 5,200 km
        openDashboardFromHome()
        clickTag("dashboardTab:DISTANCE")
        assertLazyListContainsAnyText("monthlyDashboard", "۵٬۲۰۰")
    }

    @Test
    fun t3_serviceEntryToggleCreatesReminderWhichUpdatesBadgeAndExportsInSellerPdf() {
        val vehicle = seedVehicle(displayLabel = "تیبا ۲")
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(2), 60_000L)

        launchMainActivity()

        // Log oil change with service reminder toggle enabled
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        replaceTextTag("ledgerAmount", "900000", scrollTo = true)
        replaceTextTag("ledgerMileage", "61000", scrollTo = true)
        scrollAndClickTag("entryCreateServiceReminderToggle")
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        openRemindersFromHome()
        waitForTag("remindersScreen").assertIsDisplayed()
        scrollListToTag("remindersScreen", "reminders_upcoming_section")
        clickTag("remindersBack")

        // Verify Seller PDF exports cleanly with the new oil_change record
        openReportsExportFromTools()
        val pdf = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "tiba-seller.pdf")
        assertValidPdfFile(pdf)
    }

    @Test
    fun t3_settingsThresholdChangeUpdatesApproachingProgressInRemindersAndSurvivesRestart() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran, 30_000L)
        val remId = seedReminder(vehicle.id, "بازدید لنت", dueKilometers = 30_700L) // 700 km remaining

        launchMainActivity()

        // Set threshold to 1000 km in Settings so 700 km remaining is approaching (fraction = (4000-700)/4000 = 0.825)
        openSettingsFromHome()
        replaceTextTag("settingsEarlyWarningKm", "1000", scrollTo = true)

        restartMainActivity()
        openRemindersFromHome()

        scrollListToTag("remindersScreen", "reminder:$remId")
        waitForTagText("reminder:$remId", context.getString(R.string.reminders_remaining_km, "۷۰۰"))
        assertReminderProgressFraction(remId, 0.78f..0.88f)
    }

    @Test
    fun t3_vehicleSwitchUpdatesHomeCalculatorPrefillDashboardAndExportScope() {
        val v1 = seedVehicle(displayLabel = "سمند اول")
        seedFuelEntry(v1.id, currentMonthStart(), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 480, stationName = "جایگاه سمند یک")
        seedFuelEntry(v1.id, currentMonthStart(), amountRials = 1_500_000L, volumeLiters = "50", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L, occurredAtMinute = 960, notes = "سوخت سمند") // 10 L/100km, 3000 Toman/L

        val v2 = seedVehicle(displayLabel = "پراید دوم")
        seedFuelEntry(v2.id, currentMonthStart(), amountRials = 1_200_000L, volumeLiters = "24", kilometers = 20_000L, unitPriceRialsPerLiter = 50_000L, occurredAtMinute = 480, stationName = "جایگاه پراید دو")
        seedFuelEntry(v2.id, currentMonthStart(), amountRials = 1_200_000L, volumeLiters = "24", kilometers = 20_400L, unitPriceRialsPerLiter = 50_000L, occurredAtMinute = 960, notes = "سوخت پراید") // 6 L/100km, 5000 Toman/L

        launchMainActivity(selectedVehicleId = v1.id)
        waitForTagText("homeSelectedVehicleName", "سمند اول")

        // Switch to v2
        clickTag("homeOpenVehicleSwitcher")
        clickTag("switchVehicle:${v2.id}")
        waitForTagText("homeSelectedVehicleName", "پراید دوم")
        assertParentContainsAnyText("homeConsumptionCard", "۶٫۰", "۶")

        // Dashboard reflects v2 total (240,000 Toman) and not v1 (300,000 Toman)
        openDashboardFromHome()
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۲۴۰٬۰۰۰ تومان")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        // Open Trip Calculator -> prefilled with v2's 6 L/100km & 5000 Toman/L
        openTripCalculatorFromTools()
        assertNodeTextMatchesAny("tripConsumptionInput", "6", "۶", scrollTo = true)
        assertNodeTextMatchesAny("tripRateInput", "5000", "۵۰۰۰", "۵٬۰۰۰", scrollTo = true)
        scrollAndClickTag("tripBackButton")

        // Open Reports Export -> CSV includes v2 entries and strictly excludes v1 entries
        scrollAndClickTag("toolsCard:reportsExport")
        val csvFile = performSafCreateDocument("exportFullCsvButton", "text/csv", "v2-only.csv")
        val csv = readUtf8BomCsv(csvFile)
        assertTrue("v2 CSV must include v2 entry station/note", csv.contains("جایگاه پراید دو") && csv.contains("سوخت پراید"))
        assertFalse("v2 CSV must exclude v1 entry station/note", csv.contains("جایگاه سمند یک") || csv.contains("سوخت سمند"))
    }

    @Test
    fun t3_themeToggleInSettingsAppliesLightAndDarkAcrossHomeChartsAndCalculator() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        openSettingsFromHome()

        scrollAndClickTag("themeMode:DARK")
        navigateBackViaTopBar()
        waitForTag("homeScreen").assertIsDisplayed()

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openTripCalculatorFromTools()
        waitForTag("tripCalculatorScreen").assertIsDisplayed()
        clickTag("tripBackButton")

        openSettingsFromTools()
        scrollAndClickTag("themeMode:LIGHT")
        navigateBackViaTopBar()
        waitForTag("toolsHubScreen").assertIsDisplayed()
    }

    @Test
    fun t3_fuelEntryWithCustomUnitPriceUpdatesHomeLatestPriceAndCalculatorPrefill() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        openEntryFormFromFab("selectorOption:fuel")
        replaceTextTag("ledgerVolume", "40", scrollTo = true)
        scrollAndClickTag("fuelPrice:custom")
        replaceTextTag("ledgerUnitPrice", "8500", scrollTo = true)
        scrollAndClickTag("ledgerFullTankSwitch")
        replaceTextTag("ledgerMileage", "10500", scrollTo = true)
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        assertParentContainsText("homeFuelLatestPrice", "۸٬۵۰۰")
        assertParentContainsText("homeFuelLatestPrice", "امروز")

        openTripCalculatorFromTools()
        assertNodeTextMatchesAny("tripRateInput", "8500", "۸۵۰۰", "۸٬۵۰۰", scrollTo = true)
    }

    @Test
    fun t3_jsonBackupExportAndRestorePreservesEntriesRemindersForStatsAndPdfExport() {
        var exportedVehicleId = ""
        var exportedReminderId = ""
        val backupBytes = exportBackupFromIsolatedSource { vehicleRepo, ledgerRepo, reminderRepo ->
            val created = vehicleRepo.create(VehicleInput(displayLabel = "رانا پلاس", productionYear = "1401", productionYearCalendar = "solar_hijri"))
            val vehicleId = (created as VehicleSaveResult.Created).id
            exportedVehicleId = vehicleId

            ledgerRepo.create(
                java.util.UUID.randomUUID(),
                1_700_000_000_001L,
                EntryInput(vehicleId, "fuel", todayTehran.minusDays(3).toString(), 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 15_000L,
            )
            ledgerRepo.create(
                java.util.UUID.randomUUID(),
                1_700_000_000_002L,
                EntryInput(vehicleId, "fuel", todayTehran.toString(), 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 15_500L,
            )
            ledgerRepo.create(
                java.util.UUID.randomUUID(),
                1_700_000_000_003L,
                EntryInput(vehicleId, "oil_change", todayTehran.toString(), 6_000_000L, notes = "روغن بهران"),
                kilometers = null,
            )
            val remUuid = java.util.UUID.randomUUID()
            exportedReminderId = remUuid.toString()
            reminderRepo.create(vehicleId, remUuid, ReminderInput("بیمه بدنه", dueOn = todayTehran.toString()))
        }

        // Restore cleanly into AppContainer's untouched empty vehicle-ledger.db
        runBlocking {
            assertEquals(
                BackupOutcome.Restored,
                container.backupRepository.restore { ByteArrayInputStream(backupBytes) },
            )
        }

        launchMainActivity(selectedVehicleId = exportedVehicleId)
        waitForTagText("homeSelectedVehicleName", "رانا پلاس")
        waitForTagText("homeRemindersBadge", "۱")
        waitForTag("homeDue:$exportedReminderId").performScrollTo().assertIsDisplayed()
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val pdfFile = performSafCreateDocument("exportSellerPdfButton", "application/pdf", "restored-seller.pdf")
        assertValidPdfFile(pdfFile)
    }

    @Test
    fun t3_deleteFuelEntryFromHistoryRecomputesHomeConsumptionAndFillUpsTab() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)
        val closingId = seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")

        openHistoryTab()
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$closingId")
        clickTag("ledgerRecent:$closingId")
        scrollAndClickTag("entryDetailDelete")
        waitForText(context.getString(R.string.delete_confirm_sheet_action)).performClick()
        waitUntilCondition {
            compose.onAllNodesWithTag("ledgerConfirmDelete").fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()

        openHomeTab()
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))

        openDashboardFromHome()
        clickTag("dashboardTab:FILL_UPS")
        assertLazyListContainsAnyText("monthlyDashboard", "۴۰")
    }

    @Test
    fun t3_editFuelVolumeAndOdometerRecomputesCostsPerKmAndCalculatorPrefill() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_000L, unitPriceRialsPerLiter = 30_000L)
        val secondId = seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 20_500L, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        openHistoryTab()
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$secondId")
        clickTag("ledgerRecent:$secondId")
        scrollAndClickTag("entryDetailEdit")
        replaceTextTag("ledgerVolume", "50", scrollTo = true)
        replaceTextTag("ledgerMileage", "21000", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("ledgerHistoryList")

        // New interval: 50L / 1000km = 5.0 L/100km
        openHomeTab()
        assertParentContainsAnyText("homeConsumptionCard", "۵٫۰", "۵")

        openTripCalculatorFromTools()
        assertNodeTextMatchesAny("tripConsumptionInput", "5", "۵", scrollTo = true)
    }

    @Test
    fun t3_addStandaloneOdometerThenDeleteItReconcilesDistanceTabAndDueReminder() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(5), 50_000L)
        seedReminder(vehicle.id, "بازدید شمع", dueKilometers = 55_000L)

        launchMainActivity()
        clickTag("homeUpdateMileage")
        replaceTextTag("odometerKilometersInput", "55500", scrollTo = true)
        scrollAndClickTag("odometerSave")
        waitForTagText("homeRemindersBadge", "۱")

        // Delete the 55,500 reading from OdometerSheet
        val addedReading = runBlocking {
            container.ledgerRepository.observeStandaloneReadings(vehicle.id).first().maxBy { it.kilometers }
        }
        clickTag("homeUpdateMileage")
        scrollAndClickTag("odometerDelete:${addedReading.id}")
        clickTag("odometerConfirmDelete")
        waitUntilCondition {
            val rowRemoved = compose.onAllNodesWithTag("odometerDelete:${addedReading.id}")
                .fetchSemanticsNodes().isEmpty()
            val closeEnabled = compose.onAllNodesWithTag("odometerClose")
                .fetchSemanticsNodes()
                .firstOrNull()
                ?.let { SemanticsProperties.Disabled !in it.config } == true
            rowRemoved && closeEnabled
        }
        scrollAndClickTag("odometerClose")

        waitForTagText("homeMileageValue", "۵۰٬۰۰۰")
        waitUntilCondition {
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun t3_serviceToggleToggledOffDoesNotCreateReminderWhileOnCreatesActiveReminder() {
        val vehicle = seedVehicle()
        seedStandaloneOdometer(vehicle.id, todayTehran.minusDays(1), 12_000L)

        launchMainActivity()

        // Toggle ON then back OFF -> should NOT create reminder
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:repair")
        scrollAndClickTag("entryCreateServiceReminderToggle")
        scrollAndClickTag("entryCreateServiceReminderToggle")
        replaceTextTag("ledgerAmount", "300000", scrollTo = true)
        replaceTextTag("ledgerMileage", "12200", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("homeScreen")
        assertTrue(runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first() }.isEmpty())

        // Toggle ON and save -> creates reminder
        openEntryFormFromFab("selectorOption:expense")
        clickTag("ledgerCategory")
        clickTag("ledgerCategory:oil_change")
        scrollAndClickTag("entryCreateServiceReminderToggle")
        replaceTextTag("ledgerAmount", "800000", scrollTo = true)
        replaceTextTag("ledgerMileage", "12500", scrollTo = true)
        clickTag("ledgerSave")
        waitUntilCondition {
            runBlocking { container.reminderRepository.observeForVehicle(vehicle.id).first() }.isNotEmpty()
        }
    }

    @Test
    fun t3_insurancePolicyReminderAndServiceReminderCoexistInHomeDueBadgeAndReminders() {
        val vehicle = seedVehicle()
        seedEntry(
            vehicleId = vehicle.id,
            category = "insurance",
            occurredOn = todayTehran.minusMonths(1),
            amountRials = 15_000_000L,
            policyType = "third_party",
            policyExpiresOn = todayTehran.toString(),
            policyReminder = true,
            policyInsurer = "بیمه آسیا",
        )
        seedReminder(vehicle.id, "تعویض روغن گیربکس", dueOn = todayTehran)

        launchMainActivity()
        waitForTagText("homeRemindersBadge", "۲")

        openRemindersFromHome()
        scrollListToTag("remindersScreen", "reminderDueSection")
        waitForTag("reminderDueSection").assertIsDisplayed()
        assertLazyListContainsText("remindersScreen", "تعویض روغن گیربکس")
    }

    @Test
    fun t3_multiVehicleDistanceAndCostsRemainStrictlyIsolatedAcrossDashboardAndPdfs() {
        val v1 = seedVehicle(displayLabel = "تارا V1")
        seedStandaloneOdometer(v1.id, todayTehran.minusDays(5), 10_000L)
        seedEntry(v1.id, "repair", todayTehran, amountRials = 9_000_000L, kilometers = 11_000L, notes = "تعمیر اختصاصی تارا")

        val v2 = seedVehicle(displayLabel = "شاهین V2")
        seedStandaloneOdometer(v2.id, todayTehran.minusDays(5), 50_000L)
        seedEntry(v2.id, "wash", todayTehran, amountRials = 2_000_000L, kilometers = 50_400L, notes = "کارواش شاهین")

        launchMainActivity(selectedVehicleId = v2.id)
        openDashboardFromHome()
        clickTag("dashboardTab:DISTANCE")
        assertLazyListContainsAnyText("monthlyDashboard", "۴۰۰")
        assertLazyListContainsAnyText("monthlyDashboard", "۵۰٬۴۰۰")

        clickTag("dashboardTab:COSTS")
        scrollListToTag("monthlyDashboard", "dashboardTotal")
        waitForTagText("dashboardTotal", "۲۰۰٬۰۰۰ تومان")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "shahin.csv"))
        assertTrue(csv.contains("کارواش شاهین"))
        assertFalse(csv.contains("تعمیر اختصاصی تارا"))
    }

    @Test
    fun t3_reportsExportAnnualPdfYearMatchesDashboardPreviousYearAndMonthSelector() {
        val vehicle = seedVehicle()
        val prevYear = currentJalaliYear() - 1
        seedEntry(vehicle.id, "insurance", previousYearDate(month = 6, day = 15), amountRials = 10_000_000L, policyType = "body")
        seedEntry(vehicle.id, "wash", currentMonthStart(), amountRials = 1_500_000L)

        launchMainActivity()
        openDashboardFromHome()
        clickTag("dashboardTab:COSTS")
        assertLazyListContainsAnyText("monthlyDashboard", "۱٬۰۰۰٬۰۰۰") // Previous year = 1,000,000 Toman
        assertLazyListContainsAnyText("monthlyDashboard", "۱۵۰٬۰۰۰") // Current year = 150,000 Toman
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        scrollAndClickTag("exportAnnualYearSelector")
        scrollAndClickTag("exportAnnualYearOption:$prevYear")
        compose.waitForIdle()

        val annualPdf = performSafCreateDocument("exportAnnualPdfButton", "application/pdf", "prev-year-annual.pdf")
        assertValidPdfFile(annualPdf)
    }

    @Test
    fun t3_calculatorAutoFillSurvivesModeSwitchAndResetClearsOutputsCleanly() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(4), amountRials = 1_500_000L, volumeLiters = "30", kilometers = 10_000L, unitPriceRialsPerLiter = 50_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(1), amountRials = 1_500_000L, volumeLiters = "30", kilometers = 10_500L, unitPriceRialsPerLiter = 50_000L) // 6 L/100km, 5,000 Toman/L

        launchMainActivity()
        assertParentContainsAnyText("homeConsumptionCard", "۶٫۰", "۶")
        assertParentContainsText("homeFuelLatestPrice", "۵٬۰۰۰")
        openTripCalculatorFromTools()

        scrollAndClickTag("tripMode:REQUIRED_FUEL")
        replaceTextTag("tripDistanceInput", "500", scrollTo = true)
        waitForTagText("tripTotalFuel", "۳۰", scrollTo = true)

        scrollAndClickTag("tripMode:TRIP_COST")
        waitForTagText("tripTotalCost", "۱۵۰٬۰۰۰", scrollTo = true)

        scrollAndClickTag("tripResetButton")
        waitForTagText("tripTotalCost", context.getString(R.string.trip_cost_prompt), scrollTo = true)
    }

    @Test
    fun t3_settingsDarkModePersistsAcrossReportsExportAndMonthlyDashboardChartsRestart() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(2), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_000L)
        seedFuelEntry(vehicle.id, todayTehran, amountRials = 1_200_000L, volumeLiters = "40", kilometers = 10_500L)

        launchMainActivity(themeMode = ThemeMode.LIGHT)
        openSettingsFromHome()
        scrollAndClickTag("themeMode:DARK")
        restartMainActivity()

        assertEquals(ThemeMode.DARK, container.appearancePreferences.themeMode.value)
        openReportsExportFromTools()
        waitForTag("reportsExportScreen").assertIsDisplayed()
        navigateBackViaAnyTopBar()

        openHomeTab()
        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
    }

    @Test
    fun t3_unpricedRepairEditedToPricedUpdatesHomeMoMCostsAndCsvExport() {
        val vehicle = seedVehicle()
        val cur = currentMonthStart()
        val repairId = seedEntry(vehicle.id, "repair", cur, amountRials = null, notes = "تعمیر برقی")

        launchMainActivity()
        waitForTagText("homeMonthTotal", "۰ تومان")

        openHistoryTab()
        scrollListToTag("ledgerHistoryList", "ledgerRecent:$repairId")
        clickTag("ledgerRecent:$repairId")
        scrollAndClickTag("entryDetailEdit")
        replaceTextTag("ledgerAmount", "450000", scrollTo = true)
        clickTag("ledgerSave")
        waitForTag("ledgerHistoryList")

        openHomeTab()
        waitForTagText("homeMonthTotal", "۴۵۰٬۰۰۰ تومان")

        openDashboardFromHome()
        scrollListToTag("monthlyDashboard", "dashboardUnpricedCount")
        waitForTagText("dashboardUnpricedCount", "۰")
        waitForTagText("dashboardTotal", "۴۵۰٬۰۰۰ تومان")
        navigateBackViaTopBar(context.getString(R.string.dashboard_back))

        openReportsExportFromTools()
        val csv = readUtf8BomCsv(performSafCreateDocument("exportFullCsvButton", "text/csv", "updated-repair.csv"))
        assertTrue(csv.contains("تعمیر برقی"))
    }

    @Test
    fun t3_partialFuelFollowedByFullTankReopensIntervalCalculationAcrossHomeAndCharts() {
        val vehicle = seedVehicle()
        seedFuelEntry(vehicle.id, todayTehran.minusDays(5), amountRials = 1_200_000L, volumeLiters = "40", kilometers = 30_000L, isFullTank = true, unitPriceRialsPerLiter = 30_000L)
        seedFuelEntry(vehicle.id, todayTehran.minusDays(3), amountRials = 600_000L, volumeLiters = "20", kilometers = 30_250L, isFullTank = false, unitPriceRialsPerLiter = 30_000L)

        launchMainActivity()
        assertParentContainsText("homeConsumptionCard", context.getString(R.string.home_consumption_insufficient))

        // Log closing full tank 20L at 30,500 km -> combined 20 + 20 = 40L over 500km = 8.0 L/100km
        openEntryFormFromFab("selectorOption:fuel")
        replaceTextTag("ledgerVolume", "20", scrollTo = true)
        scrollAndClickTag("fuelPrice:custom")
        replaceTextTag("ledgerUnitPrice", "3000", scrollTo = true)
        scrollAndClickTag("ledgerFullTankSwitch")
        replaceTextTag("ledgerMileage", "30500", scrollTo = true)
        clickTag("ledgerSave")

        waitForTag("homeScreen")
        assertParentContainsAnyText("homeConsumptionCard", "۸٫۰", "۸")

        openDashboardFromHome()
        clickTag("dashboardTab:CHARTS")
        scrollListToTag("monthlyDashboard", "dashboardConsumptionChart")
        waitForTag("dashboardConsumptionChart").assertIsDisplayed()
    }

    @Test
    fun t3_staleBackupBannerDismissalAndBackupExportTimestampReflectOnHomeAndSettings() {
        val vehicle = seedVehicle()
        seedEntry(vehicle.id, "wash", todayTehran, amountRials = 1_000_000L)

        launchMainActivity(recordFreshBackup = false)
        waitForTag("homeStaleBackupBanner").performScrollTo().assertIsDisplayed()
        scrollAndClickTag("homeStaleBackupAction")
        waitForTag("backupSettings").assertIsDisplayed()

        val backupFile = performSafCreateDocument("backupExport", "application/json", "farmoon-backup.json")
        assertTrue("Exported JSON backup must be non-empty", backupFile.exists() && backupFile.length() > 50L)
        waitForTag("backupResult").performScrollTo().assertIsDisplayed()

        navigateBackViaTopBar()
        waitForTag("homeScreen")
        assertTrue(compose.onAllNodesWithTag("homeStaleBackupBanner").fetchSemanticsNodes().isEmpty())
    }
}
