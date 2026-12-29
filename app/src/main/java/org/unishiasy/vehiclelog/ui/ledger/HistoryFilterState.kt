package org.unishiasy.vehiclelog.ui.ledger

import java.math.BigInteger
import java.time.LocalDate
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.CalendarMonth
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal data class HistoryFilterState(
    val query: String = "",
    val categoryKey: String? = null,
) {
    val isActive: Boolean get() = query.isNotBlank() || categoryKey != null
}

internal data class HistoryMonthGroup(
    val monthKey: String,
    val headerLabel: String,
    val entries: List<HistoryEntry>,
    val totalRials: BigInteger = run {
        val hasNonIncome = entries.any { it.category != "income" }
        entries.fold(BigInteger.ZERO) { sum, entry ->
            if (hasNonIncome && entry.category == "income") sum
            else entry.amountRials?.let { sum + BigInteger.valueOf(it) } ?: sum
        }
    },
)

internal fun normalizeSearchText(raw: String): String {
    val normalizedDigits = raw.trim().normalizeInputDigits()
    val sb = StringBuilder(normalizedDigits.length)
    for (ch in normalizedDigits) {
        when (ch) {
            'ي' -> sb.append('ی')
            'ك' -> sb.append('ک')
            '\u200c', ',', '٬', ' ' -> Unit
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString()
}

internal fun filterAndGroupHistory(
    entries: List<HistoryEntry>,
    filter: HistoryFilterState,
    categoryLabels: Map<String, String>,
    fallbackGroupLabel: String,
    calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    appLanguage: AppLanguage = AppLanguage.PERSIAN,
): List<HistoryMonthGroup> {
    val normalizedQuery = normalizeSearchText(filter.query)
    val filtered = entries.filter { entry ->
        if (filter.categoryKey != null && entry.category != filter.categoryKey) return@filter false
        if (normalizedQuery.isEmpty()) return@filter true

        val label = categoryLabels[entry.category].orEmpty()
        val notes = entry.notes.orEmpty()
        val station = entry.stationName.orEmpty()
        val tagsText = entry.tags.orEmpty()
        val incomeSourceText = entry.incomeSource.orEmpty()
        val fuelTypeText = entry.fuelType.orEmpty()
        val insurerText = entry.policyInsurer.orEmpty()
        val dateLabel = AppCalendar.formatDate(entry.occurredOn, calendarSystem, appLanguage).orEmpty()
        val dateSlash = AppCalendar.formatDateInput(entry.occurredOn, calendarSystem, appLanguage).orEmpty()
        val amountText = entry.amountRials?.let { Money.formatTomanInput(it, appLanguage) }.orEmpty()
        val kmText = entry.linkedOdometerKm?.toString().orEmpty()
        val litersText = entry.fuelVolumeMl?.let {
            java.math.BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
        }.orEmpty()

        val haystack = normalizeSearchText(
            "$label $notes $station $tagsText $incomeSourceText $fuelTypeText $insurerText $dateLabel $dateSlash $amountText $kmText $litersText",
        )
        normalizedQuery in haystack
    }

    if (filtered.isEmpty()) return emptyList()

    val groups = LinkedHashMap<String, Pair<String, MutableList<HistoryEntry>>>()
    for (entry in filtered) {
        val parts = runCatching { LocalDate.parse(entry.occurredOn) }.getOrNull()
            ?.let { AppCalendar.partsOf(it, calendarSystem) }
        val (key, header) = if (parts != null) {
            val k = "${parts.year}-${parts.month}"
            val h = AppCalendar.formatMonth(CalendarMonth(parts.year, parts.month), calendarSystem, appLanguage)
            k to h
        } else {
            "other" to fallbackGroupLabel
        }
        val bucket = groups.getOrPut(key) { header to mutableListOf() }
        bucket.second.add(entry)
    }

    return groups.map { (key, value) ->
        HistoryMonthGroup(monthKey = key, headerLabel = value.first, entries = value.second)
    }
}
