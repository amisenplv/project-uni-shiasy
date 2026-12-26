package org.unishiasy.vehiclelog.ui.components

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.domain.ConsumptionChartPoint
import org.unishiasy.vehiclelog.domain.FuelPricePoint
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.MonthlySpendingBar
import org.unishiasy.vehiclelog.ui.theme.VehicleLogDarkColorScheme
import org.unishiasy.vehiclelog.ui.theme.VehicleLogDarkSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogLightColorScheme
import org.unishiasy.vehiclelog.ui.theme.VehicleLogLightSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerChartsRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun setRtlContent(
        darkTheme: Boolean = false,
        fontScale: Float = 1.0f,
        widthDp: Int? = null,
        content: @Composable () -> Unit,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                val baseDensity = LocalDensity.current
                val density = if (fontScale != 1.0f) {
                    Density(baseDensity.density, fontScale = fontScale)
                } else {
                    baseDensity
                }
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides density,
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        Box(
                            modifier = (if (widthDp != null) Modifier.width(widthDp.dp) else Modifier.fillMaxWidth())
                                .verticalScroll(rememberScrollState()),
                        ) {
                            content()
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun normalizeLineSeriesHandlesEmptySingleIdenticalAndNonFiniteInputs() {
        val empty = normalizeLineSeries(
            values = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -2.0),
            average = Double.NaN,
            clampMinToZero = true,
        )
        assertEquals(0, empty.normalizedY.size)
        assertNull(empty.normalizedAverage)

        val single = normalizeLineSeries(
            values = listOf(Double.NaN, 7.5, Double.POSITIVE_INFINITY),
            average = 7.5,
            clampMinToZero = true,
        )
        assertEquals(1, single.normalizedY.size)
        assertEquals(1, single.validIndices.single())
        assertEquals(0.5f, single.normalizedY[0], 0.001f)
        assertEquals(0.5f, single.normalizedAverage ?: -1f, 0.001f)

        val identical = normalizeLineSeries(
            values = listOf(8.0, 8.0, 8.0),
            average = 8.0,
            clampMinToZero = true,
        )
        assertEquals(3, identical.normalizedY.size)
        assertTrue(identical.maxValue > identical.minValue)
        assertTrue(identical.minValue >= 0.0)
        identical.normalizedY.forEach { y ->
            assertTrue("Expected finite normalized Y in 0..1, got $y", y.isFinite() && y in 0f..1f)
        }
    }

    @Test
    fun normalizeStackedBarsHandlesBigIntegerAboveLongAndFloatMax() {
        val hugeFuel = BigInteger.TEN.pow(45)
        val hugeOther = BigInteger.TEN.pow(44).multiply(BigInteger.valueOf(5))
        val longOverflowFuel = BigInteger("5000000000000000000")
        val longOverflowOther = BigInteger("5000000000000000000")

        val (maxTotal, normalized) = normalizeStackedBars(
            listOf(
                MonthlySpendingBar(
                    month = JalaliMonth(1405, 1),
                    monthLabel = "فروردین ۱۴۰۵",
                    fuelRials = hugeFuel,
                    otherRials = hugeOther,
                ),
                MonthlySpendingBar(
                    month = JalaliMonth(1405, 2),
                    monthLabel = "اردیبهشت ۱۴۰۵",
                    fuelRials = longOverflowFuel,
                    otherRials = longOverflowOther,
                ),
            ),
        )

        assertEquals(hugeFuel + hugeOther, maxTotal)
        assertEquals(2, normalized.size)
        normalized.forEach { bar ->
            assertTrue(bar.fuelFraction.isFinite() && bar.fuelFraction in 0f..1f)
            assertTrue(bar.otherFraction.isFinite() && bar.otherFraction in 0f..1f)
            assertTrue(bar.fuelFraction + bar.otherFraction <= 1.0001f)
        }
        assertTrue(normalized[0].fuelFraction > 0.6f)
        assertTrue(normalized[0].otherFraction > 0.3f)
    }

    @Test
    fun compactFormattersProducePersianDigitsAndNeverEmitNanOrInfinity() {
        assertEquals("۰", formatCompactTomanFromRials(BigInteger.ZERO))
        assertEquals("۵۰", formatCompactTomanFromRials(BigInteger.valueOf(500L)))
        assertEquals("۱٫۵ هزار", formatCompactTomanFromRials(BigInteger.valueOf(15_000L)))
        assertEquals("۲۵۰ هزار", formatCompactTomanFromRials(BigInteger.valueOf(2_500_000L)))
        assertEquals("۱٫۵ میلیون", formatCompactTomanFromRials(BigInteger.valueOf(15_000_000L)))

        val hugeRials = BigInteger.TEN.pow(40)
        val hugeFormatted = formatCompactTomanFromRials(hugeRials)
        assertFalse(hugeFormatted.contains("NaN"))
        assertFalse(hugeFormatted.contains("Infinity"))
        assertFalse(hugeFormatted.contains("—"))
        assertTrue(hugeFormatted.contains("۱۰^"))

        assertEquals("۰", formatChartDecimal(Double.NaN))
        assertEquals("۰", formatChartDecimal(Double.POSITIVE_INFINITY))
        assertEquals("۷٫۵", formatChartDecimal(7.54))
        assertEquals("۳٬۰۰۰", formatCompactTomanPerLiter(3000.0))
        assertEquals("۰", formatCompactTomanPerLiter(Double.NaN))
    }

    @Test
    fun chartPaletteColorsMeetWcagAaAgainstSurfacesInLightAndDarkThemes() {
        val pairs = listOf(
            "Light primary vs surface" to (VehicleLogLightColorScheme.primary to VehicleLogLightColorScheme.surface),
            "Light onWarning vs surface" to (VehicleLogLightSemanticColors.onWarning to VehicleLogLightColorScheme.surface),
            "Light information vs surface" to (VehicleLogLightSemanticColors.information to VehicleLogLightColorScheme.surface),
            "Light fuel bar vs surface" to (VehicleLogLightSemanticColors.chartColor("fuel") to VehicleLogLightColorScheme.surface),
            "Light other bar vs surface" to (VehicleLogLightSemanticColors.chartColor("oil_change") to VehicleLogLightColorScheme.surface),
            "Dark primary vs surface" to (VehicleLogDarkColorScheme.primary to VehicleLogDarkColorScheme.surface),
            "Dark onWarning vs surface" to (VehicleLogDarkSemanticColors.onWarning to VehicleLogDarkColorScheme.surface),
            "Dark information vs surface" to (VehicleLogDarkSemanticColors.information to VehicleLogDarkColorScheme.surface),
            "Dark fuel bar vs surface" to (VehicleLogDarkSemanticColors.chartColor("fuel") to VehicleLogDarkColorScheme.surface),
            "Dark other bar vs surface" to (VehicleLogDarkSemanticColors.chartColor("oil_change") to VehicleLogDarkColorScheme.surface),
        )
        pairs.forEach { (label, colors) ->
            val ratio = contrastRatio(colors.first, colors.second)
            assertTrue("$label must meet >= 3.0:1 graphical contrast, got $ratio", ratio >= 3.0)
        }

        assertTrue(contrastRatio(VehicleLogLightColorScheme.onSurfaceVariant, VehicleLogLightColorScheme.surface) >= 4.5)
        assertTrue(contrastRatio(VehicleLogDarkColorScheme.onSurfaceVariant, VehicleLogDarkColorScheme.surface) >= 4.5)
    }

    @Test
    fun allFourChartsRenderPopulatedDataInLightAndDarkRtlThemes() {
        val consumption = listOf(
            ConsumptionChartPoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 8.2, 500, 41.0),
            ConsumptionChartPoint("2026-04-10", "۱۴۰۵/۰۱/۲۱", 6.8, 500, 34.0),
            ConsumptionChartPoint("2026-04-20", "۱۴۰۵/۰۱/۳۱", 7.4, 500, 37.0),
        )
        val bars = listOf(
            MonthlySpendingBar(JalaliMonth(1405, 1), "فروردین ۱۴۰۵", BigInteger.valueOf(1_500_000L), BigInteger.valueOf(3_500_000L)),
            MonthlySpendingBar(JalaliMonth(1405, 2), "اردیبهشت ۱۴۰۵", BigInteger.valueOf(2_200_000L), BigInteger.valueOf(800_000L)),
        )
        val prices = listOf(
            FuelPricePoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 30_000L),
            FuelPricePoint("2026-04-10", "۱۴۰۵/۰۱/۲۱", 50_000L),
            FuelPricePoint("2026-04-20", "۱۴۰۵/۰۱/۳۱", 100_000L),
        )

        for (dark in listOf(false, true)) {
            setRtlContent(darkTheme = dark) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TrendsSparkline(
                        points = listOf(8.2, 6.8, 7.4),
                        average = 7.5,
                        modifier = Modifier.fillMaxWidth().height(56.dp).testTag("sparkline"),
                    )
                    ConsumptionTrendChart(
                        points = consumption,
                        averageL100Km = 7.5,
                        modifier = Modifier.testTag("consumptionChart"),
                    )
                    MonthlySpendingStackedBarChart(
                        bars = bars,
                        modifier = Modifier.testTag("spendingChart"),
                    )
                    FuelPriceTrendChart(
                        points = prices,
                        modifier = Modifier.testTag("priceChart"),
                    )
                }
            }

            compose.onNodeWithTag("sparkline").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("consumptionChart").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("spendingChart").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("priceChart").performScrollTo().assertIsDisplayed()

            assertTrue(compose.onAllNodesWithText("NaN", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(compose.onAllNodesWithText("Infinity", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(
                compose.onAllNodes(hasContentDescriptionSubstring("نمودار روند مصرف سوخت")).fetchSemanticsNodes().isNotEmpty(),
            )
            assertTrue(
                compose.onAllNodes(hasContentDescriptionSubstring("نمودار ستونی هزینه")).fetchSemanticsNodes().isNotEmpty(),
            )
            assertTrue(
                compose.onAllNodes(hasContentDescriptionSubstring("نمودار روند قیمت")).fetchSemanticsNodes().isNotEmpty(),
            )
        }
    }

    @Test
    fun allFourChartsHandleEmptySinglePointIdenticalAndCorruptInputsWithoutCrash() {
        setRtlContent {
            Column(modifier = Modifier.fillMaxWidth()) {
                TrendsSparkline(
                    points = listOf(Double.NaN, Double.POSITIVE_INFINITY),
                    average = Double.NaN,
                    modifier = Modifier.fillMaxWidth().testTag("sparkEmpty"),
                )
                TrendsSparkline(
                    points = listOf(7.0),
                    average = 7.0,
                    modifier = Modifier.fillMaxWidth().testTag("sparkSingle"),
                )
                ConsumptionTrendChart(
                    points = emptyList(),
                    averageL100Km = null,
                    modifier = Modifier.testTag("consEmpty"),
                )
                ConsumptionTrendChart(
                    points = listOf(ConsumptionChartPoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 7.5, 400, 30.0)),
                    averageL100Km = 7.5,
                    modifier = Modifier.testTag("consSingle"),
                )
                MonthlySpendingStackedBarChart(
                    bars = listOf(
                        MonthlySpendingBar(JalaliMonth(1405, 1), "فروردین ۱۴۰۵", BigInteger.ZERO, BigInteger.ZERO),
                    ),
                    modifier = Modifier.testTag("spendZero"),
                )
                FuelPriceTrendChart(
                    points = listOf(FuelPricePoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", -100L)),
                    modifier = Modifier.testTag("priceInvalid"),
                )
            }
        }

        compose.onNodeWithTag("sparkEmpty").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("sparkSingle").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("consEmpty").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("consSingle").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("spendZero").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("priceInvalid").performScrollTo().assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun monthlySpendingChartRendersHugeBigIntegerValuesWithoutOverflow() {
        val hugeBars = listOf(
            MonthlySpendingBar(
                month = JalaliMonth(1405, 1),
                monthLabel = "فروردین ۱۴۰۵",
                fuelRials = BigInteger.TEN.pow(39),
                otherRials = BigInteger.TEN.pow(38).multiply(BigInteger.valueOf(5)),
            ),
            MonthlySpendingBar(
                month = JalaliMonth(1405, 2),
                monthLabel = "اردیبهشت ۱۴۰۵",
                fuelRials = BigInteger.TEN.pow(38),
                otherRials = BigInteger.ZERO,
            ),
        )

        setRtlContent {
            MonthlySpendingStackedBarChart(
                bars = hugeBars,
                modifier = Modifier.testTag("hugeSpendingChart"),
            )
        }

        compose.onNodeWithTag("hugeSpendingChart").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("NaN", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun compact320dpAnd150PercentFontScaleRendersAllChartsWithoutClippingCrash() {
        val denseConsumption = (1..60).map { i ->
            ConsumptionChartPoint(
                occurredOn = "2026-04-${(i % 28 + 1).toString().padStart(2, '0')}",
                jalaliLabel = "۱۴۰۵/۰۱/${(i % 28 + 1)}",
                consumptionL100Km = 6.0 + (i % 7) * 0.4,
                distanceKm = 400L,
                fuelLiters = 28.0,
            )
        }
        val denseBars = (1..24).map { i ->
            val year = 1404 + (i - 1) / 12
            val month = (i - 1) % 12 + 1
            MonthlySpendingBar(
                month = JalaliMonth(year, month),
                monthLabel = "$year/$month",
                fuelRials = BigInteger.valueOf(1_000_000L * i),
                otherRials = BigInteger.valueOf(500_000L * i),
            )
        }
        val densePrices = (1..40).map { i ->
            FuelPricePoint(
                occurredOn = "2026-04-${(i % 28 + 1).toString().padStart(2, '0')}",
                jalaliLabel = "۱۴۰۵/۰۱/${(i % 28 + 1)}",
                unitPriceRialsPerLiter = 30_000L + i * 1_000L,
            )
        }

        setRtlContent(fontScale = 1.5f, widthDp = 320) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TrendsSparkline(
                    points = denseConsumption.map { it.consumptionL100Km },
                    average = 7.2,
                    modifier = Modifier.fillMaxWidth().testTag("denseSparkline"),
                )
                ConsumptionTrendChart(
                    points = denseConsumption,
                    averageL100Km = 7.2,
                    modifier = Modifier.testTag("denseConsumptionChart"),
                )
                MonthlySpendingStackedBarChart(
                    bars = denseBars,
                    modifier = Modifier.testTag("denseSpendingChart"),
                )
                FuelPriceTrendChart(
                    points = densePrices,
                    modifier = Modifier.testTag("densePriceChart"),
                )
            }
        }

        compose.onNodeWithTag("denseSparkline").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("denseConsumptionChart").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("denseSpendingChart").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("densePriceChart").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun hitTestHelpersResolveBoundaryAndInteriorIndicesDeterministically() {
        assertNull(resolveLineChartIndex(50f, 0f, 100f, 0))
        assertEquals(0, resolveLineChartIndex(50f, 0f, 100f, 1))
        assertEquals(0, resolveLineChartIndex(-10f, 10f, 110f, 3))
        assertEquals(1, resolveLineChartIndex(60f, 10f, 110f, 3))
        assertEquals(2, resolveLineChartIndex(150f, 10f, 110f, 3))

        assertNull(resolveBarChartIndex(50f, 0f, 100f, 0))
        assertEquals(0, resolveBarChartIndex(15f, 10f, 110f, 4))
        assertEquals(3, resolveBarChartIndex(105f, 10f, 110f, 4))
    }

    @Test
    fun tappingChartsShowsTooltipAndRetappingDismissesWithoutEmDashes() {
        val consumption = listOf(
            ConsumptionChartPoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 8.2, 500, 41.0),
            ConsumptionChartPoint("2026-04-10", "۱۴۰۵/۰۱/۲۱", 6.8, 500, 34.0),
            ConsumptionChartPoint("2026-04-20", "۱۴۰۵/۰۱/۳۱", 7.4, 500, 37.0),
        )
        val bars = listOf(
            MonthlySpendingBar(JalaliMonth(1405, 1), "فروردین ۱۴۰۵", BigInteger.valueOf(1_500_000L), BigInteger.valueOf(3_500_000L)),
            MonthlySpendingBar(JalaliMonth(1405, 2), "اردیبهشت ۱۴۰۵", BigInteger.valueOf(2_200_000L), BigInteger.valueOf(800_000L)),
        )
        val prices = listOf(
            FuelPricePoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 30_000L),
            FuelPricePoint("2026-04-10", "۱۴۰۵/۰۱/۲۱", 50_000L),
        )

        setRtlContent(widthDp = 360) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ConsumptionTrendChart(points = consumption, averageL100Km = 7.5, modifier = Modifier.testTag("tapCons"))
                MonthlySpendingStackedBarChart(bars = bars, modifier = Modifier.testTag("tapSpend"))
                FuelPriceTrendChart(points = prices, modifier = Modifier.testTag("tapPrice"))
            }
        }

        // Consumption chart tap -> tooltip appears -> re-tap same spot -> dismisses
        compose.onNodeWithTag("tapCons").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("consumptionChartTooltip").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("tapCons").performTouchInput { click(center) }
        compose.onNodeWithTag("consumptionChartTooltip").assertDoesNotExist()

        // Spending stacked bar chart tap -> tooltip appears -> re-tap dismisses
        compose.onNodeWithTag("tapSpend").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("spendingChartTooltip").assertIsDisplayed()
        compose.onNodeWithTag("tapSpend").performTouchInput { click(center) }
        compose.onNodeWithTag("spendingChartTooltip").assertDoesNotExist()

        // Fuel price chart tap -> tooltip appears -> re-tap dismisses
        compose.onNodeWithTag("tapPrice").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("priceChartTooltip").assertIsDisplayed()
        compose.onNodeWithTag("tapPrice").performTouchInput { click(center) }
        compose.onNodeWithTag("priceChartTooltip").assertDoesNotExist()
    }

    @Test
    fun edgePointTooltipClampsInsideChartBoundsInRtlAndLtrAt320dp150FontScale() {
        val consumption = listOf(
            ConsumptionChartPoint("2026-04-01", "1405/01/12", 8.2, 500, 41.0),
            ConsumptionChartPoint("2026-04-10", "1405/01/21", 6.8, 500, 34.0),
            ConsumptionChartPoint("2026-04-20", "1405/01/31", 7.4, 500, 37.0),
        )

        for (lang in listOf(AppLanguage.PERSIAN, AppLanguage.ENGLISH)) {
            val dir = if (lang == AppLanguage.PERSIAN) LayoutDirection.Rtl else LayoutDirection.Ltr
            compose.activity.runOnUiThread {
                compose.activity.setContent {
                    VehicleLogTheme(appLanguage = lang) {
                        val baseDensity = LocalDensity.current
                        CompositionLocalProvider(
                            LocalLayoutDirection provides dir,
                            LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                        ) {
                            Box(modifier = Modifier.width(320.dp)) {
                                ConsumptionTrendChart(
                                    points = consumption,
                                    averageL100Km = 7.5,
                                    modifier = Modifier.testTag("clampedChart"),
                                )
                            }
                        }
                    }
                }
            }
            compose.waitForIdle()

            val chartNode = compose.onNodeWithTag("clampedChart")
            val chartBounds = chartNode.getUnclippedBoundsInRoot()

            // Tap far left edge
            chartNode.performTouchInput { click(Offset(2f, centerY)) }
            val leftTooltip = compose.onNodeWithTag("consumptionChartTooltip").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(
                "Left-edge tooltip ($leftTooltip) escaped chart bounds ($chartBounds) in $lang",
                leftTooltip.left >= chartBounds.left && leftTooltip.right <= chartBounds.right,
            )

            // Tap far right edge
            chartNode.performTouchInput { click(Offset(right - 2f, centerY)) }
            val rightTooltip = compose.onNodeWithTag("consumptionChartTooltip").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(
                "Right-edge tooltip ($rightTooltip) escaped chart bounds ($chartBounds) in $lang",
                rightTooltip.left >= chartBounds.left && rightTooltip.right <= chartBounds.right,
            )
        }
    }

    @Test
    fun verticalSwipeOnInteractiveChartScrollsParentLazyColumnWithoutHijack() {
        val consumption = listOf(
            ConsumptionChartPoint("2026-04-01", "۱۴۰۵/۰۱/۱۲", 8.2, 500, 41.0),
            ConsumptionChartPoint("2026-04-10", "۱۴۰۵/۰۱/۲۱", 6.8, 500, 34.0),
        )
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    LazyColumn(modifier = Modifier.fillMaxSize().testTag("chartParentList")) {
                        item(key = "chart") {
                            ConsumptionTrendChart(
                                points = consumption,
                                averageL100Km = 7.5,
                                modifier = Modifier.testTag("scrollableChart"),
                            )
                        }
                        items(20) { index ->
                            Text("Row $index", modifier = Modifier.height(56.dp).testTag("listRow:$index"))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        val beforeTop = compose.onNodeWithTag("scrollableChart").getUnclippedBoundsInRoot().top
        compose.onNodeWithTag("scrollableChart").performTouchInput { swipeUp() }
        compose.waitForIdle()
        val afterNodes = compose.onAllNodesWithText("Row 0").fetchSemanticsNodes()
        val scrolled = if (afterNodes.isEmpty()) true else {
            compose.onNodeWithTag("scrollableChart").getUnclippedBoundsInRoot().top < beforeTop
        }
        assertTrue("Vertical swipe on chart should scroll parent LazyColumn", scrolled)
    }

    private fun hasContentDescriptionSubstring(needle: String): SemanticsMatcher =
        SemanticsMatcher("ContentDescription contains '$needle'") { node ->
            val descriptions = node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            descriptions.any { it.contains(needle) }
        }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
