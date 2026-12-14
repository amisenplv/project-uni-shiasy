package org.unishiasy.vehiclelog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.data.local.HistoryEntry

class FuelConsumptionCalculatorTest {
    private val opening = fill("01", 1_000L, ml = 40_000L)
    private val partial = fill("02", 1_100L, full = false)
    private val closing = fill("04", 1_200L)
    private val mixedFills = listOf(opening, partial, closing)

    @Test
    fun mixedFillsAverageIncludesPartialPurchase() {
        assertEquals(10.0, FuelConsumptionCalculator.calculateAverageL100Km(mixedFills)!!, 0.001)
    }

    @Test
    fun mixedFillsIntervalIncludesPartialPurchase() {
        val interval = FuelConsumptionCalculator.calculateIntervals(mixedFills).single()
        assertEquals(10.0, interval.consumptionL100Km, 0.001)
        assertEquals(20.0, interval.fuelLiters, 0.001)
        assertEquals(200L, interval.distanceKm)
    }

    @Test
    fun consecutiveFullTanksExcludeTheOpeningPurchase() {
        assertSingleInterval(listOf(closing, opening.copy(fuelVolumeMl = null)), 5.0, 10.0)
    }

    @Test
    fun includesMultiplePartialFillsEvenWithoutOdometerReadings() {
        val fills = mixedFills + listOf(
            partial.copy(id = "second-partial", linkedOdometerKm = null, fuelVolumeMl = 5_000L),
            fill("03", null, full = false, ml = 5_000L),
        )
        assertSingleInterval(fills.reversed(), 15.0, 30.0)
    }

    @Test
    fun fullPurchaseWithoutMileageContributesBetweenUsableEndpoints() {
        val middle = partial.copy(isFullTank = true, linkedOdometerKm = null)
        assertSingleInterval(listOf(opening, middle, closing), 10.0, 20.0)
        assertUnavailable(listOf(opening, middle, closing.copy(isFullTank = false)))
    }

    @Test
    fun requiresTwoFullTanksWithReadings() {
        assertUnavailable(emptyList())
        assertUnavailable(listOf(opening))
        assertUnavailable(listOf(opening, partial))
        assertUnavailable(listOf(opening.copy(linkedOdometerKm = null), closing))
    }

    @Test
    fun rejectsEqualReversedAndNegativeOdometers() {
        for (closingKm in listOf(1_000L, 900L, Long.MIN_VALUE)) {
            assertUnavailable(listOf(opening, closing.copy(linkedOdometerKm = closingKm)))
        }
        assertUnavailable(listOf(opening, partial.copy(linkedOdometerKm = 1_201L), closing))
    }

    @Test
    fun withholdsIntervalsTouchingAmbiguousFullTanksAndRecoversAtLaterAnchors() {
        val sameDay = opening.occurredOn
        val laterClosing = fill("06", 1_400L)
        val earlierOpening = fill("01", 800L).copy(occurredOn = "2026-02-28")
        val unknownTime = partial.copy(occurredOn = sameDay, linkedOdometerKm = null)
        assertUnavailable(listOf(earlierOpening, opening, unknownTime, closing))
        assertSingleInterval(listOf(opening, unknownTime, closing, laterClosing), 5.0, 10.0)

        val equalMinute = listOf(opening, partial, closing).map {
            it.copy(occurredOn = sameDay, occurredAtMinute = 720)
        }
        assertUnavailable(equalMinute.reversed())
    }

    @Test
    fun ordersSameDayPurchasesByOccurrenceMinuteRatherThanCreationOrMileage() {
        val sameDay = listOf(opening, partial.copy(linkedOdometerKm = null), closing)
            .mapIndexed { index, fill ->
                fill.copy(
                    occurredOn = opening.occurredOn,
                    occurredAtMinute = 540 + 60 * index,
                    createdAtEpochMillis = 3L - index,
                )
            }
        assertSingleInterval(sameDay.reversed(), 10.0, 20.0)
        assertUnavailable(sameDay.map {
            if (it.id == closing.id) it.copy(occurredAtMinute = 480) else it
        })
        assertUnavailable(sameDay.map {
            if (it.id == partial.id) it.copy(occurredAtMinute = 1440) else it
        })
    }

    @Test
    fun rejectsUndatedFuelRatherThanAssumingItIsOutsideAValidInterval() {
        assertUnavailable(listOf(opening, partial.copy(occurredOn = "2026-02-30"), closing))
    }

    @Test
    fun withholdsUnknownZeroAndNegativeVolumeWithoutBridgingOverABadClosingFill() {
        for (invalidMl in listOf(null, 0L, -1L)) {
            assertUnavailable(listOf(opening, partial.copy(fuelVolumeMl = invalidMl), closing))
            assertUnavailable(listOf(opening, closing.copy(fuelVolumeMl = invalidMl)))
            assertSingleInterval(
                listOf(opening, closing.copy(fuelVolumeMl = invalidMl), fill("06", 1_400L)),
                5.0,
                10.0,
            )
        }
    }

    @Test
    fun isolatesVehiclesAndIgnoresNonFuelEntries() {
        val otherOpening = fill("02", 5_000L, vehicle = "other")
        val otherClosing = fill("03", 5_100L, vehicle = "other", ml = 20_000L)
        val service = fill("03", null, ml = null).copy(category = "repair")
        val records = listOf(otherOpening, opening, service, otherClosing, closing)
        assertSingleInterval(records, 5.0, 10.0, vehicle = "vehicle")
        assertSingleInterval(records, 20.0, 20.0, vehicle = "other")
        assertTrue(FuelConsumptionCalculator.calculateIntervals(records, "missing").isEmpty())
        assertNull(FuelConsumptionCalculator.calculateAverageL100Km(records, "missing"))
        assertEquals(2, FuelConsumptionCalculator.calculateIntervals(records).size)
        assertEquals(10.0, FuelConsumptionCalculator.calculateAverageL100Km(records)!!, 0.001)
    }

    @Test
    fun aggregatesTheVolumeOverTheDistanceRatherThanAveragingIntervalRates() {
        val fills = mixedFills + fill("05", 1_800L, ml = 30_000L)
        val intervals = FuelConsumptionCalculator.calculateIntervals(fills)
        assertEquals(listOf(200L, 600L), intervals.map { it.distanceKm })
        assertEquals(listOf(10.0, 5.0), intervals.map { it.consumptionL100Km })
        assertEquals(6.25, FuelConsumptionCalculator.calculateAverageL100Km(fills)!!, 0.001)
    }

    @Test
    fun volumeAndDistanceCanExceedLongAcrossIntervalsAndVolumeWithinAnInterval() {
        val records = listOf(
            fill("01", 0L), fill("02", null, full = false, ml = Long.MAX_VALUE),
            fill("03", Long.MAX_VALUE, ml = Long.MAX_VALUE),
            fill("01", 0L, vehicle = "other"),
            fill("03", Long.MAX_VALUE, vehicle = "other", ml = Long.MAX_VALUE),
        )
        val intervals = FuelConsumptionCalculator.calculateIntervals(records)
        assertEquals(listOf(0.2, 0.1), intervals.map { it.consumptionL100Km })
        assertEquals(0.15, FuelConsumptionCalculator.calculateAverageL100Km(records)!!, 1e-12)
    }

    @Test
    fun withholdsBothConflictedEndpointsOnSameDayOdometerReversalAndRecoversAtLaterCleanAnchor() {
        val base = listOf(
            fill("01", 1_000L, ml = 55_000L),
            fill("03", 1_200L, ml = 20_000L).copy(id = "march3-0900", occurredAtMinute = 540),
            fill("03", 1_100L, ml = 10_000L).copy(id = "march3-1000", occurredAtMinute = 600),
            fill("04", 1_300L, ml = 30_000L),
        )
        assertUnavailable(base)

        val withRecovery = base + fill("05", 1_700L, ml = 16_000L)
        val interval = FuelConsumptionCalculator.calculateIntervals(withRecovery).single()
        assertEquals(1_300L, interval.previousOdometerKm)
        assertEquals(1_700L, interval.currentOdometerKm)
        assertEquals(400L, interval.distanceKm)
        assertEquals(16.0, interval.fuelLiters, 0.001)
        assertEquals(4.0, interval.consumptionL100Km, 0.001)
        assertEquals(4.0, FuelConsumptionCalculator.calculateAverageL100Km(withRecovery)!!, 0.001)
    }

    @Test
    fun isolatesAdjacentValidIntervalsBeforeAndAfterReversedChronology() {
        val records = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", 1_200L, ml = 20_000L),
            fill("03", 1_400L, ml = 20_000L).copy(id = "rev-a", occurredAtMinute = 540),
            fill("03", 1_300L, ml = 10_000L).copy(id = "rev-b", occurredAtMinute = 600),
            fill("04", 1_600L, ml = 20_000L),
            fill("05", 1_800L, ml = 10_000L),
        )
        val intervals = FuelConsumptionCalculator.calculateIntervals(records.reversed())
        assertEquals(listOf(1_000L to 1_200L, 1_600L to 1_800L), intervals.map { it.previousOdometerKm to it.currentOdometerKm })
        assertEquals(listOf(10.0, 5.0), intervals.map { it.consumptionL100Km })
        // Weighted: (20 + 10) L / (200 + 200) km * 100 = 7.5 L/100 km
        assertEquals(7.5, FuelConsumptionCalculator.calculateAverageL100Km(records)!!, 0.001)
    }

    @Test
    fun handlesMixedTimedAndUntimedSameDayPurchasesAndIdenticalMinutePartials() {
        // Same-minute interior partials with valid bounding full tanks are allowed.
        val sameMinutePartials = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", 1_050L, full = false, ml = 5_000L).copy(id = "p1", occurredAtMinute = 600),
            fill("02", 1_100L, full = false, ml = 5_000L).copy(id = "p2", occurredAtMinute = 600),
            fill("03", 1_200L, ml = 10_000L),
        )
        assertSingleInterval(sameMinutePartials.reversed(), 10.0, 20.0)

        // Same-day untimed + reversed timed partials must invalidate the enclosing interval.
        val reversedTimedWithUntimed = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", 1_150L, full = false, ml = 5_000L).copy(id = "p1", occurredAtMinute = 540),
            fill("02", 1_100L, full = false, ml = 5_000L).copy(id = "p2", occurredAtMinute = 600),
            fill("02", null, full = false, ml = 5_000L).copy(id = "p3", occurredAtMinute = null),
            fill("03", 1_200L, ml = 10_000L),
        )
        assertUnavailable(reversedTimedWithUntimed)

        // Same-day untimed full tank with a higher reading than next day's full tank invalidates next day's anchor too.
        val untimedHighFull = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", 1_500L, full = true, ml = 20_000L).copy(id = "u-full", occurredAtMinute = null),
            fill("02", null, full = false, ml = 5_000L).copy(id = "u-part", occurredAtMinute = null),
            fill("03", 1_400L, full = true, ml = 10_000L),
            fill("04", 1_600L, full = true, ml = 10_000L),
        )
        assertUnavailable(untimedHighFull)
    }

    @Test
    fun verifiesM201bFixturesAThroughGThroughBothApis() {
        // A: 10 L partial and 10 L closing over 200 km -> 10.0
        val fixtureA = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", null, full = false, ml = 10_000L),
            fill("03", 1_200L, ml = 10_000L),
        )
        assertSingleInterval(fixtureA, 10.0, 20.0)

        // B: Unknown-volume partial -> Unavailable
        val fixtureB = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", null, full = false, ml = null),
            fill("03", 1_200L, ml = 10_000L),
        )
        assertUnavailable(fixtureB)

        // C: Unknown-volume closing full tank -> Unavailable
        val fixtureC = listOf(
            fill("01", 1_000L, ml = 40_000L),
            fill("02", 1_200L, ml = null),
        )
        assertUnavailable(fixtureC)

        // D: Unknown-volume opening, two known 10 L purchases over 200 km -> 10.0
        val fixtureD = listOf(
            fill("01", 1_000L, ml = null),
            fill("02", null, full = false, ml = 10_000L),
            fill("03", 1_200L, ml = 10_000L),
        )
        assertSingleInterval(fixtureD, 10.0, 20.0)

        // E: Complete the historical partial to 10 L -> Unavailable -> 10.0
        assertUnavailable(fixtureB)
        val fixtureECompleted = fixtureB.map { if (!it.isFullTank) it.copy(fuelVolumeMl = 10_000L) else it }
        assertSingleInterval(fixtureECompleted, 10.0, 20.0)

        // F: Unsupported interval and a clean 8 L over 200 km -> Only 4.0
        val fixtureF = fixtureB + fill("04", 1_400L, ml = 8_000L)
        assertSingleInterval(fixtureF, 4.0, 8.0)

        // G: Add an unknown-volume purchase on another vehicle to A -> A remains 10.0
        val fixtureG = fixtureA + fill("02", 5_000L, ml = null, vehicle = "other")
        assertSingleInterval(fixtureG, 10.0, 20.0, vehicle = "vehicle")
        assertUnavailable(fixtureG.filter { it.vehicleId == "other" })
    }

    @Test
    fun calculateDatedIntervalsMatchesCalculateIntervalsAndCapturesClosingMetadata() {
        val timedOpening = opening.copy(id = "open-1", occurredAtMinute = 480, amountRials = 600_000L)
        val timedPartial = partial.copy(id = "part-1", occurredAtMinute = 510, amountRials = 150_000L)
        val timedClosing = closing.copy(
            id = "close-1",
            occurredAtMinute = 540,
            amountRials = 300_000L,
            fuelUnitPriceRialsPerLiter = 30_000L,
        )
        val entries = listOf(timedClosing, timedPartial, timedOpening)
        val dated = FuelConsumptionCalculator.calculateDatedIntervals(entries)
        assertEquals(FuelConsumptionCalculator.calculateIntervals(entries), dated.map { it.interval })
        val item = dated.single()
        assertEquals(timedClosing.occurredOn, item.occurredOn)
        assertEquals(540, item.occurredAtMinute)
        assertEquals("close-1", item.closingEntryId)
        assertEquals(450_000L, item.fuelCostRials)
        assertEquals(30_000L, item.unitPriceRialsPerLiter)
    }

    @Test
    fun datedIntervalAccumulatesPartialAndClosingFuelCostsExcludingOpening() {
        val entries = listOf(
            opening.copy(amountRials = 600_000L),
            partial.copy(amountRials = 150_000L),
            fill("03", null, full = true, ml = 5_000L).copy(amountRials = 100_000L),
            closing.copy(amountRials = 300_000L, fuelUnitPriceRialsPerLiter = 25_000L),
        )
        val dated = FuelConsumptionCalculator.calculateDatedIntervals(entries).single()
        assertEquals(550_000L, dated.fuelCostRials)
        assertEquals(25_000L, dated.unitPriceRialsPerLiter)
    }

    @Test
    fun datedIntervalWithholdsFuelCostWhenAnyFillInIntervalLacksValidAmountWithoutDroppingInterval() {
        val entries = listOf(
            opening.copy(amountRials = 600_000L),
            partial.copy(amountRials = null),
            closing.copy(amountRials = 300_000L, fuelVolumeMl = 10_000L, fuelUnitPriceRialsPerLiter = 30_000L),
            fill("05", 1_400L, ml = 10_000L).copy(amountRials = 300_000L, fuelUnitPriceRialsPerLiter = 30_000L),
        )
        val dated = FuelConsumptionCalculator.calculateDatedIntervals(entries)
        assertEquals(FuelConsumptionCalculator.calculateIntervals(entries), dated.map { it.interval })
        assertEquals(2, dated.size)
        assertNull(dated[0].fuelCostRials)
        assertEquals(30_000L, dated[0].unitPriceRialsPerLiter)
        assertEquals(300_000L, dated[1].fuelCostRials)
    }

    @Test
    fun datedIntervalPrefersExplicitUnitPriceOverAmountDivisionAndFallsBackSafely() {
        val a = listOf(
            opening,
            closing.copy(amountRials = 3_000_001L, fuelVolumeMl = 20_000L, fuelUnitPriceRialsPerLiter = 15_000L),
        )
        assertEquals(15_000L, FuelConsumptionCalculator.calculateDatedIntervals(a).single().unitPriceRialsPerLiter)

        val b = listOf(
            opening,
            closing.copy(amountRials = 973_500L, fuelVolumeMl = 32_450L, fuelUnitPriceRialsPerLiter = null),
        )
        assertEquals(30_000L, FuelConsumptionCalculator.calculateDatedIntervals(b).single().unitPriceRialsPerLiter)

        val c = listOf(
            opening,
            closing.copy(amountRials = null, fuelVolumeMl = 20_000L, fuelUnitPriceRialsPerLiter = null),
        )
        assertNull(FuelConsumptionCalculator.calculateDatedIntervals(c).single().unitPriceRialsPerLiter)
    }

    @Test
    fun datedIntervalHandlesOverflowAndSubRialUnitPriceWithoutCrashing() {
        val costOverflow = listOf(
            opening,
            partial.copy(linkedOdometerKm = null, amountRials = Long.MAX_VALUE),
            closing.copy(amountRials = 100L, fuelUnitPriceRialsPerLiter = 30_000L),
        )
        val overflowDated = FuelConsumptionCalculator.calculateDatedIntervals(costOverflow).single()
        assertEquals(200L, overflowDated.interval.distanceKm)
        assertNull(overflowDated.fuelCostRials)

        val priceOverflow = listOf(
            opening,
            closing.copy(amountRials = Long.MAX_VALUE, fuelVolumeMl = 1L, fuelUnitPriceRialsPerLiter = null),
        )
        assertNull(FuelConsumptionCalculator.calculateDatedIntervals(priceOverflow).single().unitPriceRialsPerLiter)

        val subRial = listOf(
            opening,
            closing.copy(amountRials = 1L, fuelVolumeMl = 2_000L, fuelUnitPriceRialsPerLiter = null),
        )
        assertNull(FuelConsumptionCalculator.calculateDatedIntervals(subRial).single().unitPriceRialsPerLiter)
    }

    @Test
    fun datedIntervalNormalizesOutOfRangeMinuteAndPreservesSameDayOrdering() {
        val sameDay = listOf(
            opening.copy(occurredOn = "2026-03-03", occurredAtMinute = 540, amountRials = 400_000L),
            partial.copy(occurredOn = "2026-03-03", linkedOdometerKm = null, occurredAtMinute = 600, amountRials = 100_000L),
            closing.copy(occurredOn = "2026-03-03", occurredAtMinute = 660, amountRials = 200_000L),
            fill("04", 1_300L).copy(amountRials = 100_000L),
            fill("05", 1_250L).copy(amountRials = 100_000L),
            fill("06", 1_400L).copy(occurredAtMinute = 1440, amountRials = 350_000L),
            fill("07", 1_600L).copy(occurredAtMinute = 700, amountRials = 250_000L),
        )
        val dated = FuelConsumptionCalculator.calculateDatedIntervals(sameDay)
        assertEquals(FuelConsumptionCalculator.calculateIntervals(sameDay), dated.map { it.interval })
        assertEquals(2, dated.size)
        assertEquals(660, dated[0].occurredAtMinute)
        assertEquals(300_000L, dated[0].fuelCostRials)
        assertEquals(700, dated[1].occurredAtMinute)
        assertEquals(250_000L, dated[1].fuelCostRials)

        val equalOdometerRecovery = listOf(
            opening.copy(amountRials = 400_000L),
            fill("02", 1_000L).copy(amountRials = 999_999L),
            fill("03", 1_200L).copy(occurredAtMinute = 1440, amountRials = 200_000L),
        )
        val singleDated = FuelConsumptionCalculator.calculateDatedIntervals(equalOdometerRecovery).single()
        assertEquals(200L, singleDated.interval.distanceKm)
        assertEquals(200_000L, singleDated.fuelCostRials)
        assertNull(singleDated.occurredAtMinute)
    }

    @Test
    fun datedIntervalIsolatesVehiclesAndIgnoresNonFuelEntries() {
        val otherOpening = fill("02", 5_000L, vehicle = "other").copy(amountRials = 400_000L)
        val otherClosing = fill("03", 5_100L, vehicle = "other", ml = 20_000L).copy(amountRials = 600_000L)
        val service = fill("03", null, ml = null).copy(category = "repair", amountRials = 900_000L)
        val records = listOf(otherOpening, opening.copy(amountRials = 300_000L), service, otherClosing, closing.copy(amountRials = 250_000L))
        assertEquals(
            FuelConsumptionCalculator.calculateIntervals(records, "vehicle"),
            FuelConsumptionCalculator.calculateDatedIntervals(records, "vehicle").map { it.interval },
        )
        assertEquals(
            250_000L,
            FuelConsumptionCalculator.calculateDatedIntervals(records, "vehicle").single().fuelCostRials,
        )
        assertEquals(
            FuelConsumptionCalculator.calculateIntervals(records),
            FuelConsumptionCalculator.calculateDatedIntervals(records).map { it.interval },
        )
    }

    private fun assertSingleInterval(
        entries: List<HistoryEntry>,
        rate: Double,
        liters: Double,
        vehicle: String? = null,
    ) {
        val interval = FuelConsumptionCalculator.calculateIntervals(entries, vehicle).single()
        assertEquals(rate, interval.consumptionL100Km, 0.001)
        assertEquals(liters, interval.fuelLiters, 0.001)
        assertEquals(rate, FuelConsumptionCalculator.calculateAverageL100Km(entries, vehicle)!!, 0.001)
    }

    private fun assertUnavailable(entries: List<HistoryEntry>) {
        assertTrue(FuelConsumptionCalculator.calculateIntervals(entries).isEmpty())
        assertNull(FuelConsumptionCalculator.calculateAverageL100Km(entries))
    }

    private fun fill(
        day: String,
        km: Long?,
        full: Boolean = true,
        ml: Long? = 10_000L,
        vehicle: String = "vehicle",
    ) = HistoryEntry(
        id = "$vehicle-$day",
        vehicleId = vehicle,
        category = "fuel",
        occurredOn = "2026-03-$day",
        createdAtEpochMillis = 1L,
        notes = null,
        amountRials = 1_200_001L,
        fuelVolumeMl = ml,
        linkedOdometerKm = km,
        isFullTank = full,
    )
}
