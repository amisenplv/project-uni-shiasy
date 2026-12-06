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
