package org.unishiasy.vehiclelog.domain

import java.math.BigInteger
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity

class VehicleStatisticsTest {
    private val today = LocalDate.of(2026, 5, 5) // 1405/02/15

    @Test
    fun emptyAndSingleEntryVehiclesProduceSafeNullsAndZeros() {
        val empty = VehicleStatisticsCalculator.calculate(emptyList(), emptyList(), today, "v1")
        assertNull(empty.homeFuelSummary.averageConsumptionL100Km)
        assertNull(empty.homeFuelSummary.latestConsumptionL100Km)
        assertNull(empty.homeFuelSummary.deltaFromAverageL100Km)
        assertNull(empty.homeFuelSummary.deltaPercentFromAverage)
        assertNull(empty.homeFuelSummary.latestTrendChangePercent)
        assertNull(empty.homeFuelSummary.latestUnitPriceRialsPerLiter)
        assertNull(empty.homeFuelSummary.latestUnitPriceOccurredOn)
        assertTrue(empty.homeFuelSummary.sparklinePoints.isEmpty())
        assertEquals(0, empty.fillUpStats.allTime.count)
        assertEquals(BigInteger.ZERO, empty.costStats.totalRials)
        assertNull(empty.costStats.averageCostPerKmToman)
        assertNull(empty.costStats.lowestBillRials)
        assertNull(empty.costStats.highestBillRials)
        assertNull(empty.costStats.dailyAverageRials)
        assertNull(empty.costStats.monthlyAverageRials)
        assertNull(empty.monthlyComparison.deltaPercent)
        assertNull(empty.chartData(StatisticsTimeframe.ALL_TIME).averageConsumptionL100Km)
        assertNull(empty.distanceStats.totalTrackedDistanceKm)
        assertNull(empty.distanceStats.latestOdometerKm)
        assertNull(empty.distanceStats.dailyAverageKm)
        assertNull(empty.distanceStats.monthlyAverageKm)
        assertEquals(0, empty.unassignedEntryCount)

        val singleEntry = fuel("e1", "2026-05-01", 300_000L, 10_000L, 10_000L, unitPrice = 30_000L)
        val singleReading = reading("r1", "2026-05-01", 10_000L, entryId = "e1")
        val single = VehicleStatisticsCalculator.calculate(listOf(singleEntry), listOf(singleReading), today, "v1")
        assertNull(single.distanceStats.totalTrackedDistanceKm)
        assertEquals(10_000L, single.distanceStats.latestOdometerKm)
        assertNull(single.distanceStats.dailyAverageKm)
        assertNull(single.distanceStats.monthlyAverageKm)
        assertNull(single.homeFuelSummary.averageConsumptionL100Km)
        assertNull(single.costStats.averageCostPerKmToman)
        assertEquals(BigInteger.valueOf(300_000L), single.costStats.dailyAverageRials)
        assertEquals(BigInteger.valueOf(300_000L), single.costStats.monthlyAverageRials)
        assertEquals(BigInteger.valueOf(300_000L), single.monthlyComparison.deltaRials)
        assertNull(single.monthlyComparison.deltaPercent)
        assertNull(single.chartData(StatisticsTimeframe.ALL_TIME).averageConsumptionL100Km)
        assertEquals(30_000L, single.homeFuelSummary.latestUnitPriceRialsPerLiter)
        assertEquals("2026-05-01", single.homeFuelSummary.latestUnitPriceOccurredOn)
    }

    @Test
    fun handlesUnpricedServicesAndAmountOnlyFuelEntries() {
        val entries = listOf(
            entry("rep1", "repair", "2026-04-10", amountRials = null),
            entry("part1", "parts", "2026-04-12", amountRials = 500_000L),
            fuel("f1", "2026-05-01", amountRials = 480_000L, volumeMl = null, km = null),
            fuel("f2", "2026-05-02", amountRials = 600_000L, volumeMl = 20_000L, km = 12_000L),
        )
        val stats = VehicleStatisticsCalculator.calculate(entries, emptyList(), today, "v1")

        assertEquals(1, stats.costStats.unpricedEntryCount)
        assertEquals(3, stats.costStats.pricedEntryCount)
        assertEquals(BigInteger.valueOf(1_580_000L), stats.costStats.totalRials)
        assertEquals(480_000L, stats.costStats.lowestBillRials)
        assertEquals(600_000L, stats.costStats.highestBillRials)

        assertEquals(2, stats.fillUpStats.allTime.count)
        assertEquals(1, stats.fillUpStats.allTime.knownVolumeCount)
        assertEquals(20.0, stats.fillUpStats.allTime.totalLiters, 0.001)
        assertEquals(20.0, stats.fillUpStats.minVolumeLiters!!, 0.001)
        assertEquals(20.0, stats.fillUpStats.maxVolumeLiters!!, 0.001)
        assertEquals(30_000L, stats.fillUpStats.latestUnitPriceRialsPerLiter)
    }

    @Test
    fun aggregatesLongMaxValueBillsWithoutOverflow() {
        val entries = listOf(
            entry("e1", "repair", "2026-04-05", amountRials = Long.MAX_VALUE),
            entry("e2", "parts", "2026-05-01", amountRials = Long.MAX_VALUE),
        )
        val readings = listOf(
            reading("r1", "2026-04-05", 10_000L),
            reading("r2", "2026-05-01", 11_000L),
        )
        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, "v1")
        val expectedSum = BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(2))
        assertEquals(expectedSum, stats.costStats.totalRials)
        assertEquals(1_000L, stats.distanceStats.totalTrackedDistanceKm)
        val expectedCostPerKm = expectedSum.toDouble() / 10.0 / 1_000.0
        val avgCost = stats.costStats.averageCostPerKmToman!!
        assertEquals(expectedCostPerKm, avgCost, expectedCostPerKm * 1e-9)
        assertTrue(avgCost.isFinite())
    }

    @Test
    fun computesAnchorBeforePeriodDistanceConsistentlyAcrossPeriods() {
        // 1404/12: 2026-03-01 = 10,000, 2026-03-15 = 10,500 (500 km)
        // 1405/01: 2026-04-10 = 11,200 (single reading -> uses 10,500 anchor = 700 km)
        // 1405/02: 2026-05-01 = 11,500 (standalone), 2026-05-04 = 12,000 (linked) -> 12,000 - 11,200 = 800 km
        val readings = listOf(
            reading("r1", "2026-03-01", 10_000L),
            reading("r2", "2026-03-15", 10_500L),
            reading("r3", "2026-04-10", 11_200L),
            reading("r4", "2026-05-01", 11_500L),
            reading("r5", "2026-05-04", 12_000L, entryId = "e1"),
        )
        val stats = VehicleStatisticsCalculator.calculate(emptyList(), readings, today, "v1")

        assertEquals(2_000L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(12_000L, stats.distanceStats.latestOdometerKm)
        assertEquals(700L, stats.distanceStats.previousMonthDistanceKm)
        assertEquals(800L, stats.distanceStats.thisMonthDistanceKm)
        assertEquals(1_500L, stats.distanceStats.ytdDistanceKm)
        assertEquals(500L, stats.distanceStats.previousYearDistanceKm)
        assertEquals(2_000.0 / 64.0, stats.distanceStats.dailyAverageKm!!, 1e-6)
        assertEquals(2_000.0 / 3.0, stats.distanceStats.monthlyAverageKm!!, 1e-6)
        assertEquals(
            VehicleStatisticsCalculator.calculatePeriodDistanceKm(readings, JalaliDates.yearRange(1405)!!, "v1"),
            stats.distanceStats.ytdDistanceKm,
        )
    }

    @Test
    fun computesMonthlyComparisonAndTimeframeChartsWithLeapEsfand() {
        // 1403/12/30 = 2025-03-20 (leap)
        // 1404/12/29 = 2026-03-20 (common)
        // 1405/01 = 2026-03-21 .. 2026-04-20
        // 1405/02 = 2026-04-21 .. 2026-05-21
        val entries = listOf(
            fuel("f0", "2025-03-20", 300_000L, 10_000L, 1_000L, unitPrice = 30_000L),
            fuel("f1", "2026-03-20", 600_000L, 20_000L, 1_200L, unitPrice = 30_000L),
            fuel("f2", "2026-04-05", 450_000L, 15_000L, 1_400L, unitPrice = 30_000L),
            entry("o1", "repair", "2026-04-10", 250_000L),
            fuel("f3", "2026-05-01", 720_000L, 24_000L, 1_800L, unitPrice = 30_000L),
            entry("o2", "oil_change", "2026-05-03", 1_000_000L),
        )
        val readings = listOf(
            reading("r0", "2025-03-20", 1_000L, "f0"),
            reading("r1", "2026-03-20", 1_200L, "f1"),
            reading("r2", "2026-04-05", 1_400L, "f2"),
            reading("r3", "2026-05-01", 1_800L, "f3"),
        )

        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, "v1")
        val cmp = stats.monthlyComparison
        assertEquals(JalaliMonth(1405, 2), cmp.currentMonth?.month)
        assertEquals(BigInteger.valueOf(720_000L), cmp.currentMonth?.fuelRials)
        assertEquals(BigInteger.valueOf(1_000_000L), cmp.currentMonth?.otherRials)
        assertEquals(BigInteger.valueOf(1_720_000L), cmp.currentMonth?.totalRials)

        assertEquals(JalaliMonth(1405, 1), cmp.previousMonth?.month)
        assertEquals(BigInteger.valueOf(450_000L), cmp.previousMonth?.fuelRials)
        assertEquals(BigInteger.valueOf(250_000L), cmp.previousMonth?.otherRials)
        assertEquals(BigInteger.valueOf(700_000L), cmp.previousMonth?.totalRials)
        assertEquals(BigInteger.valueOf(1_020_000L), cmp.deltaRials)
        assertEquals((1_020_000.0 / 700_000.0) * 100.0, cmp.deltaPercent!!, 1e-6)

        assertEquals(BigInteger.valueOf(3_320_000L), stats.costStats.totalRials)
        assertEquals(BigInteger.valueOf(2_420_000L), stats.costStats.ytdRials)
        assertEquals(BigInteger.valueOf(600_000L), stats.costStats.previousYearRials)
        assertEquals(BigInteger.valueOf(1_720_000L), stats.costStats.thisMonthRials)
        assertEquals(BigInteger.valueOf(700_000L), stats.costStats.previousMonthRials)
        assertEquals(BigInteger.valueOf(8_117L), stats.costStats.dailyAverageRials)
        assertEquals(BigInteger.valueOf(221_333L), stats.costStats.monthlyAverageRials)

        assertEquals(4, stats.fillUpStats.allTime.count)
        assertEquals(69.0, stats.fillUpStats.allTime.totalLiters, 0.001)
        assertEquals(2, stats.fillUpStats.thisYear.count)
        assertEquals(39.0, stats.fillUpStats.thisYear.totalLiters, 0.001)
        assertEquals(1, stats.fillUpStats.previousYear.count)
        assertEquals(20.0, stats.fillUpStats.previousYear.totalLiters, 0.001)
        assertEquals(1, stats.fillUpStats.thisMonth.count)
        assertEquals(24.0, stats.fillUpStats.thisMonth.totalLiters, 0.001)
        assertEquals(1, stats.fillUpStats.previousMonth.count)
        assertEquals(15.0, stats.fillUpStats.previousMonth.totalLiters, 0.001)
        assertEquals(7.375, stats.fillUpStats.averageConsumptionL100Km!!, 1e-6)
        assertEquals(6.0, stats.fillUpStats.bestConsumptionL100Km!!, 1e-6)
        assertEquals(10.0, stats.fillUpStats.worstConsumptionL100Km!!, 1e-6)

        // Best & worst Cost/km across active priced months with tracked distance:
        // 1404/12: 600,000 Rials = 60,000 Toman / 200 km = 300 Toman/km
        // 1405/01: 700,000 Rials = 70,000 Toman / 200 km = 350 Toman/km
        // 1405/02: 1,720,000 Rials = 172,000 Toman / 400 km = 430 Toman/km
        assertEquals(300.0, stats.costStats.bestCostPerKmToman!!, 0.001)
        assertEquals(430.0, stats.costStats.worstCostPerKmToman!!, 0.001)

        val allTime = stats.chartData(StatisticsTimeframe.ALL_TIME)
        assertEquals(3, allTime.consumptionPoints.size)
        assertEquals(4, allTime.monthlySpendingBars.size)
        assertEquals(4, allTime.fuelPricePoints.size)
        assertEquals(7.375, allTime.averageConsumptionL100Km!!, 1e-6)

        val thisYear = stats.chartData(StatisticsTimeframe.THIS_YEAR)
        assertEquals(2, thisYear.consumptionPoints.size)
        assertEquals(2, thisYear.monthlySpendingBars.size)
        assertEquals(2, thisYear.fuelPricePoints.size)
        assertEquals(6.5, thisYear.averageConsumptionL100Km!!, 1e-6)

        val prevYear = stats.chartData(StatisticsTimeframe.PREVIOUS_YEAR)
        assertEquals(1, prevYear.consumptionPoints.size)
        assertEquals(1, prevYear.monthlySpendingBars.size)
        assertEquals(1, prevYear.fuelPricePoints.size)
        assertEquals(10.0, prevYear.averageConsumptionL100Km!!, 1e-6)

        val lastSix = stats.chartData(StatisticsTimeframe.LAST_6_MONTHS)
        assertEquals(3, lastSix.consumptionPoints.size)
        assertEquals(3, lastSix.monthlySpendingBars.size)
        assertEquals(3, lastSix.fuelPricePoints.size)
        assertEquals(7.375, lastSix.averageConsumptionL100Km!!, 1e-6)
    }

    @Test
    fun skipsOutOfRangeAndInvalidDatesWithoutCrashing() {
        val entries = listOf(
            entry("bad1", "repair", "1921-03-20", 100_000L),
            entry("bad2", "repair", "2120-03-21", 100_000L),
            entry("bad3", "repair", "2026-02-30", 100_000L),
            fuel("ok1", "2026-04-05", 300_000L, 10_000L, 1_000L, unitPrice = 30_000L),
        )
        val readings = listOf(
            reading("rBad1", "1921-03-20", 500L),
            reading("rBad2", "2026-02-30", 600L),
            reading("rOk1", "2026-04-05", 1_000L, "ok1"),
            reading("rOk2", "2026-05-01", 1_500L),
        )

        val outOfRangeToday = LocalDate.of(2120, 3, 21)
        val stats = VehicleStatisticsCalculator.calculate(entries, readings, outOfRangeToday, "v1")
        assertEquals(3, stats.unassignedEntryCount)
        assertEquals(BigInteger.valueOf(300_000L), stats.costStats.totalRials)
        assertEquals(BigInteger.ZERO, stats.costStats.ytdRials)
        assertEquals(500L, stats.distanceStats.totalTrackedDistanceKm)
        assertNull(stats.distanceStats.ytdDistanceKm)
        assertNull(stats.monthlyComparison.currentMonth)
        assertTrue(stats.chartData(StatisticsTimeframe.THIS_YEAR).monthlySpendingBars.isEmpty())
        assertEquals(1, stats.chartData(StatisticsTimeframe.ALL_TIME).monthlySpendingBars.size)
    }

    @Test
    fun capsHomeSparklineAt12AndComputesCostPerKmHelperSafely() {
        val entries = (0..13).map { idx ->
            val day = (idx + 1).toString().padStart(2, '0')
            fuel("f$idx", "2026-04-$day", 300_000L, 10_000L + idx * 1_000L, 1_000L + idx * 100L)
        }
        val stats = VehicleStatisticsCalculator.calculate(entries, emptyList(), today, "v1")
        assertEquals(12, stats.homeFuelSummary.sparklinePoints.size)
        assertNull(VehicleStatisticsCalculator.calculateCostPerKmToman(BigInteger.valueOf(100_000L), null))
        assertNull(VehicleStatisticsCalculator.calculateCostPerKmToman(BigInteger.valueOf(100_000L), 0L))
        assertNull(VehicleStatisticsCalculator.calculateCostPerKmToman(BigInteger.ZERO, 100L))
        assertEquals(100.0, VehicleStatisticsCalculator.calculateCostPerKmToman(BigInteger.valueOf(100_000L), 100L)!!, 0.001)
    }

    @Test
    fun computesDistinctUnitPricesAndNegativeOrNullMonthlyDeltaPercent() {
        val decreasingEntries = listOf(
            fuel("f1", "2026-04-05", 250_000L, 10_000L, 1_000L),
            entry("o1", "repair", "2026-04-10", 750_000L),
            fuel("f2", "2026-04-25", 350_000L, 10_000L, 1_200L, unitPrice = 35_000L),
            fuel("f3", "2026-05-02", 300_000L, 10_000L, 1_400L, unitPrice = 30_000L),
        )
        val decreasingStats = VehicleStatisticsCalculator.calculate(decreasingEntries, emptyList(), today, "v1")
        assertEquals(25_000L, decreasingStats.fillUpStats.minUnitPriceRialsPerLiter)
        assertEquals(35_000L, decreasingStats.fillUpStats.maxUnitPriceRialsPerLiter)
        assertEquals(30_000L, decreasingStats.fillUpStats.latestUnitPriceRialsPerLiter)
        assertEquals(BigInteger.valueOf(-350_000L), decreasingStats.monthlyComparison.deltaRials)
        assertEquals(-35.0, decreasingStats.monthlyComparison.deltaPercent!!, 1e-6)
        assertNull(decreasingStats.chartData(StatisticsTimeframe.PREVIOUS_YEAR).averageConsumptionL100Km)

        val zeroPrevMonthEntries = listOf(
            entry("prevUnpriced", "repair", "2026-04-05", amountRials = null),
            entry("curPriced", "repair", "2026-05-01", amountRials = 500_000L),
        )
        val zeroPrevStats = VehicleStatisticsCalculator.calculate(zeroPrevMonthEntries, emptyList(), today, "v1")
        assertEquals(BigInteger.valueOf(500_000L), zeroPrevStats.monthlyComparison.deltaRials)
        assertNull(zeroPrevStats.monthlyComparison.deltaPercent)
    }

    @Test
    fun skipsZeroAndNullDistanceMonthsForBestWorstCostPerKm() {
        val entries = listOf(
            entry("e1", "repair", "2026-03-01", 300_000L),
            entry("e2", "repair", "2026-04-10", 500_000L),
            entry("e3", "repair", "2026-05-01", 400_000L),
        )
        val readings = listOf(
            reading("r1", "2026-03-01", 10_000L),
            reading("r2", "2026-04-05", 10_000L),
            reading("r3", "2026-04-15", 10_000L),
            reading("r4", "2026-05-01", 10_200L),
        )
        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, "v1")
        assertEquals(200L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(600.0, stats.costStats.averageCostPerKmToman!!, 1e-6)
        assertEquals(200.0, stats.costStats.bestCostPerKmToman!!, 1e-6)
        assertEquals(200.0, stats.costStats.worstCostPerKmToman!!, 1e-6)
    }

    @Test
    fun handlesNonMonotonicOdometerReadingsSafely() {
        val entries = listOf(
            fuel("f1", "2026-04-05", 300_000L, 10_000L, 10_500L),
            fuel("f2", "2026-05-01", 300_000L, 10_000L, 10_000L),
        )
        val readings = listOf(
            reading("r1", "2026-04-05", 10_500L, "f1"),
            reading("r2", "2026-05-01", 10_000L, "f2"),
        )
        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, "v1")
        assertEquals(0L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(10_000L, stats.distanceStats.latestOdometerKm)
        assertEquals(0L, stats.distanceStats.thisMonthDistanceKm)
        assertNull(stats.costStats.averageCostPerKmToman)
        assertNull(stats.costStats.bestCostPerKmToman)
        assertNull(stats.costStats.worstCostPerKmToman)
        assertNull(stats.homeFuelSummary.averageConsumptionL100Km)
        assertNull(stats.fillUpStats.bestConsumptionL100Km)
    }

    @Test
    fun aggregatesMultipleVehiclesWhenTargetVehicleIdIsNull() {
        val entries = listOf(
            fuel("v1_f1", "2026-04-05", 300_000L, 10_000L, 1_000L, unitPrice = 30_000L, vehicleId = "v1"),
            fuel("v1_f2", "2026-05-01", 450_000L, 15_000L, 1_250L, unitPrice = 30_000L, vehicleId = "v1"),
            fuel("v2_f1", "2026-04-10", 600_000L, 20_000L, 50_000L, unitPrice = 30_000L, vehicleId = "v2"),
            fuel("v2_f2", "2026-05-03", 800_000L, 25_000L, 50_250L, unitPrice = 32_000L, vehicleId = "v2"),
            entry("v2_o1", "repair", "2026-05-04", 200_000L, vehicleId = "v2"),
        )
        val readings = listOf(
            reading("v1_r1", "2026-04-05", 1_000L, "v1_f1", vehicleId = "v1"),
            reading("v1_r2", "2026-05-01", 1_250L, "v1_f2", vehicleId = "v1"),
            reading("v2_r1", "2026-04-10", 50_000L, "v2_f1", vehicleId = "v2"),
            reading("v2_r2", "2026-05-03", 50_250L, "v2_f2", vehicleId = "v2"),
        )

        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, targetVehicleId = null)
        assertEquals(500L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(500L, stats.distanceStats.thisMonthDistanceKm)
        assertEquals(50_250L, stats.distanceStats.latestOdometerKm)
        assertEquals(4, stats.fillUpStats.allTime.count)
        assertEquals(70.0, stats.fillUpStats.allTime.totalLiters, 0.001)
        assertEquals(8.0, stats.fillUpStats.averageConsumptionL100Km!!, 1e-6)
        assertEquals(6.0, stats.fillUpStats.bestConsumptionL100Km!!, 1e-6)
        assertEquals(10.0, stats.fillUpStats.worstConsumptionL100Km!!, 1e-6)
        assertEquals(30_000L, stats.fillUpStats.minUnitPriceRialsPerLiter)
        assertEquals(32_000L, stats.fillUpStats.maxUnitPriceRialsPerLiter)
        assertEquals(32_000L, stats.fillUpStats.latestUnitPriceRialsPerLiter)
        assertEquals(BigInteger.valueOf(2_350_000L), stats.costStats.totalRials)
        assertEquals(BigInteger.valueOf(900_000L), stats.costStats.previousMonthRials)
        assertEquals(BigInteger.valueOf(1_450_000L), stats.costStats.thisMonthRials)
        assertEquals(470.0, stats.costStats.averageCostPerKmToman!!, 1e-6)
    }

    @Test
    fun normalizesOutOfRangeOccurredAtMinuteInSameDayPriceOrdering() {
        val entries = listOf(
            fuel(
                id = "fBadNeg",
                occurredOn = "2026-05-01",
                amountRials = 300_000L,
                volumeMl = 10_000L,
                km = null,
                unitPrice = 30_000L,
                occurredAtMinute = -5,
                createdAtEpochMillis = 50L,
            ),
            fuel(
                id = "fBadHigh",
                occurredOn = "2026-05-01",
                amountRials = 500_000L,
                volumeMl = 10_000L,
                km = null,
                unitPrice = 50_000L,
                occurredAtMinute = 1440,
                createdAtEpochMillis = 200L,
            ),
            fuel(
                id = "fValid",
                occurredOn = "2026-05-01",
                amountRials = 400_000L,
                volumeMl = 10_000L,
                km = null,
                unitPrice = 40_000L,
                occurredAtMinute = 720,
                createdAtEpochMillis = 100L,
            ),
        )
        val stats = VehicleStatisticsCalculator.calculate(entries, emptyList(), today, "v1")
        assertEquals(40_000L, stats.homeFuelSummary.latestUnitPriceRialsPerLiter)
        assertEquals(40_000L, stats.fillUpStats.latestUnitPriceRialsPerLiter)
        assertEquals(
            listOf(30_000L, 50_000L, 40_000L),
            stats.chartData(StatisticsTimeframe.ALL_TIME).fuelPricePoints.map { it.unitPriceRialsPerLiter },
        )
    }

    @Test(timeout = 5_000L)
    fun aggregatesHighCardinality1200MonthsAnd5000EntriesAccurately() {
        val entries = ArrayList<HistoryEntry>(5_000)
        val readings = ArrayList<OdometerReadingEntity>(5_000)
        var idx = 0

        for (m in 0 until 1_199) {
            val year = 1340 + m / 12
            val month = (m % 12) + 1
            for (day in intArrayOf(1, 8, 15, 22)) {
                val occurredOn = JalaliDates.toLocalDate(year, month, day)!!.toString()
                val km = 1_000L + idx * 100L
                entries.add(entry("e_$idx", "repair", occurredOn, 100_000L))
                readings.add(reading("r_$idx", occurredOn, km, entryId = "e_$idx"))
                idx++
            }
        }
        // Month 1_199 is 1439/12; 204 items across days 1..26 (<= 29)
        for (k in 0 until 204) {
            val day = (k / 8) + 1
            val occurredOn = JalaliDates.toLocalDate(1439, 12, day)!!.toString()
            val km = 1_000L + idx * 100L
            entries.add(entry("e_$idx", "repair", occurredOn, 100_000L))
            readings.add(reading("r_$idx", occurredOn, km, entryId = "e_$idx"))
            idx++
        }
        assertEquals(5_000, entries.size)

        val stats = VehicleStatisticsCalculator.calculate(entries, readings, today, "v1")
        assertEquals(BigInteger.valueOf(500_000_000L), stats.costStats.totalRials)
        assertEquals(499_900L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(1_200, stats.chartData(StatisticsTimeframe.ALL_TIME).monthlySpendingBars.size)
        assertTrue(stats.costStats.bestCostPerKmToman?.isFinite() == true)
        assertTrue(stats.costStats.worstCostPerKmToman?.isFinite() == true)
    }

    private fun fuel(
        id: String,
        occurredOn: String,
        amountRials: Long?,
        volumeMl: Long?,
        km: Long?,
        unitPrice: Long? = null,
        vehicleId: String = "v1",
        occurredAtMinute: Int? = null,
        createdAtEpochMillis: Long = 1L,
    ) = HistoryEntry(
        id = id,
        vehicleId = vehicleId,
        category = "fuel",
        occurredOn = occurredOn,
        occurredAtMinute = occurredAtMinute,
        createdAtEpochMillis = createdAtEpochMillis,
        notes = null,
        amountRials = amountRials,
        fuelVolumeMl = volumeMl,
        linkedOdometerKm = km,
        isFullTank = true,
        fuelUnitPriceRialsPerLiter = unitPrice,
    )

    private fun entry(
        id: String,
        category: String,
        occurredOn: String,
        amountRials: Long?,
        vehicleId: String = "v1",
    ) = HistoryEntry(
        id = id,
        vehicleId = vehicleId,
        category = category,
        occurredOn = occurredOn,
        createdAtEpochMillis = 1L,
        notes = null,
        amountRials = amountRials,
        fuelVolumeMl = null,
        linkedOdometerKm = null,
    )

    private fun reading(
        id: String,
        occurredOn: String,
        km: Long,
        entryId: String? = null,
        vehicleId: String = "v1",
    ) = OdometerReadingEntity(
        id = id,
        vehicleId = vehicleId,
        occurredOn = occurredOn,
        kilometers = km,
        entryId = entryId,
    )
}
