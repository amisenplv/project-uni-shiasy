package org.unishiasy.vehiclelog.ui

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.ui.components.EntrySelectorSheet
import org.unishiasy.vehiclelog.ui.components.LedgerFabContentClearance
import org.unishiasy.vehiclelog.ui.ledger.DashboardTab
import org.unishiasy.vehiclelog.ui.ledger.MonthlyDashboardScreen
import org.unishiasy.vehiclelog.ui.ledger.MonthlyDashboardState
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MuseUiUxPolishRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val vehicle = VehicleEntity(
        id = "11111111-1111-1111-1111-111111111111",
        kind = "car",
        displayLabel = "207 TU3",
        catalogKey = "peugeot_207",
        productionYear = 1402,
        productionYearCalendar = "solar_hijri",
        tankCapacityMl = 50_000L,
    )

    @Test
    fun fabContentClearanceCoversFloatingDockAndFab() {
        assertTrue(
            "LedgerFabContentClearance must be >= 120.dp to clear floating dock + FAB",
            LedgerFabContentClearance >= 120.dp,
        )
    }

    @Test
    fun entrySelectorSheetShowsActiveVehiclePillAndOdometerAndReminderOptions() {
        compose.activity.setContent {
            VehicleLogTheme {
                EntrySelectorSheet(
                    vehicleLabel = vehicle.displayLabel,
                    onDismiss = {},
                    onSelectFuel = {},
                    onSelectExpense = {},
                    onSelectInsurance = {},
                    onSelectIncome = {},
                    onSelectOdometer = {},
                    onSelectReminder = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("selectorActiveVehiclePill").assertIsDisplayed()
        compose.onNodeWithText("207 TU3").assertIsDisplayed()
        compose.onNodeWithTag("selectorOption:odometer").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("selectorOption:reminder").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dashboardDisplaysMonthAndAllTimeScopeBadges() {
        val currentMonth = JalaliMonth(1405, 10)
        val entry = HistoryEntry(
            id = "e1",
            vehicleId = vehicle.id,
            category = "fuel",
            occurredOn = "2026-12-01",
            createdAtEpochMillis = 1_700_000_000_000L,
            notes = null,
            amountRials = 5_500_000L,
            fuelVolumeMl = 55_000L,
            linkedOdometerKm = 89_000L,
            isFullTank = true,
        )
        val stats = VehicleStatisticsCalculator.calculate(
            entries = listOf(entry),
            readings = emptyList(),
            today = java.time.LocalDate.of(2026, 12, 25),
            targetVehicleId = vehicle.id,
        )
        val dashboardState = MonthlyDashboardState(
            currentMonth = currentMonth,
            selectedMonth = currentMonth,
            selectedTab = DashboardTab.COSTS,
            report = VehicleMonthlyReport(
                months = emptyList(),
                unassignedEntries = emptyList(),
            ),
            statistics = stats,
        )
        compose.activity.setContent {
            VehicleLogTheme {
                MonthlyDashboardScreen(
                    vehicle = vehicle,
                    state = dashboardState,
                    onSelect = {},
                    onSelectTab = {},
                    onSelectTimeframe = {},
                    onBack = {},
                    onRetry = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("dashboardMonthScopeBadge").assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardAllTimeScopeBadge"))
        compose.onNodeWithTag("dashboardAllTimeScopeBadge").assertIsDisplayed()
    }
}
