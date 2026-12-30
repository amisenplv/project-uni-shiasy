package org.unishiasy.vehiclelog.e2e

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigInteger
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.MonthlyReport
import org.unishiasy.vehiclelog.data.ReportTotals
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.ui.ledger.EntryDraft
import org.unishiasy.vehiclelog.ui.ledger.EntryField
import org.unishiasy.vehiclelog.ui.ledger.FuelPrice
import org.unishiasy.vehiclelog.ui.ledger.MonthlyDashboardScreen
import org.unishiasy.vehiclelog.ui.ledger.MonthlyDashboardState
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.InterFontFamily
import org.unishiasy.vehiclelog.ui.theme.EstedadFontFamily
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.theme.vehicleLogTypography
import org.unishiasy.vehiclelog.ui.tools.TripCalculatorScreen
import org.unishiasy.vehiclelog.ui.tools.TripCalculatorState

@RunWith(RobolectricTestRunner::class)
class EnglishLocalizationRobolectricTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun englishThemeSetsLtrAndTripCalculatorRendersLatinDigitsAtNarrow150Font() {
        var observedDirection: LayoutDirection? = null
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme(
                    appLanguage = AppLanguage.ENGLISH,
                    calendarSystem = CalendarSystem.GREGORIAN,
                    darkTheme = false,
                ) {
                    observedDirection = LocalLayoutDirection.current
                    val baseDensity = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                    ) {
                        Box(Modifier.width(320.dp)) {
                            TripCalculatorScreen(
                                state = TripCalculatorState(
                                    distanceKm = "100",
                                    ratePerLiterToman = "3000",
                                    consumptionL100Km = "8",
                                ),
                                onDistanceChange = {},
                                onRateChange = {},
                                onConsumptionChange = {},
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        assertEquals(LayoutDirection.Ltr, observedDirection)
        assertEquals(InterFontFamily, vehicleLogTypography(AppLanguage.ENGLISH).bodyMedium.fontFamily)
        assertEquals("tnum", vehicleLogTypography(AppLanguage.ENGLISH).bodyMedium.fontFeatureSettings)
        assertEquals(EstedadFontFamily, vehicleLogTypography(AppLanguage.PERSIAN).bodyMedium.fontFamily)
        // Persian Estedad intentionally leaves `tnum` disabled so U+066C/U+066B separators stay compact.
        assertEquals(null, vehicleLogTypography(AppLanguage.PERSIAN).bodyMedium.fontFeatureSettings)
        compose.onNodeWithTag("tripTotalFuel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripTotalCost").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1,500").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("10,000").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun entryDraftFuelAutoCalculationAndRatesUseLatinDigitsInEnglish() {
        val draft = EntryDraft(
            vehicleId = "v1",
            id = UUID.randomUUID(),
            createdAt = 1_000L,
            category = EntryCategory.Fuel,
            volume = "20",
            fuelPrice = FuelPrice.Standard,
        ).withFuelAutoCalculation(EntryField.Volume, AppLanguage.ENGLISH)

        assertEquals("60,000", draft.amount)
        assertTrue(draft.amount.none { it in '۰'..'۹' || it == '٬' })

        val derived = EntryDraft(
            vehicleId = "v1",
            id = UUID.randomUUID(),
            createdAt = 1_000L,
            category = EntryCategory.Fuel,
            volume = "20",
            amount = "60000",
        ).derivedFuelRate(AppLanguage.ENGLISH)
        assertEquals("3,000", derived)

        val editedSaved = EntryDraft(
            vehicleId = "v1",
            id = UUID.randomUUID(),
            createdAt = 1_000L,
            editing = true,
            category = EntryCategory.Fuel,
            originalFuelAmountRials = 600_000L,
            originalFuelVolumeMl = 20_000L,
        ).savedFuelRate(AppLanguage.ENGLISH)
        assertEquals("3,000", editedSaved)
    }

    @Test
    fun monthlyDashboardRendersEnglishGregorianMonthAndLatinDigits() {
        val month = JalaliMonth(2026, 4)
        val report = VehicleMonthlyReport(
            months = listOf(
                MonthlyReport(
                    month = month,
                    totals = ReportTotals(entryCount = 2, totalRials = BigInteger.valueOf(5_000_000L)),
                    categories = mapOf("fuel" to ReportTotals(entryCount = 2, totalRials = BigInteger.valueOf(5_000_000L))),
                ),
            ),
            unassignedEntries = emptyList(),
        )
        val vehicle = VehicleEntity(id = "v1", kind = "car", displayLabel = "Test Car")
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme(
                    appLanguage = AppLanguage.ENGLISH,
                    calendarSystem = CalendarSystem.GREGORIAN,
                    darkTheme = false,
                ) {
                    MonthlyDashboardScreen(
                        vehicle = vehicle,
                        state = MonthlyDashboardState(
                            report = report,
                            currentMonth = month,
                            selectedMonth = month,
                        ),
                        onSelect = {},
                        onRetry = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onAllNodesWithText("April 2026", substring = true).onFirst().assertIsDisplayed()
        compose.onNodeWithText("500,000", substring = true).assertIsDisplayed()
    }
}
