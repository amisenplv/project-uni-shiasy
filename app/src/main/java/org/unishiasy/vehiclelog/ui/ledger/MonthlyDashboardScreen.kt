package org.unishiasy.vehiclelog.ui.ledger

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
import org.unishiasy.vehiclelog.ui.components.SkeletonCard
import org.unishiasy.vehiclelog.ui.components.categoryBadgeColors
import org.unishiasy.vehiclelog.ui.components.categoryIconRes
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import org.unishiasy.vehiclelog.domain.MonthlySpendingBar
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.ReportDateIssue
import org.unishiasy.vehiclelog.data.UnassignedReportEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.CalendarMonth
import org.unishiasy.vehiclelog.domain.CostStats
import org.unishiasy.vehiclelog.domain.DistanceStats
import org.unishiasy.vehiclelog.domain.FillUpPeriodSummary
import org.unishiasy.vehiclelog.domain.FillUpStats
import org.unishiasy.vehiclelog.domain.IncomeSourceBreakdown
import org.unishiasy.vehiclelog.domain.IncomeStats
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.components.ConsumptionTrendChart
import org.unishiasy.vehiclelog.ui.components.FuelPriceTrendChart
import org.unishiasy.vehiclelog.ui.components.LedgerFilterChip
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.MonthlyIncomeVsExpenseChart
import org.unishiasy.vehiclelog.ui.components.MonthlySpendingStackedBarChart
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

private val DASHBOARD_TAB_ORDER = listOf(
    DashboardTab.COSTS,
    DashboardTab.FILL_UPS,
    DashboardTab.DISTANCE,
    DashboardTab.CHARTS,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonthlyDashboardScreen(
    vehicle: VehicleEntity,
    state: MonthlyDashboardState,
    onSelect: (JalaliMonth) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectTab: (DashboardTab) -> Unit = {},
    onSelectTimeframe: (StatisticsTimeframe) -> Unit = {},
    onOpenExport: (() -> Unit)? = null,
    onAddEntry: (() -> Unit)? = null,
) {
    val report = state.report
    val statistics = state.statistics
    val monthReport = state.selectedReport
    val categories = monthReport?.categories.orEmpty()
    val semanticColors = LocalVehicleLogSemanticColors.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.stats_screen_title),
                subtitleVehicle = vehicle,
                subtitleModifier = Modifier.testTag("dashboardVehicle"),
                onBack = onBack,
                backLabel = stringResource(R.string.dashboard_back),
                backModifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("dashboardBackButton"),
                actions = {
                    if (onOpenExport != null) {
                        FilledTonalButton(
                            onClick = onOpenExport,
                            shape = VehicleLogShapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .heightIn(min = 48.dp)
                                .testTag("dashboardOpenExport"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_export),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.dashboard_export_pdf_short),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues),
        ) {
            if (!state.failed && (report != null || statistics != null)) {
                DashboardTabBar(
                    selectedTab = state.selectedTab,
                    onSelectTab = onSelectTab,
                )
            }

            val tabStateHolder = rememberSaveableStateHolder()
            Crossfade(
                targetState = state.selectedTab,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                label = "dashboardTabCrossfade",
            ) { activeTab ->
                tabStateHolder.SaveableStateProvider(activeTab.name) {
                val tabListState = rememberLazyListState()
                LazyColumn(
                    state = tabListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .testTag("monthlyDashboard"),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                when {
                    state.failed -> item(key = "dashboard_failed") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.dashboard_failed),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = MaterialTheme.colorScheme.error,
                            )
                            OutlinedButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.vehicle_retry))
                            }
                        }
                    }

                    report == null && statistics == null -> item(key = "dashboard_loading") {
                        DashboardLoadingPlaceholder()
                    }

                    activeTab == DashboardTab.COSTS -> {
                        if (report != null) {
                            item(key = "costs_month_selector") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.currentMonth == null) {
                                        Text(stringResource(R.string.dashboard_current_unsupported))
                                    }
                                    if (state.availableMonths.isNotEmpty()) {
                                        MonthSelector(state, onSelect)
                                    }
                                }
                            }
                            if (state.selectedMonth != null) {
                                item(key = "costs_month_hero") {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            val totals = monthReport?.totals
                                            val entryCount = totals?.entryCount ?: 0
                                            val unpricedCount = totals?.unpricedEntryCount ?: 0
                                            val pricedCount = (entryCount - unpricedCount).coerceAtLeast(0)
                                            val heroLanguage = LocalAppLanguage.current
                                            val heroCalendar = LocalCalendarSystem.current
                                            val selectedMonthLabel = AppCalendar.formatMonth(
                                                CalendarMonth(state.selectedMonth.year, state.selectedMonth.month),
                                                heroCalendar,
                                                heroLanguage,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.dashboard_total_label),
                                                    modifier = Modifier.semantics { heading() },
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                Surface(
                                                    shape = VehicleLogShapes.small,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                                    modifier = Modifier.testTag("dashboardMonthScopeBadge"),
                                                ) {
                                                    Text(
                                                        text = selectedMonthLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = tomanLabel(totals?.totalRials ?: BigInteger.ZERO),
                                                modifier = Modifier.testTag("dashboardTotal"),
                                                style = MaterialTheme.typography.displayMedium,
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                                            val language = LocalAppLanguage.current
                                            Text(
                                                text = stringResource(R.string.dashboard_entry_count, AppFormatters.formatDigits(entryCount, language)),
                                                modifier = Modifier.testTag("dashboardEntryCount"),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            Text(
                                                text = stringResource(R.string.dashboard_priced_count, AppFormatters.formatDigits(pricedCount, language)),
                                                modifier = Modifier.testTag("dashboardPricedCount"),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            Text(
                                                text = stringResource(R.string.dashboard_unpriced_count, AppFormatters.formatDigits(unpricedCount, language)),
                                                modifier = Modifier.testTag("dashboardUnpricedCount"),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            when {
                                                entryCount > 0 && pricedCount == 0 -> Text(
                                                    text = stringResource(R.string.dashboard_unpriced_only_note),
                                                    modifier = Modifier.testTag("dashboardSpendingNote"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )

                                                pricedCount > 0 && unpricedCount > 0 -> Text(
                                                    text = stringResource(
                                                        R.string.dashboard_mixed_amounts_note,
                                                        AppFormatters.formatDigits(pricedCount, language),
                                                        AppFormatters.formatDigits(unpricedCount, language),
                                                    ),
                                                    modifier = Modifier.testTag("dashboardSpendingNote"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (monthReport == null) {
                                    item(key = "costs_month_empty") {
                                        org.unishiasy.vehiclelog.ui.components.EmptyStateCard(
                                            iconRes = R.drawable.ic_chart,
                                            message = stringResource(R.string.dashboard_empty),
                                            actionLabel = onAddEntry?.let { stringResource(R.string.empty_cta_log_first_entry) },
                                            actionTestTag = "dashboardEmptyAddEntry",
                                            onAction = onAddEntry,
                                            modifier = Modifier.testTag("dashboardEmptyCard"),
                                        )
                                    }
                                }
                            }
                        }

                        if (statistics != null) {
                            val costStats = statistics.costStats
                            item(key = "costs_all_time_scope_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .testTag("dashboardAllTimeScopeBadge"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.dashboard_scope_all_time_heading),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Surface(
                                        shape = VehicleLogShapes.small,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.stats_period_all_time),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                            item(key = "costs_summary_grid") {
                                DashboardGeneralSummaryGrid(
                                    costStats = costStats,
                                    distanceStats = statistics.distanceStats,
                                    fillUpStats = statistics.fillUpStats,
                                    incomeStats = statistics.incomeStats,
                                )
                            }
                            item(key = "costs_per_km") {
                                CostPerKmCard(costStats = costStats)
                            }
                            item(key = "costs_periods") {
                                CostPeriodsCard(costStats = costStats)
                            }
                            item(key = "costs_ownership") {
                                CostOfOwnershipCard(costStats = costStats)
                            }
                            if (statistics.incomeStats.totalIncomeRials > BigInteger.ZERO) {
                                item(key = "costs_income_efficiency") {
                                    IncomeEfficiencyCard(incomeStats = statistics.incomeStats)
                                }
                                if (statistics.incomeStats.sourceBreakdown.isNotEmpty()) {
                                    item(key = "costs_income_sources") {
                                        IncomeSourcesCard(sourceBreakdown = statistics.incomeStats.sourceBreakdown)
                                    }
                                }
                            }
                            item(key = "costs_bills_averages") {
                                CostBillsAndAveragesCard(costStats = costStats)
                            }
                        }

                        if (categories.isNotEmpty()) {
                            item(key = "costs_categories_heading") {
                                Text(
                                    text = stringResource(R.string.dashboard_categories),
                                    modifier = Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            val totalMonthRials = monthReport?.totals?.totalRials ?: BigInteger.ZERO
                            items(
                                items = orderedReportCategories(categories.keys),
                                key = { "category:$it" },
                            ) { key ->
                                val totals = categories.getValue(key)
                                val fraction = if (totalMonthRials > BigInteger.ZERO) {
                                    (totals.totalRials.toFloat() / totalMonthRials.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                val iconRes = categoryIconRes(key)
                                val (badgeBg, badgeTint) = categoryBadgeColors(key)

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = VehicleLogShapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, semanticColors.rule),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(badgeBg),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        painter = painterResource(iconRes),
                                                        contentDescription = null,
                                                        tint = badgeTint,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                Text(
                                                    text = categoryLabel(key),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            Text(
                                                text = tomanLabel(totals.totalRials),
                                                modifier = Modifier.testTag("dashboardCategory:$key"),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                ),
                                            )
                                        }
                                        val categoryPriced = (totals.entryCount - totals.unpricedEntryCount).coerceAtLeast(0)
                                        val language = LocalAppLanguage.current
                                        val categoryUnpriced = totals.unpricedEntryCount
                                        val categoryCountText = when {
                                            categoryPriced == 0 && categoryUnpriced > 0 -> stringResource(
                                                R.string.dashboard_category_unpriced_only,
                                                AppFormatters.formatDigits(categoryUnpriced, language),
                                            )

                                            categoryPriced > 0 && categoryUnpriced > 0 -> stringResource(
                                                R.string.dashboard_category_mixed,
                                                AppFormatters.formatDigits(categoryPriced, language),
                                                AppFormatters.formatDigits(categoryUnpriced, language),
                                            )

                                            else -> stringResource(
                                                R.string.dashboard_category_priced_only,
                                                AppFormatters.formatDigits(categoryPriced, language),
                                            )
                                        }
                                        Text(
                                            text = categoryCountText,
                                            modifier = Modifier.testTag("dashboardCategoryCounts:$key"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (fraction > 0f) {
                                            LinearProgressIndicator(
                                                progress = { fraction },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = semanticColors.chartColor(key),
                                                trackColor = semanticColors.wash,
                                                strokeCap = StrokeCap.Round,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (report != null && report.unassignedEntries.isNotEmpty()) {
                            item(key = "costs_unassigned_heading") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.dashboard_unassigned),
                                        modifier = Modifier.semantics { heading() },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = stringResource(R.string.dashboard_unassigned_explanation),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(
                                items = report.unassignedEntries,
                                key = { "unassigned:${it.entry.id}" },
                            ) { unassigned ->
                                UnassignedRow(unassigned)
                            }
                        }
                    }

                    activeTab == DashboardTab.FILL_UPS -> {
                        if (statistics == null) {
                            item(key = "fillups_loading") {
                                DashboardLoadingPlaceholder()
                            }
                        } else {
                            val fillUpStats = statistics.fillUpStats
                            item(key = "fillups_hero") {
                                FillUpsHeroCard(fillUpStats = fillUpStats)
                            }
                            item(key = "fillups_consumption") {
                                FillUpsConsumptionCard(fillUpStats = fillUpStats)
                            }
                            item(key = "fillups_periods") {
                                FillUpsPeriodsCard(fillUpStats = fillUpStats)
                            }
                            item(key = "fillups_extremes") {
                                FillUpsExtremesCard(fillUpStats = fillUpStats)
                            }
                        }
                    }

                    activeTab == DashboardTab.DISTANCE -> {
                        if (statistics == null) {
                            item(key = "distance_loading") {
                                DashboardLoadingPlaceholder()
                            }
                        } else {
                            val distanceStats = statistics.distanceStats
                            item(key = "distance_hero") {
                                DistanceHeroCard(distanceStats = distanceStats)
                            }
                            item(key = "distance_periods") {
                                DistancePeriodsCard(distanceStats = distanceStats)
                            }
                            item(key = "distance_averages") {
                                DistanceAveragesCard(distanceStats = distanceStats)
                            }
                        }
                    }

                    activeTab == DashboardTab.CHARTS -> {
                        item(key = "charts_timeframes") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.stats_timeframe_label),
                                    modifier = Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (timeframe in StatisticsTimeframe.entries) {
                                        LedgerFilterChip(
                                            selected = state.selectedTimeframe == timeframe,
                                            onClick = { onSelectTimeframe(timeframe) },
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("dashboardTimeframe:${timeframe.name}"),
                                            shape = VehicleLogShapes.medium,
                                            label = { Text(timeframeLabel(timeframe)) },
                                        )
                                    }
                                }
                            }
                        }

                        if (statistics == null) {
                            item(key = "charts_loading") {
                                DashboardLoadingPlaceholder()
                            }
                        } else {
                            val chartData = state.activeCharts ?: statistics.chartData(state.selectedTimeframe)
                            if (statistics.incomeStats.totalIncomeRials > BigInteger.ZERO &&
                                statistics.incomeStats.monthlyIncomeExpenseBars.isNotEmpty()
                            ) {
                                item(key = "charts_income_vs_expense") {
                                    OutlinedCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("dashboardIncomeExpenseChart"),
                                        shape = VehicleLogShapes.medium,
                                        border = BorderStroke(1.dp, semanticColors.rule),
                                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.stats_chart_income_vs_expense_title),
                                                modifier = Modifier.semantics { heading() },
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            MonthlyIncomeVsExpenseChart(
                                                bars = statistics.incomeStats.monthlyIncomeExpenseBars,
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "charts_consumption") {
                                OutlinedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboardConsumptionChart"),
                                    shape = VehicleLogShapes.medium,
                                    border = BorderStroke(1.dp, semanticColors.rule),
                                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.stats_chart_consumption_title),
                                            modifier = Modifier.semantics { heading() },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        ConsumptionTrendChart(
                                            points = chartData.consumptionPoints,
                                            averageL100Km = chartData.averageConsumptionL100Km,
                                        )
                                    }
                                }
                            }
                            item(key = "charts_spending") {
                                var showSpendingTable by rememberSaveable { mutableStateOf(false) }
                                OutlinedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboardSpendingChart"),
                                    shape = VehicleLogShapes.medium,
                                    border = BorderStroke(1.dp, semanticColors.rule),
                                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            itemVerticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.stats_chart_spending_title),
                                                modifier = Modifier.semantics { heading() },
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            SpendingViewToggle(
                                                showTable = showSpendingTable,
                                                onToggle = { showSpendingTable = it },
                                            )
                                        }
                                        if (showSpendingTable) {
                                            MonthlySpendingTable(bars = chartData.monthlySpendingBars)
                                        } else {
                                            MonthlySpendingStackedBarChart(
                                                bars = chartData.monthlySpendingBars,
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "charts_price") {
                                OutlinedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboardPriceChart"),
                                    shape = VehicleLogShapes.medium,
                                    border = BorderStroke(1.dp, semanticColors.rule),
                                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.stats_chart_price_title),
                                            modifier = Modifier.semantics { heading() },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        FuelPriceTrendChart(
                                            points = chartData.fuelPricePoints,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

@Composable
private fun SpendingViewToggle(
    showTable: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val haptics = rememberFarmoonHaptics()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                false to (R.string.dashboard_view_chart to "spendingViewChart"),
                true to (R.string.dashboard_view_table to "spendingViewTable"),
            ).forEach { (isTable, labelAndTag) ->
                val (labelRes, tag) = labelAndTag
                val active = showTable == isTable
                Surface(
                    selected = active,
                    onClick = {
                        haptics.tick()
                        onToggle(isTable)
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag(tag),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlySpendingTable(bars: List<MonthlySpendingBar>) {
    val language = LocalAppLanguage.current
    val nonZeroBars = remember(bars) {
        bars.filter { it.fuelRials > BigInteger.ZERO || it.otherRials > BigInteger.ZERO }
    }
    if (nonZeroBars.isEmpty()) {
        Text(
            text = stringResource(R.string.dashboard_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp).testTag("spendingTableEmpty"),
        )
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().testTag("spendingTable"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.dashboard_table_month),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.2f),
            )
            Text(
                text = stringResource(R.string.home_cost_fuel_label),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_cost_other_label),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_cost_total_label),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        nonZeroBars.asReversed().forEachIndexed { idx, bar ->
            if (idx > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
            val total = bar.fuelRials.coerceAtLeast(BigInteger.ZERO) + bar.otherRials.coerceAtLeast(BigInteger.ZERO)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bar.monthLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.2f),
                )
                Text(
                    text = Money.formatTomanTotal(bar.fuelRials.coerceAtLeast(BigInteger.ZERO), language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Money.formatTomanTotal(bar.otherRials.coerceAtLeast(BigInteger.ZERO), language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Money.formatTomanTotal(total, language),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DashboardLoadingPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardLoadingSkeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.dashboard_loading),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SkeletonCard(lineCount = 3)
        SkeletonCard(lineCount = 2)
        SkeletonCard(lineCount = 2)
    }
}

@Composable
private fun DashboardTabBar(
    selectedTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val haptics = rememberFarmoonHaptics()
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                val useTwoByTwoGrid = maxWidth < 280.dp || LocalDensity.current.fontScale >= 1.35f
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboardTabBar"),
                    shape = if (useTwoByTwoGrid) RoundedCornerShape(20.dp) else RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    if (useTwoByTwoGrid) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DASHBOARD_TAB_ORDER.chunked(2).forEach { rowTabs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    rowTabs.forEach { tab ->
                                        DashboardSegmentPill(
                                            tab = tab,
                                            isSelected = tab == selectedTab,
                                            onClick = {
                                                haptics.tick()
                                                onSelectTab(tab)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DASHBOARD_TAB_ORDER.forEach { tab ->
                                DashboardSegmentPill(
                                    tab = tab,
                                    isSelected = tab == selectedTab,
                                    onClick = {
                                        haptics.tick()
                                        onSelectTab(tab)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = semanticColors.rule)
        }
    }
}

@Composable
private fun DashboardSegmentPill(
    tab: DashboardTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
        label = "dashboardTabPillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
        label = "dashboardTabPillFg",
    )
    Surface(
        selected = isSelected,
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { role = Role.Tab }
            .testTag("dashboardTab:${tab.name}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tabLabel(tab),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardGeneralSummaryGrid(
    costStats: CostStats,
    distanceStats: DistanceStats,
    fillUpStats: FillUpStats,
    incomeStats: IncomeStats,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val fontScale = LocalDensity.current.fontScale
    val hasIncome = incomeStats.totalIncomeRials > BigInteger.ZERO
    val notRecorded = stringResource(R.string.stats_not_recorded)
    val insufficientData = stringResource(R.string.stats_insufficient_data)

    @Composable
    fun approxToman(rials: BigInteger): String {
        val compact = org.unishiasy.vehiclelog.ui.components.formatCompactTomanFromRials(rials, language)
        return stringResource(R.string.dashboard_toman, "≈$compact")
    }

    val distTotalText = distanceStats.totalTrackedDistanceKm?.let {
        stringResource(R.string.ledger_kilometers, it.toLocaleGroupedDigits(language))
    } ?: notRecorded
    val distDailyText = distanceStats.dailyAverageKm
        ?.takeIf { it.isFinite() && it in 1.0..500.0 }
        ?.let { v ->
            val roundedKm = kotlin.math.round(v).toLong()
            "≈${stringResource(R.string.ledger_kilometers, roundedKm.toLocaleGroupedDigits(language))}"
        } ?: insufficientData
    val costTotalText = tomanLabel(costStats.totalRials)
    val costDailyText = if (costStats.pricedEntryCount >= 2 && costStats.dailyAverageRials != null && costStats.dailyAverageRials > BigInteger.ZERO) {
        approxToman(costStats.dailyAverageRials)
    } else {
        insufficientData
    }
    val costPerKmText = costStats.averageCostPerKmToman?.let { formatTomanPerKm(it) } ?: notRecorded

    val card1: @Composable (Modifier) -> Unit
    val card2: @Composable (Modifier) -> Unit
    val card3: @Composable (Modifier) -> Unit
    val card4: @Composable (Modifier) -> Unit

    if (hasIncome) {
        val netRials = incomeStats.totalIncomeRials - costStats.totalRials
        val netAbsNum = Money.formatTomanTotal(netRials.abs(), language)
        val minus = if (language == AppLanguage.PERSIAN) "−" else "-"
        val netSign = if (netRials >= BigInteger.ZERO) "+" else minus
        val netText = stringResource(R.string.dashboard_toman, "\u2066$netSign$netAbsNum\u2069")
        val netColor = if (netRials >= BigInteger.ZERO) semanticColors.onSuccess else semanticColors.onDanger
        val netPerKmText = incomeStats.netPerKmToman?.takeIf { it.isFinite() }?.let { v ->
            val absStr = formatTomanPerKm(kotlin.math.abs(v)) ?: notRecorded
            val sign = if (v >= 0.0) "+" else minus
            "\u2066$sign$absStr\u2069"
        } ?: notRecorded
        val incomeTotalText = stringResource(
            R.string.dashboard_toman,
            "\u2066+${Money.formatTomanTotal(incomeStats.totalIncomeRials, language)}\u2069",
        )
        val incomeDayText = if (incomeStats.workingDayCount >= 2 && incomeStats.averagePerWorkingDayRials != null && incomeStats.averagePerWorkingDayRials > BigInteger.ZERO) {
            approxToman(incomeStats.averagePerWorkingDayRials)
        } else {
            insufficientData
        }

        card1 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_balance),
                primaryValue = netText,
                primaryColor = netColor,
                subLabel = stringResource(R.string.stats_summary_by_km),
                subValue = netPerKmText,
                modifier = mod,
            )
        }
        card2 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_distance),
                primaryValue = distTotalText,
                primaryColor = MaterialTheme.colorScheme.onSurface,
                subLabel = stringResource(R.string.stats_summary_by_day),
                subValue = distDailyText,
                modifier = mod,
            )
        }
        card3 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_cost),
                primaryValue = costTotalText,
                primaryColor = semanticColors.onDanger,
                subLabel = stringResource(R.string.stats_summary_by_day),
                subValue = costDailyText,
                modifier = mod,
            )
        }
        card4 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_income),
                primaryValue = incomeTotalText,
                primaryColor = semanticColors.onSuccess,
                subLabel = stringResource(R.string.stats_summary_by_day),
                subValue = incomeDayText,
                modifier = mod,
            )
        }
    } else {
        val avgConsText = fillUpStats.averageConsumptionL100Km?.takeIf { it.isFinite() && it >= 0.0 }?.let { v ->
            val s = java.math.BigDecimal.valueOf(v).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
            val formatted = if (language == AppLanguage.PERSIAN) AppFormatters.formatDigits(s.replace('.', '٫'), language) else s
            stringResource(R.string.stats_consumption_l100_value, formatted)
        } ?: notRecorded
        card1 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_cost),
                primaryValue = costTotalText,
                primaryColor = MaterialTheme.colorScheme.primary,
                subLabel = stringResource(R.string.stats_summary_by_day),
                subValue = costDailyText,
                modifier = mod,
            )
        }
        card2 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_summary_distance),
                primaryValue = distTotalText,
                primaryColor = MaterialTheme.colorScheme.onSurface,
                subLabel = stringResource(R.string.stats_summary_by_day),
                subValue = distDailyText,
                modifier = mod,
            )
        }
        card3 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_cost_per_km_title),
                primaryValue = costPerKmText,
                primaryColor = MaterialTheme.colorScheme.onSurface,
                subLabel = stringResource(R.string.stats_period_this_month),
                subValue = tomanLabel(costStats.thisMonthRials),
                modifier = mod,
            )
        }
        card4 = { mod ->
            SummaryKpiTile(
                title = stringResource(R.string.stats_avg_consumption),
                primaryValue = avgConsText,
                primaryColor = MaterialTheme.colorScheme.primary,
                subLabel = stringResource(R.string.stats_period_all_time),
                subValue = formatFillUpPeriod(fillUpStats.allTime),
                modifier = mod,
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().testTag("dashboardSummaryGrid")) {
        val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
        if (stackVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                card1(Modifier.fillMaxWidth())
                card2(Modifier.fillMaxWidth())
                card3(Modifier.fillMaxWidth())
                card4(Modifier.fillMaxWidth())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    card1(Modifier.weight(1f))
                    card2(Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    card3(Modifier.weight(1f))
                    card4(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SummaryKpiTile(
    title: String,
    primaryValue: String,
    primaryColor: Color,
    subLabel: String,
    subValue: String,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    OutlinedCard(
        modifier = modifier,
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = primaryColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(color = semanticColors.rule.copy(alpha = 0.6f))
            Text(
                text = "$subLabel: $subValue",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CostPerKmCard(costStats: CostStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val averageText = costStats.averageCostPerKmToman?.let { formatTomanPerKm(it) }
    val bestText = costStats.bestCostPerKmToman?.let { formatTomanPerKm(it) }
    val worstText = costStats.worstCostPerKmToman?.let { formatTomanPerKm(it) }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardCostPerKm"),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_cost_per_km_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (averageText == null) {
                Text(
                    text = stringResource(R.string.home_consumption_insufficient),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.stats_cost_per_km_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = averageText,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                val showBestWorst = bestText != null && worstText != null && bestText != worstText
                if (showBestWorst) {
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
                        if (stackVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricHighlightTile(
                                    label = stringResource(R.string.stats_best_cost_per_km),
                                    value = bestText,
                                    containerColor = semanticColors.successSurface,
                                    contentColor = semanticColors.onSuccess,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                MetricHighlightTile(
                                    label = stringResource(R.string.stats_worst_cost_per_km),
                                    value = worstText,
                                    containerColor = semanticColors.warningSurface,
                                    contentColor = semanticColors.onWarning,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MetricHighlightTile(
                                    label = stringResource(R.string.stats_best_cost_per_km),
                                    value = bestText,
                                    containerColor = semanticColors.successSurface,
                                    contentColor = semanticColors.onSuccess,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricHighlightTile(
                                    label = stringResource(R.string.stats_worst_cost_per_km),
                                    value = worstText,
                                    containerColor = semanticColors.warningSurface,
                                    contentColor = semanticColors.onWarning,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CostPeriodsCard(costStats: CostStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_costs_periods_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_all_time),
                value = tomanLabel(costStats.totalRials),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_year),
                value = tomanLabel(costStats.ytdRials),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_year),
                value = tomanLabel(costStats.previousYearRials),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_month),
                value = tomanLabel(costStats.thisMonthRials),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_month),
                value = tomanLabel(costStats.previousMonthRials),
            )
        }
    }
}

@Composable
private fun CostOfOwnershipCard(costStats: CostStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val monthlyAvgText = costStats.monthlyAverageRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)
    val costPerKmText = costStats.averageCostPerKmToman?.let { formatTomanPerKm(it) }
        ?: stringResource(R.string.stats_not_recorded)

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardCostOfOwnership"),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_cost_of_ownership_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.stats_cost_of_ownership_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatKeyValueRow(
                label = stringResource(R.string.stats_ownership_total_spent),
                value = tomanLabel(costStats.totalRials),
                valueColor = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_monthly_average_cost),
                value = monthlyAvgText,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_cost_per_km_title),
                value = costPerKmText,
            )
            if (costStats.totalIncomeRials > BigInteger.ZERO) {
                val netRials = costStats.totalIncomeRials - costStats.totalRials
                val isNetPositive = netRials >= BigInteger.ZERO
                val netAbsText = tomanLabel(netRials.abs())
                val netLabel = if (isNetPositive) netAbsText else "− $netAbsText"
                HorizontalDivider(color = semanticColors.rule)
                StatKeyValueRow(
                    label = stringResource(R.string.stats_ownership_total_income),
                    value = tomanLabel(costStats.totalIncomeRials),
                    valueColor = semanticColors.onSuccess,
                )
                HorizontalDivider(color = semanticColors.rule)
                StatKeyValueRow(
                    label = stringResource(R.string.stats_ownership_net_profit),
                    value = netLabel,
                    valueColor = if (isNetPositive) semanticColors.onSuccess else semanticColors.onDanger,
                )
            }
        }
    }
}

@Composable
private fun IncomeEfficiencyCard(incomeStats: IncomeStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val perHourText = incomeStats.netPerHourRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)
    val perKmValue = incomeStats.netPerKmToman
    val perKmText = when {
        perKmValue == null -> stringResource(R.string.stats_not_recorded)
        perKmValue >= 0.0 -> formatTomanPerKm(perKmValue) ?: stringResource(R.string.stats_not_recorded)
        else -> {
            val absFormatted = formatTomanPerKm(kotlin.math.abs(perKmValue))
            if (absFormatted == null) {
                stringResource(R.string.stats_not_recorded)
            } else if (language == AppLanguage.PERSIAN) {
                "− $absFormatted"
            } else {
                "-$absFormatted"
            }
        }
    }
    val perKmColor = when {
        perKmValue == null -> MaterialTheme.colorScheme.onSurface
        perKmValue >= 0.0 -> semanticColors.onSuccess
        else -> semanticColors.onDanger
    }
    val perTripText = incomeStats.averagePerTripRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)
    val perDayText = incomeStats.averagePerWorkingDayRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardIncomeEfficiency"),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_income_efficiency_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (incomeStats.workingDayCount > 0) {
                Text(
                    text = stringResource(
                        R.string.stats_income_working_days_note,
                        AppFormatters.formatDigits(incomeStats.workingDayCount, language),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatKeyValueRow(
                label = stringResource(R.string.stats_income_per_working_day),
                value = perDayText,
                valueColor = semanticColors.onSuccess,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_income_per_hour),
                value = perHourText,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_income_per_km),
                value = perKmText,
                valueColor = perKmColor,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_income_per_trip),
                value = perTripText,
            )
        }
    }
}

@Composable
private fun IncomeSourcesCard(sourceBreakdown: List<IncomeSourceBreakdown>) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardIncomeSources"),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_income_sources_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            sourceBreakdown.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(color = semanticColors.rule)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val pctSymbol = if (language == AppLanguage.PERSIAN) "٪" else "%"
                    StatKeyValueRow(
                        label = stringResource(incomeSourceLabelRes(item.sourceKey)),
                        value = "${tomanLabel(item.totalRials)} (${AppFormatters.formatDigits(item.sharePercent.toInt(), language)}$pctSymbol)",
                        valueColor = semanticColors.onSuccess,
                    )
                    LinearProgressIndicator(
                        progress = { (item.sharePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = semanticColors.onSuccess,
                        trackColor = semanticColors.rule.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CostBillsAndAveragesCard(costStats: CostStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val lowestText = costStats.lowestBillRials?.takeIf { it > 0L }?.let {
        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
    } ?: stringResource(R.string.stats_not_recorded)
    val highestText = costStats.highestBillRials?.takeIf { it > 0L }?.let {
        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
    } ?: stringResource(R.string.stats_not_recorded)
    val dailyText = costStats.dailyAverageRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)
    val monthlyText = costStats.monthlyAverageRials?.let { tomanLabel(it) }
        ?: stringResource(R.string.stats_not_recorded)

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_costs_bills_averages_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
                if (stackVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_lowest_bill),
                            value = lowestText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_highest_bill),
                            value = highestText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_daily_average_cost),
                            value = dailyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_monthly_average_cost),
                            value = monthlyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_lowest_bill),
                                value = lowestText,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_highest_bill),
                                value = highestText,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_daily_average_cost),
                                value = dailyText,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_monthly_average_cost),
                                value = monthlyText,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            if (costStats.unpricedEntryCount > 0) {
                Text(
                    text = stringResource(
                        R.string.stats_unpriced_excluded_note,
                        AppFormatters.formatDigits(costStats.unpricedEntryCount, LocalAppLanguage.current),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FillUpsHeroCard(fillUpStats: FillUpStats) {
    val language = LocalAppLanguage.current
    val allTime = fillUpStats.allTime
    val litersText = stringResource(
        R.string.stats_fillups_total_liters,
        "\u2066${formatStatDecimal(allTime.totalLiters, 1, language)}\u2069",
    )
    val unknownVolumeCount = (allTime.count - allTime.knownVolumeCount).coerceAtLeast(0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_fillups_hero_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = litersText,
                style = MaterialTheme.typography.displayMedium,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
            Text(
                text = stringResource(
                    R.string.stats_fillups_count_label,
                    "\u2066${AppFormatters.formatDigits(allTime.count, language)}\u2069",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (unknownVolumeCount > 0) {
                Text(
                    text = stringResource(
                        R.string.stats_fillups_unknown_volume_note,
                        AppFormatters.formatDigits(unknownVolumeCount, language),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun FillUpsConsumptionCard(fillUpStats: FillUpStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val avg = fillUpStats.averageConsumptionL100Km?.takeIf { it.isFinite() && it >= 0.0 }
    val best = fillUpStats.bestConsumptionL100Km?.takeIf { it.isFinite() && it >= 0.0 }
    val worst = fillUpStats.worstConsumptionL100Km?.takeIf { it.isFinite() && it >= 0.0 }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_consumption_summary_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (avg == null) {
                Text(
                    text = stringResource(R.string.home_consumption_insufficient),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                StatKeyValueRow(
                    label = stringResource(R.string.stats_avg_consumption),
                    value = formatL100KmLabel(avg),
                )
                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
                    val bestText = best?.let { formatL100KmLabel(it) } ?: stringResource(R.string.stats_not_recorded)
                    val worstText = worst?.let { formatL100KmLabel(it) } ?: stringResource(R.string.stats_not_recorded)
                    if (stackVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_best_consumption),
                                value = bestText,
                                containerColor = semanticColors.successSurface,
                                contentColor = semanticColors.onSuccess,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_worst_consumption),
                                value = worstText,
                                containerColor = semanticColors.warningSurface,
                                contentColor = semanticColors.onWarning,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_best_consumption),
                                value = bestText,
                                containerColor = semanticColors.successSurface,
                                contentColor = semanticColors.onSuccess,
                                modifier = Modifier.weight(1f),
                            )
                            MetricHighlightTile(
                                label = stringResource(R.string.stats_worst_consumption),
                                value = worstText,
                                containerColor = semanticColors.warningSurface,
                                contentColor = semanticColors.onWarning,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FillUpsPeriodsCard(fillUpStats: FillUpStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_fillups_periods_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_all_time),
                value = formatFillUpPeriod(fillUpStats.allTime),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_year),
                value = formatFillUpPeriod(fillUpStats.thisYear),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_year),
                value = formatFillUpPeriod(fillUpStats.previousYear),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_month),
                value = formatFillUpPeriod(fillUpStats.thisMonth),
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_month),
                value = formatFillUpPeriod(fillUpStats.previousMonth),
            )
        }
    }
}

@Composable
private fun FillUpsExtremesCard(fillUpStats: FillUpStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val notRecorded = stringResource(R.string.stats_not_recorded)
    val minVolText = fillUpStats.minVolumeLiters?.takeIf { it.isFinite() && it > 0.0 }?.let {
        stringResource(R.string.stats_fillups_total_liters, "\u2066${formatStatDecimal(it, 1, language)}\u2069")
    } ?: notRecorded
    val maxVolText = fillUpStats.maxVolumeLiters?.takeIf { it.isFinite() && it > 0.0 }?.let {
        stringResource(R.string.stats_fillups_total_liters, "\u2066${formatStatDecimal(it, 1, language)}\u2069")
    } ?: notRecorded
    val minPriceText = fillUpStats.minUnitPriceRialsPerLiter?.takeIf { it > 0L }?.let {
        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
    } ?: notRecorded
    val maxPriceText = fillUpStats.maxUnitPriceRialsPerLiter?.takeIf { it > 0L }?.let {
        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
    } ?: notRecorded
    val latestPriceText = fillUpStats.latestUnitPriceRialsPerLiter?.takeIf { it > 0L }?.let {
        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
    } ?: notRecorded

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_fillups_extremes_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatKeyValueRow(label = stringResource(R.string.stats_min_volume), value = minVolText)
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(label = stringResource(R.string.stats_max_volume), value = maxVolText)
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(label = stringResource(R.string.stats_min_unit_price), value = minPriceText)
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(label = stringResource(R.string.stats_max_unit_price), value = maxPriceText)
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(label = stringResource(R.string.stats_latest_unit_price), value = latestPriceText)
        }
    }
}

@Composable
private fun DistanceHeroCard(distanceStats: DistanceStats) {
    val totalDistanceText = distanceStats.totalTrackedDistanceKm?.let { formatKmLabel(it) }
        ?: stringResource(R.string.home_consumption_insufficient)
    val latestOdometerText = distanceStats.latestOdometerKm?.let { formatKmLabel(it) }
        ?: stringResource(R.string.ledger_no_recorded_mileage)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_distance_hero_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = totalDistanceText,
                style = if (distanceStats.totalTrackedDistanceKm != null) {
                    MaterialTheme.typography.displayMedium
                } else {
                    MaterialTheme.typography.titleMedium
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
            StatKeyValueRow(
                label = stringResource(R.string.stats_latest_odometer),
                value = latestOdometerText,
                labelColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                valueColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun DistancePeriodsCard(distanceStats: DistanceStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val notRecorded = stringResource(R.string.stats_not_recorded)
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_distance_periods_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_year),
                value = distanceStats.ytdDistanceKm?.let { formatKmLabel(it) } ?: notRecorded,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_year),
                value = distanceStats.previousYearDistanceKm?.let { formatKmLabel(it) } ?: notRecorded,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_this_month),
                value = distanceStats.thisMonthDistanceKm?.let { formatKmLabel(it) } ?: notRecorded,
            )
            HorizontalDivider(color = semanticColors.rule)
            StatKeyValueRow(
                label = stringResource(R.string.stats_period_previous_month),
                value = distanceStats.previousMonthDistanceKm?.let { formatKmLabel(it) } ?: notRecorded,
            )
        }
    }
}

@Composable
private fun DistanceAveragesCard(distanceStats: DistanceStats) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val notRecorded = stringResource(R.string.stats_not_recorded)
    val dailyText = distanceStats.dailyAverageKm?.takeIf { it.isFinite() && it >= 0.0 }?.let {
        stringResource(R.string.ledger_kilometers, "\u2066${formatStatDecimal(it, 1, language)}\u2069")
    } ?: notRecorded
    val monthlyText = distanceStats.monthlyAverageKm?.takeIf { it.isFinite() && it >= 0.0 }?.let {
        stringResource(R.string.ledger_kilometers, "\u2066${formatStatDecimal(it, 1, language)}\u2069")
    } ?: notRecorded

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_distance_averages_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
                if (stackVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_daily_average_km),
                            value = dailyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_monthly_average_km),
                            value = monthlyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_daily_average_km),
                            value = dailyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        MetricHighlightTile(
                            label = stringResource(R.string.stats_monthly_average_km),
                            value = monthlyText,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.stats_distance_source_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatKeyValueRow(
    label: String,
    value: String,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
        )
    }
}

@Composable
private fun MetricHighlightTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = VehicleLogShapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun MonthSelector(state: MonthlyDashboardState, onSelect: (JalaliMonth) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val months = state.availableMonths
    val currentIndex = months.indexOf(state.selectedMonth)
    val newerMonth = if (currentIndex > 0) months[currentIndex - 1] else null
    val olderMonth = if (currentIndex >= 0 && currentIndex < months.lastIndex) months[currentIndex + 1] else null
    val calendarSystem = LocalCalendarSystem.current
    val language = LocalAppLanguage.current
    val label = state.selectedMonth?.let {
        AppCalendar.formatMonth(CalendarMonth(it.year, it.month), calendarSystem, language)
    } ?: stringResource(R.string.dashboard_choose_month)

    Box(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = VehicleLogShapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { olderMonth?.let(onSelect) },
                    enabled = olderMonth != null,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboardPrevMonth"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_end),
                        contentDescription = stringResource(R.string.stats_prev_month),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { scaleX = -1f },
                        tint = if (olderMonth != null) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable(onClick = { expanded = true })
                        .testTag("dashboardMonth"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = { newerMonth?.let(onSelect) },
                    enabled = newerMonth != null,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboardNextMonth"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_end),
                        contentDescription = stringResource(R.string.stats_next_month),
                        modifier = Modifier.size(20.dp),
                        tint = if (newerMonth != null) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        },
                    )
                }
            }
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            for (month in months) {
                val isCurrent = month == state.selectedMonth
                DropdownMenuItem(
                    text = {
                        Text(
                            AppCalendar.formatMonth(
                                CalendarMonth(month.year, month.month),
                                LocalCalendarSystem.current,
                                LocalAppLanguage.current,
                            ),
                            Modifier.semantics { selected = isCurrent },
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(month)
                    },
                    modifier = Modifier.testTag("dashboardMonth:${month.year}-${month.month}"),
                )
            }
        }
    }
}

@Composable
private fun UnassignedRow(unassigned: UnassignedReportEntry) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboardUnassigned:${unassigned.entry.id}"),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(categoryLabel(unassigned.entry.category), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.dashboard_original_gregorian, "\u2066${unassigned.entry.occurredOn}\u2069"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val issueText = when (unassigned.reason) {
                ReportDateIssue.OutsideSupportedJalaliRange -> R.string.dashboard_date_outside_range
                ReportDateIssue.InvalidGregorianDate -> R.string.dashboard_date_malformed
            }
            Text(stringResource(issueText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun tabLabel(tab: DashboardTab): String = when (tab) {
    DashboardTab.COSTS -> stringResource(R.string.stats_tab_costs)
    DashboardTab.FILL_UPS -> stringResource(R.string.stats_tab_fillups)
    DashboardTab.DISTANCE -> stringResource(R.string.stats_tab_distance)
    DashboardTab.CHARTS -> stringResource(R.string.stats_tab_charts)
}

@Composable
private fun timeframeLabel(timeframe: StatisticsTimeframe): String = when (timeframe) {
    StatisticsTimeframe.ALL_TIME -> stringResource(R.string.stats_timeframe_all_time)
    StatisticsTimeframe.THIS_YEAR -> stringResource(R.string.stats_timeframe_this_year)
    StatisticsTimeframe.PREVIOUS_YEAR -> stringResource(R.string.stats_timeframe_previous_year)
    StatisticsTimeframe.LAST_6_MONTHS -> stringResource(R.string.stats_timeframe_last_6_months)
}

@Composable
private fun categoryLabel(key: String): String = when (key) {
    "fuel" -> stringResource(R.string.ledger_fuel)
    "oil_change" -> stringResource(R.string.ledger_oil_change)
    "repair" -> stringResource(R.string.ledger_repair)
    "insurance" -> stringResource(R.string.ledger_insurance)
    "wash" -> stringResource(R.string.ledger_wash)
    "parts" -> stringResource(R.string.ledger_parts)
    "other" -> stringResource(R.string.ledger_other)
    "income" -> stringResource(R.string.ledger_income)
    else -> stringResource(R.string.dashboard_unknown_category, key)
}

@Composable
private fun tomanLabel(rials: BigInteger): String =
    stringResource(R.string.dashboard_toman, Money.formatTomanTotal(rials, LocalAppLanguage.current))

@Composable
private fun formatFillUpPeriod(summary: FillUpPeriodSummary): String {
    val language = LocalAppLanguage.current
    return stringResource(
        R.string.stats_fillups_period_value,
        "\u2066${AppFormatters.formatDigits(summary.count, language)}\u2069",
        "\u2066${formatStatDecimal(summary.totalLiters, 1, language)}\u2069",
    )
}

@Composable
private fun formatL100KmLabel(value: Double): String {
    if (!value.isFinite() || value < 0.0) return stringResource(R.string.home_consumption_insufficient)
    if (value < 0.05) return stringResource(R.string.home_consumption_below_display_precision)
    val formatted = AppFormatters.formatDecimal(value, 1, LocalAppLanguage.current)
    return stringResource(R.string.stats_consumption_l100_value, "\u2066$formatted\u2069")
}

@Composable
private fun formatTomanPerKm(value: Double): String? {
    if (!value.isFinite() || value <= 0.0) return null
    if (value < 0.1) return stringResource(R.string.stats_toman_per_km_sub_point_one)
    val language = LocalAppLanguage.current
    val formatted = if (value < 10.0) formatStatDecimal(value, 1, language) else formatStatDecimal(value, 0, language)
    return stringResource(R.string.stats_toman_per_km_value, "\u2066$formatted\u2069")
}

@Composable
private fun formatKmLabel(km: Long): String =
    stringResource(R.string.ledger_kilometers, "\u2066${km.toLocaleGroupedDigits(LocalAppLanguage.current)}\u2069")

private fun formatStatDecimal(
    value: Double,
    maxDecimals: Int = 1,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    if (!value.isFinite()) return if (language == AppLanguage.PERSIAN) "۰" else "0"
    val stripped = BigDecimal.valueOf(value)
        .setScale(maxDecimals, RoundingMode.HALF_EVEN)
        .stripTrailingZeros()
    val plain = if (stripped.scale() <= 0) {
        stripped.toBigInteger().toString()
    } else {
        stripped.toPlainString()
    }
    val dotIndex = plain.indexOf('.')
    val intRaw = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
    val fracRaw = if (dotIndex >= 0) plain.substring(dotIndex + 1) else ""
    val sign = if (intRaw.startsWith("-")) "−" else ""
    val digitsOnly = intRaw.removePrefix("-")
    val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
    val decSep = if (language == AppLanguage.PERSIAN) "٫" else "."
    val groupedInt = digitsOnly.reversed().chunked(3).joinToString(groupSep).reversed()
    val joined = if (fracRaw.isNotEmpty()) "$sign$groupedInt$decSep$fracRaw" else "$sign$groupedInt"
    return AppFormatters.formatDigits(joined, language)
}
