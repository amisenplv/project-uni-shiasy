package org.unishiasy.vehiclelog.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.math.BigInteger
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.CalendarMonth
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.SectionCardShape
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@Composable
internal fun HistoryViewModeToggle(
    showCalendar: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFarmoonHaptics()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                false to (R.string.history_view_list to "historyViewList"),
                true to (R.string.history_view_calendar to "historyViewCalendar"),
            ).forEach { (isCal, labelAndTag) ->
                val (labelRes, tag) = labelAndTag
                val isSelected = showCalendar == isCal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable {
                            if (!isSelected) {
                                haptics.tick()
                                onSelect(isCal)
                            }
                        }
                        .semantics {
                            selected = isSelected
                            role = Role.Tab
                        }
                        .testTag(tag),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryCalendarCard(
    month: CalendarMonth,
    entries: List<HistoryEntry>,
    selectedDateIso: String?,
    todayIso: String,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val semanticColors = LocalVehicleLogSemanticColors.current
    val haptics = rememberFarmoonHaptics()

    val entriesByDate = remember(entries) { entries.groupBy { it.occurredOn } }
    val monthLength = remember(month, calendarSystem) {
        AppCalendar.monthLength(month.year, month.month, calendarSystem)
    }
    val leadingBlanks = remember(month, calendarSystem) {
        val firstDay = AppCalendar.toLocalDate(month.year, month.month, 1, calendarSystem)
        if (firstDay == null) {
            0
        } else {
            when (calendarSystem) {
                CalendarSystem.JALALI -> (firstDay.dayOfWeek.value + 1) % 7
                CalendarSystem.GREGORIAN -> firstDay.dayOfWeek.value - 1
            }
        }
    }
    val dayIsoList = remember(month, monthLength, calendarSystem) {
        (1..monthLength).map { day ->
            day to AppCalendar.toLocalDate(month.year, month.month, day, calendarSystem)?.toString()
        }
    }
    val monthTotalRials = remember(dayIsoList, entriesByDate) {
        dayIsoList.fold(BigInteger.ZERO) { acc, (_, iso) ->
            val dayEntries = iso?.let { entriesByDate[it] }.orEmpty()
            dayEntries.fold(acc) { inner, e ->
                e.amountRials?.let { inner.add(BigInteger.valueOf(it)) } ?: inner
            }
        }
    }
    val weekdayLabels = remember(calendarSystem, language) {
        when (calendarSystem) {
            CalendarSystem.JALALI -> when (language) {
                AppLanguage.PERSIAN -> listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
                AppLanguage.ENGLISH -> listOf("Sa", "Su", "Mo", "Tu", "We", "Th", "Fr")
            }
            CalendarSystem.GREGORIAN -> when (language) {
                AppLanguage.PERSIAN -> listOf("د", "س", "چ", "پ", "ج", "ش", "ی")
                AppLanguage.ENGLISH -> listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("historyCalendarCard"),
        shape = SectionCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Month switcher header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        haptics.tick()
                        onPrevMonth()
                    },
                    enabled = canGoPrev,
                    modifier = Modifier.size(48.dp).testTag("historyCalendarPrev"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_end),
                        contentDescription = stringResource(R.string.home_month_prev),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoPrev) 0.9f else 0.3f),
                        modifier = Modifier.size(18.dp).rotate(180f),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = AppCalendar.formatMonth(month, calendarSystem, language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("historyCalendarMonthLabel"),
                    )
                    if (monthTotalRials > BigInteger.ZERO) {
                        Text(
                            text = stringResource(
                                R.string.dashboard_toman,
                                Money.formatTomanTotal(monthTotalRials, language),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics.tick()
                        onNextMonth()
                    },
                    enabled = canGoNext,
                    modifier = Modifier.size(48.dp).testTag("historyCalendarNext"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_end),
                        contentDescription = stringResource(R.string.home_month_next),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoNext) 0.9f else 0.3f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Weekday header row
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Day grid (7 columns)
            val cells: List<Pair<Int, String?>?> = List(leadingBlanks) { null } + dayIsoList
            val rows = cells.chunked(7)
            rows.forEach { rowCells ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rowCells.forEach { cell ->
                        if (cell == null) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val (dayNum, iso) = cell
                            val dayEntries = iso?.let { entriesByDate[it] }.orEmpty()
                            val isSelected = iso != null && iso == selectedDateIso
                            val isToday = iso != null && iso == todayIso
                            val distinctCategories = dayEntries.map { it.category }.distinct().take(3)
                            Surface(
                                onClick = {
                                    if (iso != null) {
                                        haptics.tick()
                                        onSelectDate(if (isSelected) null else iso)
                                    }
                                },
                                shape = VehicleLogShapes.small,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    dayEntries.isNotEmpty() -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    else -> Color.Transparent
                                },
                                border = if (isToday && !isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .semantics { selected = isSelected }
                                    .then(if (iso != null) Modifier.testTag("historyCalendarDay:$iso") else Modifier),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                                ) {
                                    Text(
                                        text = AppFormatters.formatDigits(dayNum, language),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected || isToday || dayEntries.isNotEmpty()) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            },
                                        ),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        distinctCategories.forEach { cat ->
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            semanticColors.chartColor(cat)
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    repeat(7 - rowCells.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (selectedDateIso != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AppCalendar.formatDate(selectedDateIso, calendarSystem, language).orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { onSelectDate(null) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("historyCalendarClearDay"),
                    ) {
                        Text(stringResource(R.string.history_calendar_clear_day))
                    }
                }
            }
            // Compact legend distinguishing selected day vs day-with-entries
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .testTag("historyCalendarLegend"),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Text(
                        text = stringResource(R.string.history_calendar_legend_selected),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    Text(
                        text = stringResource(R.string.history_calendar_legend_has_entries),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

internal fun shiftHistoryCalendarMonth(
    base: CalendarMonth,
    offsetMonths: Int,
    calendar: CalendarSystem,
): CalendarMonth? {
    val totalMonths = base.year * 12 + (base.month - 1) + offsetMonths
    val targetYear = Math.floorDiv(totalMonths, 12)
    val targetMonth = Math.floorMod(totalMonths, 12) + 1
    val minYear = AppCalendar.firstSupportedYear(calendar)
    val maxYear = AppCalendar.lastSupportedYear(calendar)
    return if (targetYear in minYear..maxYear) CalendarMonth(targetYear, targetMonth) else null
}
