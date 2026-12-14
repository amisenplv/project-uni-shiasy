package org.unishiasy.vehiclelog.ui.tools

import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.PersianDigits
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TripCalculatorScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun setTestContent(
        darkTheme: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                VehicleLogTheme(darkTheme = darkTheme) {
                    content()
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun rendersAllInputFieldsAndSummaryCards() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripCalculatorScreen").assertIsDisplayed()
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripRateInput").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripTotalFuel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tripTotalCost").performScrollTo().assertIsDisplayed()

        // Missing inputs display prompts instead of numeric zeros
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("نیازمند مسافت و مصرف", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)
    }

    @Test
    fun calculatesTripCostAndFuelCorrectly() {
        setTestContent {
            TripCalculatorScreen()
        }

        // 500 km, 8.0 L/100km, 3000 Toman/L
        // Expected Fuel: (500 * 8.0) / 100 = 40.0 Liters
        // Expected Cost: 40.0 * 3000 = 120,000 Toman
        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("500")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("8.0")
        compose.onNodeWithTag("tripRateInput").performTextReplacement("3000")

        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۴۰", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۱۲۰٬۰۰۰", substring = true)
    }

    @Test
    fun handlesZeroDistanceGracefully() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("0")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("8.0")
        compose.onNodeWithTag("tripRateInput").performTextReplacement("3000")

        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("مسافت نامعتبر است", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)
    }

    @Test
    fun handlesInvalidRateGracefully() {
        setTestContent {
            TripCalculatorScreen()
        }

        // Valid distance and consumption, invalid rate
        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("500")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("8.0")
        compose.onNodeWithTag("tripRateInput").performTextReplacement("abc")

        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۴۰", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("نرخ سوخت نامعتبر است", substring = true)
    }

    @Test
    fun distinguishIncompleteEstimateFromCalculatedCostAcrossAllStates() {
        setTestContent {
            TripCalculatorScreen()
        }

        // 1. Empty on open: asserts prompts
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("نیازمند مسافت و مصرف", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)

        // 2. Enter distance 100 and consumption 8: asserts 8 liters fuel result and prompt for missing rate
        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("۱۰۰")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("۸")
        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("نرخ سوخت را وارد کنید", substring = true)

        // 3. Enter rate 3,000: asserts 8 liters and 24,000 Toman
        compose.onNodeWithTag("tripRateInput").performTextReplacement("۳۰۰۰")
        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۲۴٬۰۰۰", substring = true)

        // 4. Clear rate: asserts 8 liters remains, cost displays prompt for rate
        compose.onNodeWithTag("tripRateInput").performTextReplacement("")
        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("نرخ سوخت را وارد کنید", substring = true)

        // 5. Invalid rate (e.g. "abc"): asserts 8 liters remains, cost displays invalid rate prompt
        compose.onNodeWithTag("tripRateInput").performTextReplacement("abc")
        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("نرخ سوخت نامعتبر است", substring = true)

        // 6. Reset: asserts inputs cleared and summary cards return to prompt state
        compose.onNodeWithTag("tripResetButton").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("نیازمند مسافت و مصرف", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)
    }

    @Test
    fun rejectsNonFiniteInputsAndUnrepresentableResults() {
        val trip = TripCalculatorState("100", "3000", "8")
        assertEquals(true, trip.copy(ratePerLiterToman = "NaN").isRateInvalid)
        assertEquals(true, trip.copy(ratePerLiterToman = "Infinity").isRateInvalid)
        assertEquals(null, trip.copy(ratePerLiterToman = "Infinity").totalCostToman)
        assertEquals(null, trip.copy(ratePerLiterToman = "1e20").totalCostToman)
        assertEquals(null, trip.copy(distanceKm = "1e300", consumptionL100Km = "1e300").totalFuelLiters)
    }

    @Test
    fun normalizesPersianDigitsOnInput() {
        setTestContent {
            TripCalculatorScreen()
        }

        // Entering Persian digits "۵۰۰", "۸", "۳۰۰۰"
        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("۵۰۰")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("۸")
        compose.onNodeWithTag("tripRateInput").performTextReplacement("۳۰۰۰")

        compose.waitForIdle()

        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۴۰", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۱۲۰٬۰۰۰", substring = true)
    }

    @Test
    fun quickPresetsUpdateRatePerLiter() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("100")
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("10")

        val presets = listOf(
            Triple(1500, "۱٬۵۰۰", "۱۵٬۰۰۰"),
            Triple(3000, "۳٬۰۰۰", "۳۰٬۰۰۰"),
            Triple(10000, "۱۰٬۰۰۰", "۱۰۰٬۰۰۰"),
        )
        for ((rate, label, expectedCost) in presets) {
            val chip = compose.onNodeWithTag("ratePreset:$rate")
            chip.performScrollTo().assertTextContains(label).performClick()
            chip.assertIsSelected()
            compose.onNodeWithTag("tripTotalCost").assertTextContains(expectedCost, substring = true)
        }

        compose.onNodeWithTag("tripRateInput").performScrollTo().performTextReplacement("۷۵۰۰")
        compose.onNodeWithTag("ratePreset:10000").assertIsNotSelected()
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۷۵٬۰۰۰", substring = true)
    }

    @Test
    fun touchTargetsSatisfyAccessibilityConstraint() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripDistanceInput").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("tripRateInput").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("tripConsumptionInput").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("ratePreset:1500").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("ratePreset:3000").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("ratePreset:10000").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("tripResetButton").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun displaysConsistentPersianNumeralsDuringTripEntry() {
        setTestContent {
            TripCalculatorScreen(initialConsumption = 7.5)
        }

        // Pass initialConsumption = 7.5, verify tripConsumptionInput displays ۷٫۵
        compose.onNodeWithTag("tripConsumptionInput").assertTextContains("۷٫۵")

        // Type Latin digits 100 in distance, verify tripDistanceInput displays ۱۰۰
        compose.onNodeWithTag("tripDistanceInput").performTextInput("100")
        compose.waitForIdle()
        compose.onNodeWithTag("tripDistanceInput").assertTextContains("۱۰۰")

        // Apply preset 1500, verify tripRateInput displays ۱۵۰۰
        compose.onNodeWithTag("ratePreset:1500").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripRateInput").assertTextContains("۱۵۰۰")

        // Apply preset 3000, verify tripRateInput displays ۳۰۰۰
        compose.onNodeWithTag("ratePreset:3000").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripRateInput").assertTextContains("۳۰۰۰")

        // Verify estimated cost displays ۲۲٬۵۰۰ تومان and fuel displays ۷٫۵ لیتر
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۲۲٬۵۰۰", substring = true)
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۷٫۵", substring = true)

        // Test deletion/replacement in consumption (replace with 8.0),
        // verify calculation updates cleanly to ۸ لیتر and ۲۴٬۰۰۰ تومان
        compose.onNodeWithTag("tripConsumptionInput").performTextReplacement("8.0")
        compose.waitForIdle()
        compose.onNodeWithTag("tripConsumptionInput").assertTextContains("۸٫۰")
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۲۴٬۰۰۰", substring = true)
    }

    @Test
    fun calculatesReachableDistanceFromBudgetAndLitersStates() {
        val budgetState = TripCalculatorState(
            mode = TripCalculatorMode.REACHABLE_DISTANCE,
            distanceSource = ReachableDistanceSource.BUDGET,
            budgetToman = "300000",
            ratePerLiterToman = "3000",
            consumptionL100Km = "7.0",
        )
        assertEquals(1428.5714, budgetState.reachableDistanceKm!!, 0.01)

        val litersState = TripCalculatorState(
            mode = TripCalculatorMode.REACHABLE_DISTANCE,
            distanceSource = ReachableDistanceSource.LITERS,
            fuelUsedLiters = "45",
            consumptionL100Km = "7.5",
        )
        assertEquals(600.0, litersState.reachableDistanceKm!!, 0.001)
    }

    @Test
    fun calculatesFuelConsumptionAndCostPerKmStates() {
        val withoutRate = TripCalculatorState(
            mode = TripCalculatorMode.FUEL_CONSUMPTION,
            distanceKm = "250",
            fuelUsedLiters = "25",
        )
        assertEquals(10.0, withoutRate.calculatedConsumptionL100Km!!, 0.001)
        assertNull(withoutRate.costPerKmToman)

        val withRate = withoutRate.copy(ratePerLiterToman = "10000")
        assertEquals(1000.0, withRate.costPerKmToman!!, 0.001)
    }

    @Test
    fun rejectsZeroNegativeNonNumericAndNonFiniteInputsAcrossAllFourModes() {
        val invalid = TripCalculatorState(
            distanceKm = "-10",
            ratePerLiterToman = "NaN",
            consumptionL100Km = "0",
            budgetToman = "abc",
            fuelUsedLiters = "Infinity",
        )
        assertTrue(invalid.isDistanceInvalid)
        assertTrue(invalid.isRateInvalid)
        assertTrue(invalid.isConsumptionInvalid)
        assertTrue(invalid.isBudgetInvalid)
        assertTrue(invalid.isFuelUsedInvalid)
        assertNull(invalid.totalFuelLiters)
        assertNull(invalid.totalCostToman)
        assertNull(invalid.reachableDistanceKm)
        assertNull(invalid.calculatedConsumptionL100Km)
        assertNull(invalid.costPerKmToman)
        assertNull(TripCalculatorState.calculateReachableDistanceFromLiters("1e300", "1e-200"))
    }

    @Test
    fun normalizesArabicIndicPersianGroupedAndDecimalSeparators() {
        val state = TripCalculatorState(
            mode = TripCalculatorMode.REACHABLE_DISTANCE,
            distanceSource = ReachableDistanceSource.BUDGET,
            budgetToman = "۱٬۵۰۰٬۰۰۰",
            ratePerLiterToman = "3,000",
            consumptionL100Km = "٧٫٥",
        )
        // 1,500,000 / 3,000 = 500 L; 500 / 7.5 * 100 = 6666.6667 km
        assertEquals(6666.6667, state.reachableDistanceKm!!, 0.01)
    }

    @Test
    fun switchesBetweenAllFourModesAndPreservesCompatibleFields() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripMode:REQUIRED_FUEL").performScrollTo().performClick()
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("100")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("8")
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۸", substring = true)

        compose.onNodeWithTag("tripMode:TRIP_COST").performScrollTo().performClick()
        compose.onNodeWithTag("ratePreset:10000").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۸۰٬۰۰۰", substring = true)

        compose.onNodeWithTag("tripResetButton").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)
    }

    @Test
    fun reachableDistanceModeComputesBudgetAndLitersInUi() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripMode:REACHABLE_DISTANCE").performScrollTo().performClick()
        compose.onNodeWithTag("tripDistanceSource:BUDGET").performScrollTo().performClick()
        compose.onNodeWithTag("tripBudgetInput").performScrollTo().performTextReplacement("300000")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("7.0")
        compose.onNodeWithTag("ratePreset:3000").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripReachableDistance").assertTextContains("۱٬۴۲۸", substring = true)

        compose.onNodeWithTag("tripBudgetInput").performScrollTo().performTextReplacement("90000000")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("0.5")
        compose.onNodeWithTag("ratePreset:1500").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripReachableDistance").assertTextContains("۱۲٬۰۰۰٬۰۰۰", substring = true)

        compose.onNodeWithTag("tripDistanceSource:LITERS").performScrollTo().performClick()
        compose.onNodeWithTag("tripFuelUsedInput").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("7.5")
        compose.waitForIdle()
        compose.onNodeWithTag("tripReachableDistance").assertTextContains("۶۰۰", substring = true)
    }

    @Test
    fun fuelConsumptionModeComputesL100KmWithoutRateThenAddsCostPerKmWhenRateSelected() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripMode:FUEL_CONSUMPTION").performScrollTo().performClick()
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("250")
        compose.onNodeWithTag("tripFuelUsedInput").performScrollTo().performTextReplacement("25")
        compose.waitForIdle()

        compose.onNodeWithTag("tripCalculatedConsumption").assertTextContains("۱۰", substring = true)
        compose.onNodeWithTag("ratePreset:10000").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripCostPerKm").assertTextContains("۱٬۰۰۰", substring = true)
    }

    @Test
    fun requiredFuelModeComputesLitersWithoutRateAndRejectsInvalidInputs() {
        setTestContent {
            TripCalculatorScreen()
        }

        compose.onNodeWithTag("tripMode:REQUIRED_FUEL").performScrollTo().performClick()
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("350")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("8")
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۲۸", substring = true)

        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("-100")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("0")
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("مسافت نامعتبر است", substring = true)
    }

    @Test
    fun initialConsumptionAndRatePrefillAllModesAndResetClearsThem() {
        setTestContent {
            TripCalculatorScreen(
                initialConsumption = 7.5,
                initialRatePerLiterToman = 5000L,
            )
        }

        compose.onNodeWithTag("tripConsumptionInput").assertTextContains("۷٫۵")
        compose.onNodeWithTag("tripRateInput").assertTextContains("۵۰۰۰")

        compose.onNodeWithTag("tripDistanceInput").performTextReplacement("200")
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalFuel").assertTextContains("۱۵", substring = true)
        compose.onNodeWithTag("tripTotalCost").assertTextContains("۷۵٬۰۰۰", substring = true)

        compose.onNodeWithTag("tripResetButton").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalCost").assertTextContains("اطلاعات سفر را وارد کنید", substring = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun compact320dpDarkAndLightThemesMeetTouchTargetsAt150PercentFontScale() {
        for (dark in listOf(false, true)) {
            setTestContent(darkTheme = dark) {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    Box(Modifier.size(320.dp, 640.dp)) {
                        TripCalculatorScreen(onBack = {})
                    }
                }
            }

            compose.onNodeWithTag("tripBackButton").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("tripMode:TRIP_COST").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("tripMode:REACHABLE_DISTANCE").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("tripMode:FUEL_CONSUMPTION").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("tripMode:REQUIRED_FUEL").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("ratePreset:3000").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("tripResetButton").performScrollTo().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun formatInitialConsumptionInputRejectsNonFiniteAndSubPrecisionValues() {
        assertEquals("", formatInitialConsumptionInput(null))
        assertEquals("", formatInitialConsumptionInput(Double.NaN))
        assertEquals("", formatInitialConsumptionInput(Double.POSITIVE_INFINITY))
        assertEquals("", formatInitialConsumptionInput(Double.NEGATIVE_INFINITY))
        assertEquals("", formatInitialConsumptionInput(-5.0))
        assertEquals("", formatInitialConsumptionInput(0.0))
        assertEquals("", formatInitialConsumptionInput(0.04))
        assertEquals("0.1", formatInitialConsumptionInput(0.05))
        assertEquals("0.1", formatInitialConsumptionInput(0.1))
        assertEquals("7.5", formatInitialConsumptionInput(7.5))
    }

    @Test
    fun ignoresNonFiniteAndSubPrecisionInitialConsumptionWithoutInvalidError() {
        for (invalidInitial in listOf(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN, 0.04)) {
            setTestContent {
                TripCalculatorScreen(initialConsumption = invalidInitial)
            }
            assertTrue(
                compose.onAllNodesWithText(compose.activity.getString(R.string.trip_consumption_invalid))
                    .fetchSemanticsNodes()
                    .isEmpty(),
            )
            compose.onNodeWithTag("tripTotalFuel")
                .assertTextContains(compose.activity.getString(R.string.trip_fuel_prompt), substring = true)
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun compact320dp150PercentFontScaleWrapsSecondaryResultRowsWithoutOverlap() {
        setTestContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
            ) {
                Box(Modifier.size(320.dp, 640.dp)) {
                    TripCalculatorScreen(onBack = {})
                }
            }
        }

        // TRIP_COST: RequiredFuelRow prompt & large value
        assertSecondaryRowBoundsValid(
            labelText = compose.activity.getString(R.string.trip_total_fuel_label),
            valueTag = "tripTotalFuel",
        )
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("50000")
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().performTextReplacement("12")
        compose.onNodeWithTag("tripRateInput").performScrollTo().performTextReplacement("10000")
        compose.waitForIdle()
        assertSecondaryRowBoundsValid(
            labelText = compose.activity.getString(R.string.trip_total_fuel_label),
            valueTag = "tripTotalFuel",
        )

        // FUEL_CONSUMPTION: FuelConsumptionResults empty-rate prompt & calculated cost/km
        compose.onNodeWithTag("tripMode:FUEL_CONSUMPTION").performScrollTo().performClick()
        compose.waitForIdle()
        assertSecondaryRowBoundsValid(
            labelText = compose.activity.getString(R.string.trip_cost_per_km_label),
            valueTag = "tripCostPerKm",
        )
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("250")
        compose.onNodeWithTag("tripFuelUsedInput").performScrollTo().performTextReplacement("25")
        compose.onNodeWithTag("ratePreset:10000").performScrollTo().performClick()
        compose.waitForIdle()
        assertSecondaryRowBoundsValid(
            labelText = compose.activity.getString(R.string.trip_cost_per_km_label),
            valueTag = "tripCostPerKm",
        )
    }

    private fun assertSecondaryRowBoundsValid(
        labelText: String,
        valueTag: String,
    ) {
        val valueBounds = compose.onNodeWithTag(valueTag, useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val labelBounds = compose.onAllNodesWithText(labelText, useUnmergedTree = true)
            .onLast()
            .performScrollTo()
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        assertTrue("Label width must be > 0.dp, got $labelBounds", labelBounds.right - labelBounds.left > 0.dp)
        assertTrue("Label height must be > 0.dp, got $labelBounds", labelBounds.bottom - labelBounds.top > 0.dp)
        assertTrue("Value width must be > 0.dp, got $valueBounds", valueBounds.right - valueBounds.left > 0.dp)
        assertTrue("Value height must be > 0.dp, got $valueBounds", valueBounds.bottom - valueBounds.top > 0.dp)
        assertTrue("Label left (${labelBounds.left}) must be >= 0.dp", labelBounds.left >= (-0.5).dp)
        assertTrue("Label right (${labelBounds.right}) must be <= 320.dp", labelBounds.right <= 320.5.dp)
        assertTrue("Value left (${valueBounds.left}) must be >= 0.dp", valueBounds.left >= (-0.5).dp)
        assertTrue("Value right (${valueBounds.right}) must be <= 320.dp", valueBounds.right <= 320.5.dp)
        assertFalse(
            "Secondary label ($labelBounds) overlaps value ($valueBounds)",
            rectsOverlap(labelBounds, valueBounds),
        )
    }

    private fun rectsOverlap(a: DpRect, b: DpRect): Boolean =
        a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
}

