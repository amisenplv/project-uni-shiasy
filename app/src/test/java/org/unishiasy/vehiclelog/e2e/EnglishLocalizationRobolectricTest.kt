package org.unishiasy.vehiclelog.e2e

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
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
        compose.onNodeWithTag("tripTotalFuel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripTotalCost").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1,500").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("10,000").performScrollTo().assertIsDisplayed()
    }
}
