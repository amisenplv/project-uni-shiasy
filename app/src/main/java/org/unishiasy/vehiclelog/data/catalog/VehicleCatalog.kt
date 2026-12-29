package org.unishiasy.vehiclelog.data.catalog

import java.util.Locale

internal data class VehicleCatalogEntry(
    val key: String,
    val manufacturer: String,
    val model: String,
    val variant: String? = null,
    val aliases: List<String> = emptyList(),
    val tankCapacityLiters: Double? = null,
) {
    val displayLabel: String get() = listOfNotNull(manufacturer, model, variant).joinToString(" ")
    val shortDisplayLabel: String get() = listOfNotNull(model, variant).joinToString(" ")
}

internal class VehicleCatalog(entries: List<VehicleCatalogEntry>) {
    private val orderedEntries = entries.withIndex()
        .sortedWith(
            compareBy<IndexedValue<VehicleCatalogEntry>>(
                { manufacturerPriority(it.value.manufacturer) },
                { if (manufacturerPriority(it.value.manufacturer) < UNKNOWN_BRAND_PRIORITY) it.index else 0 },
                { it.value.key },
            ),
        )
        .map { it.value }

    private val index = orderedEntries.map { entry ->
        entry to normalizeVehicleSearch((listOf(entry.displayLabel) + entry.aliases).joinToString(" "))
    }

    val manufacturers: List<String> = orderedEntries.map { it.manufacturer }.distinct()

    val isEmpty: Boolean get() = index.isEmpty()

    fun byKey(key: String): VehicleCatalogEntry? = orderedEntries.firstOrNull { it.key == key }

    fun search(query: String, manufacturer: String? = null): List<VehicleCatalogEntry> {
        val normalized = normalizeVehicleSearch(query)
        val filtered = if (manufacturer == null) {
            index
        } else {
            index.filter { (entry, _) -> entry.manufacturer == manufacturer }
        }
        if (normalized.isEmpty()) return filtered.map { it.first }

        val terms = normalized.split(' ')
        return filtered.mapNotNull { (entry, text) ->
            entry.takeIf { terms.all { text.contains(it) } }
        }
    }

    private companion object {
        private val POPULAR_MANUFACTURERS = listOf(
            "ایران‌خودرو",
            "سایپا",
            "پارس‌خودرو",
            "زامیاد",
            "مدیران‌خودرو",
            "فونیکس / چری",
            "فونیکس",
            "کرمان‌موتور",
            "بهمن‌موتور",
            "چانگان",
            "آرین‌پارس",
            "فرداموتورز",
            "مکث‌موتور",
            "ایران‌خودرو دیزل",
            "آمیکو",
            "اکستریم",
            "ام‌جی",
            "جیلی",
            "سانگ‌یانگ",
            "بی‌وای‌دی",
            "هیوندای",
            "کیا",
            "تویوتا",
            "رنو",
            "نیسان",
            "مزدا",
            "سوزوکی",
            "میتسوبیشی",
            "هوندا",
            "پژو",
            "سیتروئن",
            "لکسوس",
            "فولکس‌واگن",
            "جتا",
            "مرسدس‌بنز",
            "بی‌ام‌و",
        ).withIndex().associate { (rank, name) -> name to rank }

        private val UNKNOWN_BRAND_PRIORITY = POPULAR_MANUFACTURERS.size

        private fun manufacturerPriority(manufacturer: String): Int =
            POPULAR_MANUFACTURERS[manufacturer] ?: UNKNOWN_BRAND_PRIORITY
    }
}

internal fun normalizeVehicleSearch(text: String): String = buildString {
    var spacePending = false
    for (character in text) {
        if (character == '\u200C') continue
        if (character.isWhitespace()) {
            spacePending = isNotEmpty()
            continue
        }
        if (spacePending) append(' ')
        spacePending = false
        append(
            when (character) {
                'ي', 'ى' -> 'ی'
                'ك' -> 'ک'
                in '۰'..'۹' -> '0' + (character - '۰')
                in '٠'..'٩' -> '0' + (character - '٠')
                else -> character
            },
        )
    }
}.lowercase(Locale.ROOT)
