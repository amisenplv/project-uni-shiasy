package org.unishiasy.vehiclelog.ui.ledger

import java.time.Clock
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.ChartSeriesData
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.domain.VehicleStatistics
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal enum class DashboardTab {
    FILL_UPS,
    COSTS,
    DISTANCE,
    CHARTS,
}

internal data class MonthlyDashboardState(
    val currentMonth: JalaliMonth?,
    val selectedMonth: JalaliMonth? = currentMonth,
    val report: VehicleMonthlyReport? = null,
    val failed: Boolean = false,
    val selectedTab: DashboardTab = DashboardTab.COSTS,
    val selectedTimeframe: StatisticsTimeframe = StatisticsTimeframe.ALL_TIME,
    val statistics: VehicleStatistics? = null,
) {
    val availableMonths: List<JalaliMonth>
        get() = (listOfNotNull(currentMonth, selectedMonth) + report?.months.orEmpty().map { it.month })
            .distinct()
            .sortedWith(compareByDescending<JalaliMonth> { it.year }.thenByDescending { it.month })

    val selectedReport get() = report?.months?.firstOrNull { it.month == selectedMonth }

    val activeCharts: ChartSeriesData?
        get() = statistics?.chartData(selectedTimeframe)

    fun select(month: JalaliMonth): MonthlyDashboardState =
        if (month in availableMonths) copy(selectedMonth = month) else this

    fun selectTab(tab: DashboardTab): MonthlyDashboardState =
        if (tab == selectedTab) this else copy(selectedTab = tab)

    fun selectTimeframe(timeframe: StatisticsTimeframe): MonthlyDashboardState =
        if (timeframe == selectedTimeframe) this else copy(selectedTimeframe = timeframe)

    companion object {
        fun open(
            clock: Clock,
            initialTab: DashboardTab = DashboardTab.COSTS,
            initialTimeframe: StatisticsTimeframe = StatisticsTimeframe.ALL_TIME,
            calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        ): MonthlyDashboardState =
            MonthlyDashboardState(
                currentMonth = AppCalendar.monthOf(JalaliDates.captureDefaultDate(clock), calendarSystem)?.toJalaliMonth(),
                selectedTab = initialTab,
                selectedTimeframe = initialTimeframe,
            )
    }
}

internal fun orderedReportCategories(keys: Set<String>): List<String> {
    val knownOrder = EntryCategory.entries.map { it.key }
    return knownOrder.filter { it in keys } + (keys - knownOrder.toSet()).sorted()
}
