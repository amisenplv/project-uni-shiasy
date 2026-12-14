package org.unishiasy.vehiclelog.ui.ledger

import java.math.BigInteger
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.unishiasy.vehiclelog.data.MonthlyReport
import org.unishiasy.vehiclelog.data.ReportTotals
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator

class MonthlyDashboardStateTest {
    private val current = JalaliMonth(1405, 1)
    private val previous = JalaliMonth(1404, 12)
    private val older = JalaliMonth(1404, 11)

    @Test
    fun defaultUsesTehranBoundaryAndKeepsEmptyCurrentMonthSelectable() {
        val newYork = ZoneId.of("America/New_York")
        val before = Clock.fixed(Instant.parse("2026-03-20T20:29:59Z"), newYork)
        val after = Clock.fixed(Instant.parse("2026-03-20T20:30:00Z"), newYork)
        assertEquals(previous, MonthlyDashboardState.open(before).selectedMonth)

        val state = MonthlyDashboardState.open(after).copy(report = report(previous, older))
        assertEquals(current, state.selectedMonth)
        assertNull(state.selectedReport)
        assertEquals(listOf(current, previous, older), state.availableMonths)
        assertEquals("فروردین ۱۴۰۵", JalaliDates.formatMonth(current))
    }

    @Test
    fun selectedMonthSurvivesRefreshEvenIfItsLastEntryIsRemoved() {
        val selected = MonthlyDashboardState(current, report = report(previous, older)).select(previous)
        assertEquals(previous, selected.selectedReport?.month)
        val refreshed = selected.copy(report = report(older))
        assertEquals(previous, refreshed.selectedMonth)
        assertNull(refreshed.selectedReport)
        assertEquals(listOf(current, previous, older), refreshed.availableMonths)
        assertEquals(refreshed, refreshed.select(JalaliMonth(1400, 1)))
        assertEquals(listOf(current, older), refreshed.select(current).availableMonths)
    }

    @Test
    fun unsupportedCurrentDateDoesNotSubstituteAnOlderReportMonth() {
        val clock = Clock.fixed(Instant.parse("2120-03-21T12:00:00Z"), ZoneId.of("UTC"))
        val state = MonthlyDashboardState.open(clock).copy(report = report(previous))
        assertNull(state.selectedMonth)
        assertEquals(listOf(previous), state.availableMonths)
        assertEquals(previous, state.select(previous).selectedReport?.month)
    }

    @Test
    fun presentsKnownCategoriesInLedgerOrderAndKeepsAnyUnknownSubtotal() {
        assertEquals(
            listOf("fuel", "oil_change", "repair", "insurance", "wash", "parts", "other", "unknown"),
            orderedReportCategories(setOf("other", "parts", "wash", "unknown", "insurance", "repair", "oil_change", "fuel")),
        )
    }

    @Test
    fun zeroEntryMonthHasNullSelectedReportAndKeepsZeroAvailable() {
        val state = MonthlyDashboardState(
            currentMonth = current,
            report = VehicleMonthlyReport(emptyList(), emptyList()),
        )
        assertEquals(current, state.selectedMonth)
        assertNull(state.selectedReport)
        assertEquals(listOf(current), state.availableMonths)
    }

    @Test
    fun unpricedOnlyMonthKeepsZeroTotalWithAllEntriesUnpriced() {
        val unpricedOnly = MonthlyReport(
            month = current,
            totals = ReportTotals(entryCount = 2, totalRials = BigInteger.ZERO, unpricedEntryCount = 2),
            categories = mapOf("repair" to ReportTotals(entryCount = 2, totalRials = BigInteger.ZERO, unpricedEntryCount = 2)),
        )
        val state = MonthlyDashboardState(
            currentMonth = current,
            report = VehicleMonthlyReport(listOf(unpricedOnly), emptyList()),
        )
        val totals = state.selectedReport?.totals
        assertEquals(2, totals?.entryCount)
        assertEquals(2, totals?.unpricedEntryCount)
        assertEquals(BigInteger.ZERO, totals?.totalRials)
    }

    @Test
    fun mixedMonthSeparatesPricedAndUnpricedCountsInTotalsAndCategories() {
        val mixed = MonthlyReport(
            month = current,
            totals = ReportTotals(entryCount = 3, totalRials = BigInteger.valueOf(500_000L), unpricedEntryCount = 1),
            categories = mapOf(
                "fuel" to ReportTotals(entryCount = 2, totalRials = BigInteger.valueOf(500_000L), unpricedEntryCount = 0),
                "repair" to ReportTotals(entryCount = 1, totalRials = BigInteger.ZERO, unpricedEntryCount = 1),
            ),
        )
        val state = MonthlyDashboardState(
            currentMonth = current,
            report = VehicleMonthlyReport(listOf(mixed), emptyList()),
        )
        val selected = state.selectedReport!!
        assertEquals(3, selected.totals.entryCount)
        assertEquals(1, selected.totals.unpricedEntryCount)
        assertEquals(2, selected.totals.entryCount - selected.totals.unpricedEntryCount)
        assertEquals(BigInteger.valueOf(500_000L), selected.totals.totalRials)
        assertEquals(0, selected.categories.getValue("fuel").unpricedEntryCount)
        assertEquals(1, selected.categories.getValue("repair").unpricedEntryCount)
    }

    @Test
    fun defaultsToCostsTabAndAllTimeTimeframeAndSwitchesCleanly() {
        val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneId.of("UTC"))
        val state = MonthlyDashboardState.open(clock)
        assertEquals(DashboardTab.COSTS, state.selectedTab)
        assertEquals(StatisticsTimeframe.ALL_TIME, state.selectedTimeframe)
        assertNull(state.activeCharts)

        assertSame(state, state.selectTab(DashboardTab.COSTS))
        assertSame(state, state.selectTimeframe(StatisticsTimeframe.ALL_TIME))

        val chartsState = state.selectTab(DashboardTab.CHARTS).selectTimeframe(StatisticsTimeframe.LAST_6_MONTHS)
        assertEquals(DashboardTab.CHARTS, chartsState.selectedTab)
        assertEquals(StatisticsTimeframe.LAST_6_MONTHS, chartsState.selectedTimeframe)

        val stats = VehicleStatisticsCalculator.calculate(
            entries = emptyList(),
            readings = emptyList(),
            today = JalaliDates.captureDefaultDate(clock),
        )
        val populated = MonthlyDashboardState.open(
            clock = clock,
            initialTab = DashboardTab.CHARTS,
            initialTimeframe = StatisticsTimeframe.THIS_YEAR,
        ).copy(statistics = stats)
        assertEquals(DashboardTab.CHARTS, populated.selectedTab)
        assertEquals(StatisticsTimeframe.THIS_YEAR, populated.activeCharts?.timeframe)
        assertEquals(
            StatisticsTimeframe.PREVIOUS_YEAR,
            populated.selectTimeframe(StatisticsTimeframe.PREVIOUS_YEAR).activeCharts?.timeframe,
        )
    }

    private fun report(vararg months: JalaliMonth) = VehicleMonthlyReport(
        months.map { MonthlyReport(it, ReportTotals(1, BigInteger.ONE), emptyMap()) },
        emptyList(),
    )
}
