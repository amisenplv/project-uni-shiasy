package org.unishiasy.vehiclelog.ui.ledger

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigInteger
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.MonthlyReport
import org.unishiasy.vehiclelog.data.ReportTotals
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.CostStats
import org.unishiasy.vehiclelog.domain.DistanceStats
import org.unishiasy.vehiclelog.domain.FillUpPeriodSummary
import org.unishiasy.vehiclelog.domain.FillUpStats
import org.unishiasy.vehiclelog.domain.HomeFuelSummary
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.MonthlyCostComparison
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.domain.VehicleStatistics
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonthlyDashboardStatsRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val vehicle = VehicleEntity(id = "v1", kind = "car", displayLabel = "سمند سورن پلاس")
    private val today = LocalDate.of(2026, 4, 15) // 1405-01-26
    private val currentMonth = JalaliMonth(1405, 1)

    private fun renderDashboard(
        state: MonthlyDashboardState,
        darkTheme: Boolean = false,
        fontScale: Float = 1.0f,
        onSelectTab: (DashboardTab) -> Unit = {},
        onSelectTimeframe: (StatisticsTimeframe) -> Unit = {},
        onRetry: () -> Unit = {},
        onOpenExport: (() -> Unit)? = null,
    ) {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale = fontScale),
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        MonthlyDashboardScreen(
                            vehicle = vehicle,
                            state = state,
                            onSelect = {},
                            onRetry = onRetry,
                            onBack = {},
                            onSelectTab = onSelectTab,
                            onSelectTimeframe = onSelectTimeframe,
                            onOpenExport = onOpenExport,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun sampleStatistics(): VehicleStatistics {
        val d0 = "2025-07-01" // 1404-04-10 (prev year)
        val d1 = "2026-03-01" // 1404-12-10 (prev month)
        val d2 = "2026-04-05" // 1405-01-16 (this month)
        val entries = listOf(
            HistoryEntry("e0", vehicle.id, "fuel", d0, 1_000L, null, 600_000L, 20_000L, 10_000L, isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
            HistoryEntry("e1", vehicle.id, "fuel", d1, 2_000L, null, 2_000_000L, 40_000L, 10_500L, isFullTank = true, fuelUnitPriceRialsPerLiter = 50_000L),
            HistoryEntry("e2", vehicle.id, "fuel", d2, 3_000L, null, 3_000_000L, 30_000L, 11_000L, isFullTank = true, fuelUnitPriceRialsPerLiter = 100_000L),
            HistoryEntry("e3", vehicle.id, "repair", d2, 4_000L, null, 7_000_000L, null, null),
        )
        val readings = listOf(
            OdometerReadingEntity("r0", vehicle.id, d0, 10_000L, null),
            OdometerReadingEntity("r1", vehicle.id, d1, 10_500L, null),
            OdometerReadingEntity("r2", vehicle.id, d2, 11_000L, null),
        )
        return VehicleStatisticsCalculator.calculate(entries, readings, today, vehicle.id)
    }

    @Test
    fun defaultCostsTabIsSelectedAndTabCallbacksFireAcrossAllFourTabs() {
        val clickedTabs = mutableListOf<DashboardTab>()
        val stats = sampleStatistics()
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                statistics = stats,
            ),
            onSelectTab = { clickedTabs.add(it) },
        )

        compose.onNodeWithTag("dashboardTab:COSTS").assertIsSelected()
        compose.onNodeWithTag("dashboardTab:FILL_UPS").assertIsNotSelected()
        compose.onNodeWithTag("dashboardTab:DISTANCE").assertIsNotSelected()
        compose.onNodeWithTag("dashboardTab:CHARTS").assertIsNotSelected()

        DashboardTab.entries.forEach { tab ->
            compose.onNodeWithTag("dashboardTab:${tab.name}").performClick()
        }
        assertTrue(clickedTabs.containsAll(DashboardTab.entries))
    }

    @Test
    fun fillUpsTabRendersPopulatedStatsAndHandlesUnknownVolumeAndTinyConsumption() {
        val stats = sampleStatistics()
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.FILL_UPS,
                statistics = stats,
            ),
        )

        compose.onNodeWithTag("dashboardTab:FILL_UPS").assertIsSelected()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasText("\u2066۹۰\u2069 لیتر"))
        compose.onNodeWithText("\u2066۹۰\u2069 لیتر").assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasText("\u2066۳\u2069 نوبت سوخت‌گیری"))
        compose.onNodeWithText("\u2066۳\u2069 نوبت سوخت‌گیری").assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasText("\u2066۷٫۰\u2069 لیتر/۱۰۰ کیلومتر"))
        compose.onNodeWithText("\u2066۷٫۰\u2069 لیتر/۱۰۰ کیلومتر").assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasText("۱۰٬۰۰۰ تومان"))
        compose.onAllNodesWithText("۱۰٬۰۰۰ تومان")[0].assertIsDisplayed()

        // Boundary: unknown volume note & < 0.05 L/100km precision text
        val boundaryStats = stats.copy(
            fillUpStats = FillUpStats(
                allTime = FillUpPeriodSummary(count = 2, knownVolumeCount = 1, totalVolumeMl = BigInteger.valueOf(5_000L)),
                thisYear = FillUpPeriodSummary(2, 1, BigInteger.valueOf(5_000L)),
                previousYear = FillUpPeriodSummary(0, 0, BigInteger.ZERO),
                thisMonth = FillUpPeriodSummary(2, 1, BigInteger.valueOf(5_000L)),
                previousMonth = FillUpPeriodSummary(0, 0, BigInteger.ZERO),
                minVolumeMl = 5_000L,
                maxVolumeMl = 5_000L,
                averageConsumptionL100Km = 0.03,
                bestConsumptionL100Km = 0.03,
                worstConsumptionL100Km = 0.03,
                minUnitPriceRialsPerLiter = null,
                maxUnitPriceRialsPerLiter = null,
                latestUnitPriceRialsPerLiter = null,
            ),
        )
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.FILL_UPS,
                statistics = boundaryStats,
            ),
        )
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(
            hasText(context.getString(R.string.stats_fillups_unknown_volume_note, "۱")),
        )
        compose.onNodeWithText(context.getString(R.string.stats_fillups_unknown_volume_note, "۱")).assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(
            hasText(context.getString(R.string.home_consumption_below_display_precision)),
        )
        assertTrue(compose.onAllNodesWithText("NaN").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Infinity").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun costsTabRendersCostPerKmBigIntegerAndInsufficientStateWithoutZeroTomanOrEmDash() {
        val hugeTotal = BigInteger("10000000000000000000") // > Long.MAX_VALUE
        val stats = VehicleStatistics(
            homeFuelSummary = HomeFuelSummary(null, null, null, null, null, null, null, emptyList()),
            monthlyComparison = MonthlyCostComparison(null, null, null, null),
            fillUpStats = sampleStatistics().fillUpStats,
            costStats = CostStats(
                totalRials = hugeTotal,
                ytdRials = hugeTotal,
                previousYearRials = BigInteger.ZERO,
                thisMonthRials = hugeTotal,
                previousMonthRials = BigInteger.ZERO,
                pricedEntryCount = 2,
                unpricedEntryCount = 1,
                lowestBillRials = 1_500_000L,
                highestBillRials = 7_000_000L,
                averageCostPerKmToman = 1_000.0,
                bestCostPerKmToman = 300.0,
                worstCostPerKmToman = 1_700.0,
                dailyAverageRials = BigInteger.valueOf(500_000L),
                monthlyAverageRials = BigInteger.valueOf(5_000_000L),
            ),
            distanceStats = sampleStatistics().distanceStats,
            unassignedEntryCount = 0,
            chartsByTimeframe = StatisticsTimeframe.entries.associateWith {
                sampleStatistics().chartData(it)
            },
        )
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(
                    listOf(MonthlyReport(currentMonth, ReportTotals(2, hugeTotal), emptyMap())),
                    emptyList(),
                ),
                statistics = stats,
            ),
        )
        compose.onNodeWithTag("dashboardTotal").assertTextContains("۱٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰٬۰۰۰ تومان")
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardCostPerKm"))
        compose.onNode(
            hasAnyAncestor(hasTestTag("dashboardCostPerKm")) and
                hasText("\u2066۱٬۰۰۰\u2069 تومان/کیلومتر", substring = true),
        ).assertIsDisplayed()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(
            hasText(context.getString(R.string.stats_unpriced_excluded_note, "۱")),
        )

        // Null averageCostPerKmToman -> insufficient data, NEVER "۰ تومان" or "—"
        val emptyCostStats = stats.copy(costStats = stats.costStats.copy(averageCostPerKmToman = null))
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                statistics = emptyCostStats,
            ),
        )
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardCostPerKm"))
        compose.onNode(
            hasAnyAncestor(hasTestTag("dashboardCostPerKm")) and
                hasText(context.getString(R.string.home_consumption_insufficient), substring = true),
        ).assertIsDisplayed()
        assertTrue(
            compose.onAllNodes(
                (hasTestTag("dashboardCostPerKm") or hasAnyAncestor(hasTestTag("dashboardCostPerKm"))) and
                    hasText("۰ تومان", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun distanceTabRendersPopulatedAndEmptyStatesWithoutCrash() {
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.DISTANCE,
                statistics = sampleStatistics(),
            ),
        )
        compose.onNodeWithText("\u2066۱٬۰۰۰\u2069 کیلومتر").assertIsDisplayed()
        compose.onNodeWithText("\u2066۱۱٬۰۰۰\u2069 کیلومتر").assertIsDisplayed()

        val emptyDistance = sampleStatistics().copy(
            distanceStats = DistanceStats(null, null, null, null, null, null, null, null),
        )
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.DISTANCE,
                statistics = emptyDistance,
            ),
        )
        compose.onNodeWithText(context.getString(R.string.home_consumption_insufficient)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.ledger_no_recorded_mileage)).assertIsDisplayed()
    }

    @Test
    fun chartsTabTimeframesUpdateAndPinnedTabBarWorksAfterScrollingToBottom() {
        val stats = sampleStatistics()
        var currentState by mutableStateOf(
            MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.CHARTS,
                statistics = stats,
            ),
        )
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VehicleLogTheme {
                        MonthlyDashboardScreen(
                            vehicle = vehicle,
                            state = currentState,
                            onSelect = {},
                            onRetry = {},
                            onBack = {},
                            onSelectTab = { currentState = currentState.selectTab(it) },
                            onSelectTimeframe = { currentState = currentState.selectTimeframe(it) },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        StatisticsTimeframe.entries.forEach { timeframe ->
            val tag = "dashboardTimeframe:${timeframe.name}"
            compose.onNodeWithTag(tag).performClick()
            compose.waitForIdle()
            compose.onNodeWithTag(tag).assertIsSelected()
        }

        // Scroll to bottom chart card, then tap COSTS tab directly without scrolling back up
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardPriceChart"))
        compose.onNodeWithTag("dashboardPriceChart").assertIsDisplayed()

        compose.onNodeWithTag("dashboardTab:COSTS").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboardTab:COSTS").assertIsSelected()
        compose.onNodeWithTag("dashboardTotal").assertIsDisplayed()
    }

    @Test
    fun loadingAndErrorStatesExposePoliteLiveRegionAndRetryAction() {
        renderDashboard(
            state = MonthlyDashboardState(currentMonth = currentMonth, report = null, statistics = null),
        )
        compose.onNodeWithText(context.getString(R.string.dashboard_loading))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))

        var retried = false
        renderDashboard(
            state = MonthlyDashboardState(currentMonth = currentMonth, failed = true),
            onRetry = { retried = true },
        )
        compose.onNodeWithText(context.getString(R.string.dashboard_failed))
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        val retryBtn = compose.onNodeWithText(context.getString(R.string.vehicle_retry))
        val bounds = retryBtn.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        retryBtn.performClick()
        assertTrue(retried)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun compactWidthAndLargeFontScaleMaintain48dpTargetsAndZeroEmDashesInLightAndDark() {
        val stats = sampleStatistics()
        for (darkTheme in listOf(false, true)) {
            renderDashboard(
                state = MonthlyDashboardState(
                    currentMonth = currentMonth,
                    report = VehicleMonthlyReport(
                        listOf(MonthlyReport(currentMonth, ReportTotals(2, BigInteger.valueOf(10_000_000L)), emptyMap())),
                        emptyList(),
                    ),
                    selectedTab = DashboardTab.COSTS,
                    statistics = stats,
                ),
                darkTheme = darkTheme,
                fontScale = 1.5f,
            )

            assertMinTarget("dashboardBackButton")
            DashboardTab.entries.forEach { assertMinTarget("dashboardTab:${it.name}") }
            compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardMonth"))
            assertMinTarget("dashboardMonth")

            renderDashboard(
                state = MonthlyDashboardState(
                    currentMonth = currentMonth,
                    report = VehicleMonthlyReport(emptyList(), emptyList()),
                    selectedTab = DashboardTab.CHARTS,
                    statistics = stats,
                ),
                darkTheme = darkTheme,
                fontScale = 1.5f,
            )
            StatisticsTimeframe.entries.forEach { tf ->
                compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardTimeframe:${tf.name}"))
                assertMinTarget("dashboardTimeframe:${tf.name}")
            }
            assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(compose.onAllNodesWithText("NaN", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(compose.onAllNodesWithText("Infinity", substring = true).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun statsStringsContainZeroEmDashesAndResolveNonBlankPersianCopy() {
        val statsFields = R.string::class.java.fields.filter { it.name.startsWith("stats_") }
        assertTrue("Expected stats_* string resources", statsFields.size >= 35)
        for (field in statsFields) {
            val resId = field.getInt(null)
            val text = context.getString(resId)
            assertTrue("${field.name} must not be blank", text.isNotBlank())
            assertFalse("${field.name} must not contain em-dash", text.contains('—'))
        }
    }

    @Test
    fun dashboardExportShortcutAndSpendingChartTableToggleWorkCleanly() {
        var exportOpened = false
        val stats = sampleStatistics()
        renderDashboard(
            state = MonthlyDashboardState(
                currentMonth = currentMonth,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
                selectedTab = DashboardTab.CHARTS,
                statistics = stats,
            ),
            onOpenExport = { exportOpened = true },
        )

        assertMinTarget("dashboardOpenExport")
        compose.onNodeWithTag("dashboardOpenExport").performClick()
        assertTrue("Expected dashboardOpenExport to invoke onOpenExport", exportOpened)

        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("spendingViewTable"))
        assertMinTarget("spendingViewChart")
        assertMinTarget("spendingViewTable")
        compose.onNodeWithTag("spendingViewChart").assertIsSelected()
        compose.onNodeWithTag("spendingViewTable").assertIsNotSelected().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("spendingViewTable").assertIsSelected()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("spendingTable"))
        compose.onNodeWithTag("spendingTable").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("—", substring = true).fetchSemanticsNodes().isEmpty())

        compose.onNodeWithTag("spendingViewChart").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("spendingViewChart").assertIsSelected()
        assertTrue(compose.onAllNodesWithTag("spendingTable").fetchSemanticsNodes().isEmpty())
    }

    private fun assertMinTarget(tag: String) {
        val bounds = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        assertTrue("Expected $tag width >= 48.dp", bounds.right - bounds.left >= 48.dp)
        assertTrue("Expected $tag height >= 48.dp", bounds.bottom - bounds.top >= 48.dp)
    }
}
