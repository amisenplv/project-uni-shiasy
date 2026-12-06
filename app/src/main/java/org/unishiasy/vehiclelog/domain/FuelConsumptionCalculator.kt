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
        measuredIntervals(entries, targetVehicleId).map { interval ->
            FuelConsumptionInterval(
                previousOdometerKm = interval.openingKm,
                currentOdometerKm = interval.closingKm,
                distanceKm = interval.distanceKm,
                fuelLiters = interval.fuelMl.toDouble() / 1_000.0,
                consumptionL100Km = consumptionL100Km(interval.fuelMl, interval.distanceKm.toDouble()),
            )
        }.toList()

    private data class MeasuredInterval(
        val openingKm: Long,
        val closingKm: Long,
        val fuelMl: BigInteger,
    ) {
        val distanceKm: Long get() = closingKm - openingKm
    }

    private fun measuredIntervals(
        entries: List<HistoryEntry>,
        targetVehicleId: String?,
    ): Sequence<MeasuredInterval> =
        entries.filter { entry ->
            (targetVehicleId == null || entry.vehicleId == targetVehicleId) &&
                (entry.category.isEmpty() || entry.category.equals("fuel", ignoreCase = true))
        }.groupBy { it.vehicleId }.values.asSequence().flatMap(::measureVehicle)

    private fun measureVehicle(entries: List<HistoryEntry>): Sequence<MeasuredInterval> = sequence {
        // A purchase without a valid date might belong to any interval for this vehicle.
        if (entries.any { !isValidOccurrenceDate(it.occurredOn) }) return@sequence

        var openingKm: Long? = null
        var lastKm = 0L
        var fuelMl = BigInteger.ZERO
        var supported = true

        for (group in occurrenceGroups(entries)) {
            val anchors = group.filter { it.isFullTank && it.linkedOdometerKm?.let { km -> km >= 0 } == true }
            if (group.size > 1 && anchors.isNotEmpty()) {
                // A purchase could fall on either side of this full-tank boundary.
                openingKm = null
                continue
            }

            val closingKm = anchors.singleOrNull()?.linkedOdometerKm
            val startKm = openingKm
            if (startKm != null && supported) {
                val readings = group.mapNotNull { it.linkedOdometerKm }
                supported = readings.all { it >= lastKm } && !reversesKnownMinutes(group)
                lastKm = readings.maxOrNull() ?: lastKm

                for (entry in group) {
                    val volume = entry.fuelVolumeMl
                    if (volume == null || volume <= 0) {
                        supported = false
                        break
                    }
                    fuelMl += BigInteger.valueOf(volume)
                }
                if (supported && closingKm != null && closingKm > startKm) {
                    yield(MeasuredInterval(startKm, closingKm, fuelMl))
                }
            }

            if (closingKm != null) {
                // A full tank establishes a new starting point even when its purchase volume is unknown.
                openingKm = closingKm
                lastKm = closingKm
                fuelMl = BigInteger.ZERO
                supported = true
            }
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
