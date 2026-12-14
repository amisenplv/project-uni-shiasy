package org.unishiasy.vehiclelog.ui.ledger

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.data.calculateMonthlyReport
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.domain.Money

class HistoryFilterStateTest {
    private val labels = mapOf(
        "fuel" to "سوخت",
        "oil_change" to "تعویض روغن",
        "repair" to "تعمیر",
        "other" to "سایر",
    )

    private fun entry(
        id: String,
        category: String,
        occurredOn: String,
        amountRials: Long? = null,
        notes: String? = null,
        km: Long? = null,
        volumeMl: Long? = null,
    ) = HistoryEntry(
        id = id,
        vehicleId = "v1",
        category = category,
        occurredOn = occurredOn,
        createdAtEpochMillis = 1L,
        notes = notes,
        amountRials = amountRials,
        fuelVolumeMl = volumeMl,
        linkedOdometerKm = km,
    )

    @Test
    fun normalizeSearchTextHandlesPersianArabicDigitsAndVariants() {
        assertEquals("123456", normalizeSearchText("۱۲۳٬۴۵۶"))
        assertEquals("7890", normalizeSearchText("٧٨٩٠"))
        assertEquals("کیلومترروغنموتور", normalizeSearchText("كيلومتر روغن\u200cموتور"))
    }

    @Test
    fun filterAndGroupHistoryGroupsByJalaliMonthAndFiltersNotesDigitsAndCategory() {
        val fuelFarvardin = entry(
            id = "e1",
            category = "fuel",
            occurredOn = "2026-03-21", // 1405-01-01
            amountRials = 2_500_000L, // 250,000 Toman
            notes = "بنزین سوپر",
            km = 42_000L,
            volumeMl = 35_000L,
        )
        val oilEsfand = entry(
            id = "e2",
            category = "oil_change",
            occurredOn = "2026-03-10", // 1404-12-19
            amountRials = 12_000_000L, // 1,200,000 Toman
            notes = "تعويض روغن و فيلتر", // Arabic ي
            km = 41_500L,
        )
        val repairMalformed = entry(
            id = "e3",
            category = "repair",
            occurredOn = "bad-date",
            amountRials = null,
            notes = null,
        )
        val all = listOf(fuelFarvardin, oilEsfand, repairMalformed)

        // All entries -> 3 groups
        val ungrouped = filterAndGroupHistory(all, HistoryFilterState(), labels, "سایر تاریخ‌ها")
        assertEquals(listOf("1405-1", "1404-12", "other"), ungrouped.map { it.monthKey })
        assertTrue(ungrouped[0].headerLabel.contains("فروردین"))
        assertTrue(ungrouped[1].headerLabel.contains("اسفند"))
        assertEquals("سایر تاریخ‌ها", ungrouped[2].headerLabel)

        // Arabic/Persian letter normalization in notes query
        val byNote = filterAndGroupHistory(all, HistoryFilterState(query = "فیلتر"), labels, "سایر تاریخ‌ها")
        assertEquals(listOf("e2"), byNote.flatMap { g -> g.entries.map { it.id } })

        // Persian digits Toman amount query
        val byAmount = filterAndGroupHistory(all, HistoryFilterState(query = "۲۵۰٬۰۰۰"), labels, "سایر تاریخ‌ها")
        assertEquals(listOf("e1"), byAmount.flatMap { g -> g.entries.map { it.id } })

        // Odometer query
        val byKm = filterAndGroupHistory(all, HistoryFilterState(query = "41500"), labels, "سایر تاریخ‌ها")
        assertEquals(listOf("e2"), byKm.flatMap { g -> g.entries.map { it.id } })

        // Category chip filter
        val byCategory = filterAndGroupHistory(all, HistoryFilterState(categoryKey = "fuel"), labels, "سایر تاریخ‌ها")
        assertEquals(listOf("e1"), byCategory.flatMap { g -> g.entries.map { it.id } })

        // Empty result
        val empty = filterAndGroupHistory(all, HistoryFilterState(query = "عبارت ناموجود"), labels, "سایر تاریخ‌ها")
        assertTrue(empty.isEmpty())

        assertFalse(HistoryFilterState().isActive)
        assertTrue(HistoryFilterState(query = "a").isActive)
        assertTrue(HistoryFilterState(categoryKey = "fuel").isActive)
    }

    @Test
    fun reconcilesExactMonthSubtotalBeyondLongMaxAndMatchesMonthlyReporting() {
        val entries = listOf(
            entry(id = "e1", category = "repair", occurredOn = "2026-04-20", amountRials = Long.MAX_VALUE),
            entry(id = "e2", category = "repair", occurredOn = "2026-04-20", amountRials = 1L),
            entry(id = "e3", category = "fuel", occurredOn = "2026-04-20", amountRials = null),
        )

        val groups = filterAndGroupHistory(entries, HistoryFilterState(), labels, "سایر تاریخ‌ها")
        val group = groups.single()
        val expected = BigInteger("9223372036854775808")

        assertEquals("1405-1", group.monthKey)
        assertEquals(expected, group.totalRials)
        assertEquals("۹۲۲٬۳۳۷٬۲۰۳٬۶۸۵٬۴۷۷٬۵۸۰٫۸", Money.formatTomanTotal(group.totalRials))

        val report = calculateMonthlyReport(
            vehicleId = "v1",
            entries = entries.map {
                EntryEntity(it.id, it.vehicleId, it.category, it.occurredOn, it.createdAtEpochMillis, it.notes, it.amountRials, it.fuelVolumeMl)
            },
        )
        assertEquals(report.months.single().totals.totalRials, group.totalRials)
    }

    @Test
    fun aggregatesMultipleLongWrapsOneRialAndUnpricedEntriesWithoutOverflow() {
        val multiWrapEntries = listOf(
            entry(id = "w1", category = "repair", occurredOn = "2026-04-20", amountRials = Long.MAX_VALUE),
            entry(id = "w2", category = "repair", occurredOn = "2026-04-20", amountRials = Long.MAX_VALUE),
            entry(id = "w3", category = "repair", occurredOn = "2026-04-20", amountRials = Long.MAX_VALUE),
            entry(id = "w4", category = "fuel", occurredOn = "2026-04-20", amountRials = 5L),
            entry(id = "w5", category = "oil_change", occurredOn = "2026-04-20", amountRials = null),
        )
        val expectedMultiWrap = BigInteger.valueOf(Long.MAX_VALUE)
            .multiply(BigInteger.valueOf(3))
            .add(BigInteger.valueOf(5)) // 27670116110564327426 (would wrap Long to +2)

        val multiWrapGroup = filterAndGroupHistory(multiWrapEntries, HistoryFilterState(), labels, "سایر تاریخ‌ها").single()
        assertEquals(expectedMultiWrap, multiWrapGroup.totalRials)
        assertEquals("۲٬۷۶۷٬۰۱۱٬۶۱۱٬۰۵۶٬۴۳۲٬۷۴۲٫۶", Money.formatTomanTotal(multiWrapGroup.totalRials))

        val oneRialEntries = listOf(
            entry(id = "r1", category = "fuel", occurredOn = "2026-03-21", amountRials = 1L),
            entry(id = "r2", category = "repair", occurredOn = "2026-03-21", amountRials = null),
        )
        val oneRialGroup = filterAndGroupHistory(oneRialEntries, HistoryFilterState(), labels, "سایر تاریخ‌ها").single()
        assertEquals(BigInteger.ONE, oneRialGroup.totalRials)
        assertEquals("۰٫۱", Money.formatTomanTotal(oneRialGroup.totalRials))

        val unpricedOnly = listOf(entry(id = "u1", category = "repair", occurredOn = "2026-03-21", amountRials = null))
        val unpricedGroup = filterAndGroupHistory(unpricedOnly, HistoryFilterState(), labels, "سایر تاریخ‌ها").single()
        assertEquals(BigInteger.ZERO, unpricedGroup.totalRials)
    }

    @Test
    fun filteredHistorySubtotalsReflectActiveSearchCategoryAndMonthAndMatchReportWhenUnfiltered() {
        val entries = listOf(
            entry(id = "m1-a", category = "repair", occurredOn = "2026-04-20", amountRials = Long.MAX_VALUE, notes = "گیربکس"),
            entry(id = "m1-b", category = "fuel", occurredOn = "2026-04-20", amountRials = 1L, notes = "بنزین"),
            entry(id = "m1-c", category = "repair", occurredOn = "2026-04-20", amountRials = 10L, notes = "لنت"),
            entry(id = "m2-a", category = "repair", occurredOn = "2026-04-21", amountRials = Long.MAX_VALUE, notes = "گیربکس"),
            entry(id = "m2-b", category = "repair", occurredOn = "2026-04-21", amountRials = 2L, notes = "سرویس"),
            entry(id = "m2-c", category = "oil_change", occurredOn = "2026-04-21", amountRials = null, notes = "فیلتر"),
        )

        val unfiltered = filterAndGroupHistory(entries, HistoryFilterState(), labels, "سایر تاریخ‌ها")
        val report = calculateMonthlyReport(
            vehicleId = "v1",
            entries = entries.map {
                EntryEntity(it.id, it.vehicleId, it.category, it.occurredOn, it.createdAtEpochMillis, it.notes, it.amountRials, it.fuelVolumeMl)
            },
        )
        assertEquals(
            report.months.associate { "${it.month.year}-${it.month.month}" to it.totals.totalRials },
            unfiltered.associate { it.monthKey to it.totalRials },
        )

        val byCategory = filterAndGroupHistory(entries, HistoryFilterState(categoryKey = "repair"), labels, "سایر تاریخ‌ها")
        assertEquals(
            mapOf(
                "1405-1" to BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.TEN),
                "1405-2" to BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.valueOf(2)),
            ),
            byCategory.associate { it.monthKey to it.totalRials },
        )

        val bySearch = filterAndGroupHistory(entries, HistoryFilterState(query = "گیربکس"), labels, "سایر تاریخ‌ها")
        assertEquals(
            mapOf(
                "1405-1" to BigInteger.valueOf(Long.MAX_VALUE),
                "1405-2" to BigInteger.valueOf(Long.MAX_VALUE),
            ),
            bySearch.associate { it.monthKey to it.totalRials },
        )
    }
}
