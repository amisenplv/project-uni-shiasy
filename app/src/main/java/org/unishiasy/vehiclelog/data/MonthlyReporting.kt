package org.unishiasy.vehiclelog.data

import java.math.BigInteger
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal data class VehicleMonthlyReport(
    val months: List<MonthlyReport>,
    val unassignedEntries: List<UnassignedReportEntry>,
)

internal data class MonthlyReport(
    val month: JalaliMonth,
    val totals: ReportTotals,
    val categories: Map<String, ReportTotals>,
    val incomeTotalRials: BigInteger = BigInteger.ZERO,
)

internal data class ReportTotals(val entryCount: Int, val totalRials: BigInteger, val unpricedEntryCount: Int = 0) {
    // A null result signals that a Long-based consumer cannot represent the exact total.
    fun totalRialsAsLongOrNull(): Long? = totalRials.takeIf { it.bitLength() <= 63 }?.toLong()
}

internal data class UnassignedReportEntry(val entry: EntryEntity, val reason: ReportDateIssue)

internal enum class ReportDateIssue {
    OutsideSupportedJalaliRange,
    InvalidGregorianDate,
}

internal fun calculateMonthlyReport(
    vehicleId: String,
    entries: List<EntryEntity>,
    calendarSystem: CalendarSystem = CalendarSystem.JALALI,
): VehicleMonthlyReport {
    val byMonth = mutableMapOf<JalaliMonth, MutableList<EntryEntity>>()
    val unassigned = mutableListOf<UnassignedReportEntry>()
    for (entry in entries) {
        if (entry.vehicleId != vehicleId) continue
        val date = JalaliDates.parseGregorian(entry.occurredOn)
        val month = date?.let { AppCalendar.monthOf(it, calendarSystem)?.toJalaliMonth() }
        when {
            date == null -> unassigned.add(UnassignedReportEntry(entry, ReportDateIssue.InvalidGregorianDate))
            month == null -> unassigned.add(UnassignedReportEntry(entry, ReportDateIssue.OutsideSupportedJalaliRange))
            else -> byMonth.getOrPut(month) { mutableListOf() }.add(entry)
        }
    }

    val months = byMonth
        .map { (month, monthEntries) ->
            val categories = monthEntries.groupBy { it.category }.toSortedMap().mapValues { (_, categoryEntries) ->
                val rials = categoryEntries.fold(BigInteger.ZERO) { sum, entry ->
                    entry.amountRials?.let { sum + BigInteger.valueOf(it) } ?: sum
                }
                ReportTotals(categoryEntries.size, rials, categoryEntries.count { it.amountRials == null })
            }
            val expenseCategories = categories.filterKeys { it != "income" }
            val incomeTotal = categories["income"]?.totalRials ?: BigInteger.ZERO
            val totals = ReportTotals(
                entryCount = expenseCategories.values.sumOf { it.entryCount },
                totalRials = expenseCategories.values.fold(BigInteger.ZERO) { sum, category -> sum + category.totalRials },
                unpricedEntryCount = expenseCategories.values.sumOf { it.unpricedEntryCount },
            )
            MonthlyReport(month, totals, expenseCategories, incomeTotalRials = incomeTotal)
        }
        .sortedWith(compareByDescending<MonthlyReport> { it.month.year }.thenByDescending { it.month.month })
    return VehicleMonthlyReport(
        months = months,
        unassignedEntries = unassigned.sortedWith(
            compareByDescending<UnassignedReportEntry> { it.entry.occurredOn }
                .thenByDescending { it.entry.createdAtEpochMillis }
                .thenBy { it.entry.id },
        ),
    )
}
