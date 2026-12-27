package org.unishiasy.vehiclelog.domain

import java.math.BigInteger
import org.unishiasy.vehiclelog.data.isValidOccurrenceDate
import org.unishiasy.vehiclelog.data.local.HistoryEntry

/** Consumption measured between two full-tank fills with known odometer readings. */
data class FuelConsumptionInterval(
    val previousOdometerKm: Long,
    val currentOdometerKm: Long,
    val distanceKm: Long,
    val fuelLiters: Double,
    val consumptionL100Km: Double,
)

/** Consumption interval anchored to its closing full-tank entry for dated analytics and charts. */
data class DatedFuelConsumptionInterval(
    val interval: FuelConsumptionInterval,
    val occurredOn: String,
    val occurredAtMinute: Int?,
    val closingEntryId: String,
    val fuelCostRials: Long?,
    val unitPriceRialsPerLiter: Long?,
)

object FuelConsumptionCalculator {
    /** Distance-weighted consumption across valid intervals, or null if none can be measured. */
    fun calculateAverageL100Km(
        entries: List<HistoryEntry>,
        targetVehicleId: String? = null,
    ): Double? {
        var totalFuelMl = BigInteger.ZERO
        var totalDistanceKm = BigInteger.ZERO
        for (interval in measuredIntervals(entries, targetVehicleId)) {
            totalFuelMl += interval.fuelMl
            totalDistanceKm += BigInteger.valueOf(interval.distanceKm)
        }
        if (totalDistanceKm.signum() == 0) return null
        return consumptionL100Km(totalFuelMl, totalDistanceKm.toDouble())
    }

    fun calculateIntervals(
        entries: List<HistoryEntry>,
        targetVehicleId: String? = null,
    ): List<FuelConsumptionInterval> =
        measuredIntervals(entries, targetVehicleId).map { it.toPublicInterval() }.toList()

    fun calculateDatedIntervals(
        entries: List<HistoryEntry>,
        targetVehicleId: String? = null,
    ): List<DatedFuelConsumptionInterval> =
        measuredIntervals(entries, targetVehicleId).map { it.toDatedInterval() }.toList()

    internal data class FuelConsumptionReport(
        val averageL100Km: Double?,
        val datedIntervals: List<DatedFuelConsumptionInterval>,
    )

    internal fun calculateReport(
        entries: List<HistoryEntry>,
        targetVehicleId: String? = null,
    ): FuelConsumptionReport {
        var totalFuelMl = BigInteger.ZERO
        var totalDistanceKm = BigInteger.ZERO
        val datedIntervals = mutableListOf<DatedFuelConsumptionInterval>()
        for (interval in measuredIntervals(entries, targetVehicleId)) {
            totalFuelMl += interval.fuelMl
            totalDistanceKm += BigInteger.valueOf(interval.distanceKm)
            datedIntervals.add(interval.toDatedInterval())
        }
        val averageL100Km = if (totalDistanceKm.signum() == 0) {
            null
        } else {
            consumptionL100Km(totalFuelMl, totalDistanceKm.toDouble())
        }
        return FuelConsumptionReport(
            averageL100Km = averageL100Km,
            datedIntervals = datedIntervals,
        )
    }

    private data class MeasuredInterval(
        val openingKm: Long,
        val closingKm: Long,
        val fuelMl: BigInteger,
        val occurredOn: String,
        val occurredAtMinute: Int?,
        val closingEntryId: String,
        val fuelCostRials: Long?,
        val unitPriceRialsPerLiter: Long?,
    ) {
        val distanceKm: Long get() = closingKm - openingKm

        fun toPublicInterval(): FuelConsumptionInterval = FuelConsumptionInterval(
            previousOdometerKm = openingKm,
            currentOdometerKm = closingKm,
            distanceKm = distanceKm,
            fuelLiters = fuelMl.toDouble() / 1_000.0,
            consumptionL100Km = consumptionL100Km(fuelMl, distanceKm.toDouble()),
        )

        fun toDatedInterval(): DatedFuelConsumptionInterval = DatedFuelConsumptionInterval(
            interval = toPublicInterval(),
            occurredOn = occurredOn,
            occurredAtMinute = occurredAtMinute,
            closingEntryId = closingEntryId,
            fuelCostRials = fuelCostRials,
            unitPriceRialsPerLiter = unitPriceRialsPerLiter,
        )
    }

    private fun measuredIntervals(
        entries: List<HistoryEntry>,
        targetVehicleId: String?,
    ): Sequence<MeasuredInterval> =
        entries.filter { entry ->
            (targetVehicleId == null || entry.vehicleId == targetVehicleId) &&
                (entry.category.isEmpty() || entry.category.equals("fuel", ignoreCase = true)) &&
                !entry.fuelType.equals("cng", ignoreCase = true)
        }.groupBy { it.vehicleId }.values.asSequence().flatMap(::measureVehicle)

    private fun measureVehicle(entries: List<HistoryEntry>): Sequence<MeasuredInterval> = sequence {
        // A purchase without a valid date might belong to any interval for this vehicle.
        if (entries.any { !isValidOccurrenceDate(it.occurredOn) }) return@sequence

        val groups = occurrenceGroups(entries).toList()
        val conflictedGroups = conflictedGroupFlags(groups)

        var openingKm: Long? = null
        var fuelMl = BigInteger.ZERO
        var costRials = BigInteger.ZERO
        var supported = true
        var costSupported = true

        for (index in groups.indices) {
            val group = groups[index]
            if (conflictedGroups[index]) {
                // Any reading contradicting earlier or later chronology invalidates endpoints and intervals touching it.
                openingKm = null
                fuelMl = BigInteger.ZERO
                costRials = BigInteger.ZERO
                supported = false
                costSupported = false
                continue
            }

            val anchors = group.filter { it.isFullTank && it.linkedOdometerKm?.let { km -> km >= 0 } == true }
            if (group.size > 1 && anchors.isNotEmpty()) {
                // A purchase could fall on either side of this full-tank boundary.
                openingKm = null
                fuelMl = BigInteger.ZERO
                costRials = BigInteger.ZERO
                supported = false
                costSupported = false
                continue
            }

            val closingAnchor = anchors.singleOrNull()
            val closingKm = closingAnchor?.linkedOdometerKm
            if (group.any { it.missedPreviousFillUp }) {
                // Driver indicated a missed fill-up before this entry: break the open chain so L/100km isn't skewed.
                openingKm = null
                fuelMl = BigInteger.ZERO
                costRials = BigInteger.ZERO
                supported = false
                costSupported = false
            }
            val startKm = openingKm
            if (startKm != null && supported) {
                for (entry in group) {
                    val volume = entry.fuelVolumeMl
                    if (volume == null || volume <= 0) {
                        supported = false
                        break
                    }
                    fuelMl += BigInteger.valueOf(volume)
                    if (costSupported) {
                        val amount = entry.amountRials
                        if (amount == null || amount <= 0) {
                            costSupported = false
                        } else {
                            costRials += BigInteger.valueOf(amount)
                        }
                    }
                }
                if (supported && closingKm != null && closingKm > startKm) {
                    val intervalCost = if (costSupported) {
                        try {
                            costRials.longValueExact().takeIf { it > 0L }
                        } catch (_: ArithmeticException) {
                            null
                        }
                    } else {
                        null
                    }
                    val unitPrice = Money.effectiveFuelUnitPriceRialsPerLiter(
                        explicitUnitPriceRialsPerLiter = closingAnchor.fuelUnitPriceRialsPerLiter,
                        amountRials = closingAnchor.amountRials,
                        fuelVolumeMl = closingAnchor.fuelVolumeMl,
                    )
                    yield(
                        MeasuredInterval(
                            openingKm = startKm,
                            closingKm = closingKm,
                            fuelMl = fuelMl,
                            occurredOn = closingAnchor.occurredOn,
                            occurredAtMinute = closingAnchor.knownMinute,
                            closingEntryId = closingAnchor.id,
                            fuelCostRials = intervalCost,
                            unitPriceRialsPerLiter = unitPrice,
                        ),
                    )
                }
            }

            if (closingKm != null) {
                // A full tank establishes a new starting point even when its purchase volume is unknown.
                openingKm = closingKm
                fuelMl = BigInteger.ZERO
                costRials = BigInteger.ZERO
                supported = true
                costSupported = true
            }
        }
    }

    private fun conflictedGroupFlags(groups: List<List<HistoryEntry>>): BooleanArray {
        val count = groups.size
        val hasNegative = BooleanArray(count)
        val groupMin = arrayOfNulls<Long>(count)
        val groupMax = arrayOfNulls<Long>(count)
        for (i in 0 until count) {
            val readings = groups[i].mapNotNull { it.linkedOdometerKm }
            hasNegative[i] = readings.any { it < 0 }
            val validReadings = readings.filter { it >= 0 }
            groupMin[i] = validReadings.minOrNull()
            groupMax[i] = validReadings.maxOrNull()
        }

        val prefixMaxBefore = arrayOfNulls<Long>(count)
        var runningMax: Long? = null
        for (i in 0 until count) {
            prefixMaxBefore[i] = runningMax
            val maxKm = groupMax[i]
            if (maxKm != null) {
                runningMax = if (runningMax == null) maxKm else maxOf(runningMax, maxKm)
            }
        }

        val suffixMinAfter = arrayOfNulls<Long>(count)
        var runningMin: Long? = null
        for (i in (count - 1) downTo 0) {
            suffixMinAfter[i] = runningMin
            val minKm = groupMin[i]
            if (minKm != null) {
                runningMin = if (runningMin == null) minKm else minOf(runningMin, minKm)
            }
        }

        return BooleanArray(count) { i ->
            val minKm = groupMin[i]
            val maxKm = groupMax[i]
            val beforeMax = prefixMaxBefore[i]
            val afterMin = suffixMinAfter[i]
            hasNegative[i] ||
                reversesKnownMinutes(groups[i]) ||
                (minKm != null && beforeMax != null && minKm < beforeMax) ||
                (maxKm != null && afterMin != null && maxKm > afterMin)
        }
    }

    private fun occurrenceGroups(entries: List<HistoryEntry>): Sequence<List<HistoryEntry>> =
        entries.groupBy { it.occurredOn }.toSortedMap().values.asSequence().flatMap { day ->
            val byMinute = day.groupBy { it.knownMinute }
            if (null in byMinute) {
                // An untimed purchase could have occurred anywhere on this day.
                sequenceOf(day)
            } else {
                byMinute.values.sortedBy { it.first().knownMinute }.asSequence()
            }
        }

    private fun reversesKnownMinutes(group: List<HistoryEntry>): Boolean =
        group.size > 1 && group.asSequence()
            .filter { it.knownMinute != null && it.linkedOdometerKm != null }
            // Equal-minute readings have no known order. Check only contradictions across minutes.
            .sortedWith(compareBy<HistoryEntry> { it.knownMinute }.thenBy { it.linkedOdometerKm })
            .map { checkNotNull(it.linkedOdometerKm) }
            .zipWithNext()
            .any { (previous, current) -> current < previous }

    private val HistoryEntry.knownMinute: Int?
        get() = occurredAtMinute?.takeIf { it in 0..1439 }

    private fun consumptionL100Km(fuelMl: BigInteger, distanceKm: Double): Double =
        fuelMl.toDouble() / distanceKm / 10.0
}
