package org.unishiasy.vehiclelog.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

enum class StatisticsTimeframe {
    ALL_TIME,
    THIS_YEAR,
    PREVIOUS_YEAR,
    LAST_6_MONTHS,
}

data class HomeFuelSummary(
    val averageConsumptionL100Km: Double?,
    val latestConsumptionL100Km: Double?,
    val deltaFromAverageL100Km: Double?,
    val deltaPercentFromAverage: Double?,
    val latestTrendChangePercent: Double?,
    val latestUnitPriceRialsPerLiter: Long?,
    val latestUnitPriceOccurredOn: String?,
    val sparklinePoints: List<Double>,
)

data class MonthCostBreakdown(
    val month: JalaliMonth,
    val fuelRials: BigInteger,
    val otherRials: BigInteger,
    val totalRials: BigInteger,
    val entryCount: Int,
    val unpricedEntryCount: Int,
)

data class MonthlyCostComparison(
    val currentMonth: MonthCostBreakdown?,
    val previousMonth: MonthCostBreakdown?,
    val deltaRials: BigInteger?,
    val deltaPercent: Double?,
)

data class FillUpPeriodSummary(
    val count: Int,
    val knownVolumeCount: Int,
    val totalVolumeMl: BigInteger,
) {
    val totalLiters: Double
        get() = BigDecimal(totalVolumeMl)
            .divide(BigDecimal.valueOf(1_000L), 3, RoundingMode.HALF_EVEN)
            .toDouble()
}

data class FillUpStats(
    val allTime: FillUpPeriodSummary,
    val thisYear: FillUpPeriodSummary,
    val previousYear: FillUpPeriodSummary,
    val thisMonth: FillUpPeriodSummary,
    val previousMonth: FillUpPeriodSummary,
    val minVolumeMl: Long?,
    val maxVolumeMl: Long?,
    val averageConsumptionL100Km: Double?,
    val bestConsumptionL100Km: Double?,
    val worstConsumptionL100Km: Double?,
    val minUnitPriceRialsPerLiter: Long?,
    val maxUnitPriceRialsPerLiter: Long?,
    val latestUnitPriceRialsPerLiter: Long?,
) {
    val minVolumeLiters: Double? get() = minVolumeMl?.let { it / 1_000.0 }
    val maxVolumeLiters: Double? get() = maxVolumeMl?.let { it / 1_000.0 }
}

data class CostStats(
    val totalRials: BigInteger,
    val ytdRials: BigInteger,
    val previousYearRials: BigInteger,
    val thisMonthRials: BigInteger,
    val previousMonthRials: BigInteger,
    val pricedEntryCount: Int,
    val unpricedEntryCount: Int,
    val lowestBillRials: Long?,
    val highestBillRials: Long?,
    val averageCostPerKmToman: Double?,
    val bestCostPerKmToman: Double?,
    val worstCostPerKmToman: Double?,
    val dailyAverageRials: BigInteger?,
    val monthlyAverageRials: BigInteger?,
    val totalIncomeRials: BigInteger = BigInteger.ZERO,
    val activeMonthCount: Int = 0,
)

data class DistanceStats(
    val totalTrackedDistanceKm: Long?,
    val latestOdometerKm: Long?,
    val ytdDistanceKm: Long?,
    val previousYearDistanceKm: Long?,
    val thisMonthDistanceKm: Long?,
    val previousMonthDistanceKm: Long?,
    val dailyAverageKm: Double?,
    val monthlyAverageKm: Double?,
)

data class ConsumptionChartPoint(
    val occurredOn: String,
    val jalaliLabel: String,
    val consumptionL100Km: Double,
    val distanceKm: Long,
    val fuelLiters: Double,
)

data class MonthlySpendingBar(
    val month: JalaliMonth,
    val monthLabel: String,
    val fuelRials: BigInteger,
    val otherRials: BigInteger,
) {
    val totalRials: BigInteger get() = fuelRials + otherRials
}

data class FuelPricePoint(
    val occurredOn: String,
    val jalaliLabel: String,
    val unitPriceRialsPerLiter: Long,
) {
    val unitPriceTomanPerLiter: Double get() = unitPriceRialsPerLiter / 10.0
}

data class ChartSeriesData(
    val timeframe: StatisticsTimeframe,
    val consumptionPoints: List<ConsumptionChartPoint>,
    val averageConsumptionL100Km: Double?,
    val monthlySpendingBars: List<MonthlySpendingBar>,
    val fuelPricePoints: List<FuelPricePoint>,
)

data class IncomeSourceBreakdown(
    val sourceKey: String,
    val totalRials: BigInteger,
    val entryCount: Int,
    val sharePercent: Double,
)

data class MonthlyIncomeExpenseBar(
    val month: JalaliMonth,
    val monthLabel: String,
    val incomeRials: BigInteger,
    val expenseRials: BigInteger,
) {
    val netRials: BigInteger get() = incomeRials - expenseRials
}

data class IncomeStats(
    val totalIncomeRials: BigInteger,
    val thisMonthIncomeRials: BigInteger,
    val previousMonthIncomeRials: BigInteger,
    val ytdIncomeRials: BigInteger,
    val entryCount: Int,
    val workingDayCount: Int,
    val totalWorkMinutes: Long,
    val totalTrips: Long,
    val totalCommissionRials: BigInteger,
    val averagePerWorkingDayRials: BigInteger?,
    val netPerHourRials: BigInteger?,
    val netPerKmToman: Double?,
    val averagePerTripRials: BigInteger?,
    val sourceBreakdown: List<IncomeSourceBreakdown>,
    val monthlyIncomeExpenseBars: List<MonthlyIncomeExpenseBar>,
) {
    companion object {
        val EMPTY = IncomeStats(
            totalIncomeRials = BigInteger.ZERO,
            thisMonthIncomeRials = BigInteger.ZERO,
            previousMonthIncomeRials = BigInteger.ZERO,
            ytdIncomeRials = BigInteger.ZERO,
            entryCount = 0,
            workingDayCount = 0,
            totalWorkMinutes = 0L,
            totalTrips = 0L,
            totalCommissionRials = BigInteger.ZERO,
            averagePerWorkingDayRials = null,
            netPerHourRials = null,
            netPerKmToman = null,
            averagePerTripRials = null,
            sourceBreakdown = emptyList(),
            monthlyIncomeExpenseBars = emptyList(),
        )
    }
}

data class VehicleStatistics(
    val homeFuelSummary: HomeFuelSummary,
    val monthlyComparison: MonthlyCostComparison,
    val fillUpStats: FillUpStats,
    val costStats: CostStats,
    val distanceStats: DistanceStats,
    val unassignedEntryCount: Int,
    private val chartsByTimeframe: Map<StatisticsTimeframe, ChartSeriesData>,
    val incomeStats: IncomeStats = IncomeStats.EMPTY,
) {
    fun chartData(timeframe: StatisticsTimeframe): ChartSeriesData =
        chartsByTimeframe.getValue(timeframe)
}

object VehicleStatisticsCalculator {
    private data class ParsedEntry(
        val entry: HistoryEntry,
        val date: LocalDate,
        val month: JalaliMonth,
        val isFuel: Boolean,
        val pricedRials: Long?,
        val unitPriceRialsPerLiter: Long?,
    )

    private data class ParsedInterval(
        val dated: DatedFuelConsumptionInterval,
        val date: LocalDate,
    )

    private data class ParsedReading(
        val reading: OdometerReadingEntity,
        val date: LocalDate,
        val month: JalaliMonth,
    )

    private data class PreparedMonth(
        val breakdown: MonthCostBreakdown,
        val range: JalaliDateRange,
    )

    fun calculate(
        entries: List<HistoryEntry>,
        readings: List<OdometerReadingEntity>,
        today: LocalDate,
        targetVehicleId: String? = null,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        appLanguage: AppLanguage = AppLanguage.PERSIAN,
    ): VehicleStatistics {
        val vehicleEntries = if (targetVehicleId == null) {
            entries
        } else {
            entries.filter { it.vehicleId == targetVehicleId }
        }

        val todayMonth = AppCalendar.monthOf(today, calendarSystem)?.toJalaliMonth()
        val previousCalMonth = todayMonth?.let {
            AppCalendar.addMonths(CalendarMonth(it.year, it.month), -1, calendarSystem)
        }
        val thisMonthRange = todayMonth?.let {
            AppCalendar.monthRange(CalendarMonth(it.year, it.month), calendarSystem)
        }
        val previousMonthRange = previousCalMonth?.let { AppCalendar.monthRange(it, calendarSystem) }
        val currentYearRange = AppCalendar.currentYearRange(today, calendarSystem)
        val previousYearRange = AppCalendar.previousYearRange(today, calendarSystem)
        val lastSixMonthsRange = AppCalendar.lastSixMonthsRange(today, calendarSystem)

        var unassignedEntryCount = 0
        val assignedEntries = ArrayList<ParsedEntry>(vehicleEntries.size)
        for (entry in vehicleEntries) {
            val date = JalaliDates.parseGregorian(entry.occurredOn)
            val month = date?.let { AppCalendar.monthOf(it, calendarSystem)?.toJalaliMonth() }
            if (date == null || month == null) {
                unassignedEntryCount++
                continue
            }
            val isFuel = entry.category.equals("fuel", ignoreCase = true)
            val pricedRials = entry.amountRials?.takeIf { it > 0L }
            val unitPrice = if (isFuel) {
                Money.effectiveFuelUnitPriceRialsPerLiter(
                    explicitUnitPriceRialsPerLiter = entry.fuelUnitPriceRialsPerLiter,
                    amountRials = pricedRials,
                    fuelVolumeMl = entry.fuelVolumeMl,
                )
            } else {
                null
            }
            assignedEntries.add(ParsedEntry(entry, date, month, isFuel, pricedRials, unitPrice))
        }

        val fuelReport = FuelConsumptionCalculator.calculateReport(vehicleEntries)
        val rawDatedIntervals = fuelReport.datedIntervals
        val assignedIntervals = rawDatedIntervals.mapNotNull { dated ->
            val date = JalaliDates.parseGregorian(dated.occurredOn) ?: return@mapNotNull null
            AppCalendar.monthOf(date, calendarSystem) ?: return@mapNotNull null
            ParsedInterval(dated, date)
        }.sortedWith(
            compareBy<ParsedInterval> { it.date }
                .thenBy { it.dated.occurredAtMinute?.takeIf { m -> m in 0..1439 } ?: -1 }
                .thenBy { it.dated.closingEntryId },
        )
        val overallAverageConsumption = if (assignedIntervals.size == rawDatedIntervals.size) {
            fuelReport.averageL100Km
        } else {
            computeDistanceWeightedAverage(assignedIntervals, 0, assignedIntervals.size)
        }

        val parsedReadingsByVehicle = parseAndGroupReadings(readings, targetVehicleId, calendarSystem)

        // Monthly grouping & totals
        val monthAccumulators = mutableMapOf<JalaliMonth, MonthAccumulator>()
        val monthlyIncomeByMonth = mutableMapOf<JalaliMonth, BigInteger>()
        val incomeSourceTotals = mutableMapOf<String, Pair<BigInteger, Int>>()
        val incomeWorkingDays = mutableSetOf<LocalDate>()
        var totalRials = BigInteger.ZERO
        var totalIncomeRials = BigInteger.ZERO
        var thisMonthIncomeRials = BigInteger.ZERO
        var previousMonthIncomeRials = BigInteger.ZERO
        var ytdIncomeRials = BigInteger.ZERO
        var incomeEntryCount = 0
        var totalWorkMinutes = 0L
        var totalTrips = 0L
        var totalCommissionRials = BigInteger.ZERO
        var ytdRials = BigInteger.ZERO
        var previousYearRials = BigInteger.ZERO
        var thisMonthRials = BigInteger.ZERO
        var previousMonthRials = BigInteger.ZERO
        var pricedEntryCount = 0
        var unpricedEntryCount = 0
        var lowestBillRials: Long? = null
        var highestBillRials: Long? = null
        var firstPricedEntry: ParsedEntry? = null
        var lastPricedEntry: ParsedEntry? = null

        val allTimeFuelAcc = FillUpAccumulator()
        val ytdFuelAcc = FillUpAccumulator()
        val prevYearFuelAcc = FillUpAccumulator()
        val thisMonthFuelAcc = FillUpAccumulator()
        val prevMonthFuelAcc = FillUpAccumulator()
        var minVolumeMl: Long? = null
        var maxVolumeMl: Long? = null
        var minUnitPrice: Long? = null
        var maxUnitPrice: Long? = null
        var latestPriceEntry: ParsedEntry? = null
        val fuelPriceEntries = mutableListOf<ParsedEntry>()

        for (parsed in assignedEntries) {
            if (parsed.entry.category == "income") {
                incomeEntryCount++
                incomeWorkingDays.add(parsed.date)
                parsed.entry.workMinutes?.takeIf { it > 0 }?.let { totalWorkMinutes += it.toLong() }
                parsed.entry.tripCount?.takeIf { it > 0 }?.let { totalTrips += it.toLong() }
                parsed.entry.commissionRials?.takeIf { it > 0L }?.let { totalCommissionRials += BigInteger.valueOf(it) }
                parsed.pricedRials?.let { amount ->
                    val bigAmount = BigInteger.valueOf(amount)
                    totalIncomeRials += bigAmount
                    monthlyIncomeByMonth[parsed.month] = (monthlyIncomeByMonth[parsed.month] ?: BigInteger.ZERO) + bigAmount
                    if (currentYearRange != null && parsed.date in currentYearRange) ytdIncomeRials += bigAmount
                    if (thisMonthRange != null && parsed.date in thisMonthRange) thisMonthIncomeRials += bigAmount
                    if (previousMonthRange != null && parsed.date in previousMonthRange) previousMonthIncomeRials += bigAmount
                    val sourceKey = parsed.entry.incomeSource?.takeIf { it.isNotBlank() } ?: "other_income"
                    val prev = incomeSourceTotals[sourceKey] ?: (BigInteger.ZERO to 0)
                    incomeSourceTotals[sourceKey] = (prev.first + bigAmount) to (prev.second + 1)
                }
                continue
            }
            val acc = monthAccumulators.getOrPut(parsed.month) { MonthAccumulator() }
            acc.entryCount++

            val amount = parsed.pricedRials
            if (amount == null) {
                acc.unpricedEntryCount++
                unpricedEntryCount++
            } else {
                pricedEntryCount++
                val bigAmount = BigInteger.valueOf(amount)
                totalRials += bigAmount
                if (parsed.isFuel) {
                    acc.fuelRials += bigAmount
                } else {
                    acc.otherRials += bigAmount
                }
                if (currentYearRange != null && parsed.date in currentYearRange) ytdRials += bigAmount
                if (previousYearRange != null && parsed.date in previousYearRange) previousYearRials += bigAmount
                if (thisMonthRange != null && parsed.date in thisMonthRange) thisMonthRials += bigAmount
                if (previousMonthRange != null && parsed.date in previousMonthRange) previousMonthRials += bigAmount

                if (lowestBillRials == null || amount < lowestBillRials) lowestBillRials = amount
                if (highestBillRials == null || amount > highestBillRials) highestBillRials = amount

                if (firstPricedEntry == null || parsed.date.isBefore(firstPricedEntry.date)) {
                    firstPricedEntry = parsed
                }
                if (lastPricedEntry == null || parsed.date.isAfter(lastPricedEntry.date)) {
                    lastPricedEntry = parsed
                }
            }

            if (parsed.isFuel) {
                val volume = parsed.entry.fuelVolumeMl?.takeIf { it > 0L }
                allTimeFuelAcc.record(volume)
                if (currentYearRange != null && parsed.date in currentYearRange) ytdFuelAcc.record(volume)
                if (previousYearRange != null && parsed.date in previousYearRange) prevYearFuelAcc.record(volume)
                if (thisMonthRange != null && parsed.date in thisMonthRange) thisMonthFuelAcc.record(volume)
                if (previousMonthRange != null && parsed.date in previousMonthRange) prevMonthFuelAcc.record(volume)

                if (volume != null) {
                    if (minVolumeMl == null || volume < minVolumeMl) minVolumeMl = volume
                    if (maxVolumeMl == null || volume > maxVolumeMl) maxVolumeMl = volume
                }

                val price = parsed.unitPriceRialsPerLiter
                if (price != null) {
                    fuelPriceEntries.add(parsed)
                    if (minUnitPrice == null || price < minUnitPrice) minUnitPrice = price
                    if (maxUnitPrice == null || price > maxUnitPrice) maxUnitPrice = price
                    if (latestPriceEntry == null || compareEntriesChronoAsc(latestPriceEntry, parsed) < 0) {
                        latestPriceEntry = parsed
                    }
                }
            }
        }

        val monthBreakdowns = monthAccumulators.toSortedMap(
            compareBy<JalaliMonth> { it.year }.thenBy { it.month },
        ).mapValues { (month, acc) ->
            MonthCostBreakdown(
                month = month,
                fuelRials = acc.fuelRials,
                otherRials = acc.otherRials,
                totalRials = acc.fuelRials + acc.otherRials,
                entryCount = acc.entryCount,
                unpricedEntryCount = acc.unpricedEntryCount,
            )
        }
        val preparedMonths = monthBreakdowns.values.mapNotNull { breakdown ->
            val range = AppCalendar.monthRange(
                CalendarMonth(breakdown.month.year, breakdown.month.month),
                calendarSystem,
            ) ?: return@mapNotNull null
            PreparedMonth(breakdown = breakdown, range = range)
        }

        // Home fuel summary
        val latestInterval = assignedIntervals.lastOrNull()?.dated
        val previousInterval = if (assignedIntervals.size >= 2) assignedIntervals[assignedIntervals.size - 2].dated else null
        val latestConsumption = latestInterval?.interval?.consumptionL100Km
        val deltaFromAvg = if (latestConsumption != null && overallAverageConsumption != null) {
            latestConsumption - overallAverageConsumption
        } else {
            null
        }
        val deltaPercentFromAvg = if (deltaFromAvg != null && overallAverageConsumption != null && overallAverageConsumption > 0.0) {
            (deltaFromAvg / overallAverageConsumption) * 100.0
        } else {
            null
        }
        val latestTrendChangePercent = if (latestConsumption != null && previousInterval != null && previousInterval.interval.consumptionL100Km > 0.0) {
            ((latestConsumption - previousInterval.interval.consumptionL100Km) / previousInterval.interval.consumptionL100Km) * 100.0
        } else {
            null
        }
        val homeFuelSummary = HomeFuelSummary(
            averageConsumptionL100Km = overallAverageConsumption,
            latestConsumptionL100Km = latestConsumption,
            deltaFromAverageL100Km = deltaFromAvg,
            deltaPercentFromAverage = deltaPercentFromAvg,
            latestTrendChangePercent = latestTrendChangePercent,
            latestUnitPriceRialsPerLiter = latestPriceEntry?.unitPriceRialsPerLiter,
            latestUnitPriceOccurredOn = latestPriceEntry?.entry?.occurredOn,
            sparklinePoints = assignedIntervals.takeLast(12).map { it.dated.interval.consumptionL100Km },
        )

        // Monthly cost comparison
        val currentMonthBreakdown = todayMonth?.let { month ->
            monthBreakdowns[month] ?: emptyMonthCostBreakdown(month)
        }
        val previousMonthBreakdown = previousCalMonth?.toJalaliMonth()?.let { month ->
            monthBreakdowns[month] ?: emptyMonthCostBreakdown(month)
        }
        val comparisonDeltaRials = if (currentMonthBreakdown != null && previousMonthBreakdown != null) {
            currentMonthBreakdown.totalRials - previousMonthBreakdown.totalRials
        } else {
            null
        }
        val comparisonDeltaPercent = if (
            comparisonDeltaRials != null &&
            previousMonthBreakdown != null &&
            previousMonthBreakdown.totalRials > BigInteger.ZERO
        ) {
            BigDecimal(comparisonDeltaRials)
                .multiply(BigDecimal.valueOf(100L))
                .divide(BigDecimal(previousMonthBreakdown.totalRials), MathContext.DECIMAL64)
                .toDouble()
        } else {
            null
        }
        val monthlyComparison = MonthlyCostComparison(
            currentMonth = currentMonthBreakdown,
            previousMonth = previousMonthBreakdown,
            deltaRials = comparisonDeltaRials,
            deltaPercent = comparisonDeltaPercent,
        )

        // Fill-up stats
        val fillUpStats = FillUpStats(
            allTime = allTimeFuelAcc.toSummary(),
            thisYear = ytdFuelAcc.toSummary(),
            previousYear = prevYearFuelAcc.toSummary(),
            thisMonth = thisMonthFuelAcc.toSummary(),
            previousMonth = prevMonthFuelAcc.toSummary(),
            minVolumeMl = minVolumeMl,
            maxVolumeMl = maxVolumeMl,
            averageConsumptionL100Km = overallAverageConsumption,
            bestConsumptionL100Km = assignedIntervals.minOfOrNull { it.dated.interval.consumptionL100Km },
            worstConsumptionL100Km = assignedIntervals.maxOfOrNull { it.dated.interval.consumptionL100Km },
            minUnitPriceRialsPerLiter = minUnitPrice,
            maxUnitPriceRialsPerLiter = maxUnitPrice,
            latestUnitPriceRialsPerLiter = latestPriceEntry?.unitPriceRialsPerLiter,
        )

        // Distance stats
        val distanceStats = buildDistanceStats(
            parsedReadingsByVehicle = parsedReadingsByVehicle,
            currentYearRange = currentYearRange,
            previousYearRange = previousYearRange,
            thisMonthRange = thisMonthRange,
            previousMonthRange = previousMonthRange,
        )

        // Cost stats & Cost/km
        val averageCostPerKmToman = calculateCostPerKmToman(totalRials, distanceStats.totalTrackedDistanceKm)
        var bestCostPerKmToman: Double? = null
        var worstCostPerKmToman: Double? = null
        for (item in preparedMonths) {
            val breakdown = item.breakdown
            if (breakdown.totalRials <= BigInteger.ZERO) continue
            val monthDist = calculatePeriodDistanceFromParsed(parsedReadingsByVehicle, item.range)
            val costPerKm = calculateCostPerKmToman(breakdown.totalRials, monthDist) ?: continue
            if (bestCostPerKmToman == null || costPerKm < bestCostPerKmToman) bestCostPerKmToman = costPerKm
            if (worstCostPerKmToman == null || costPerKm > worstCostPerKmToman) worstCostPerKmToman = costPerKm
        }

        val (dailyAverageRials, monthlyAverageRials) = if (
            pricedEntryCount > 0 &&
            firstPricedEntry != null &&
            lastPricedEntry != null
        ) {
            val days = ChronoUnit.DAYS.between(firstPricedEntry.date, lastPricedEntry.date).coerceAtLeast(1L)
            val months = (
                (lastPricedEntry.month.year - firstPricedEntry.month.year) * 12 +
                    (lastPricedEntry.month.month - firstPricedEntry.month.month) + 1
                ).coerceAtLeast(1)
            val daily = BigDecimal(totalRials)
                .divide(BigDecimal.valueOf(days), 0, RoundingMode.HALF_EVEN)
                .toBigInteger()
            val monthly = BigDecimal(totalRials)
                .divide(BigDecimal.valueOf(months.toLong()), 0, RoundingMode.HALF_EVEN)
                .toBigInteger()
            daily to monthly
        } else {
            null to null
        }

        val costStats = CostStats(
            totalRials = totalRials,
            ytdRials = ytdRials,
            previousYearRials = previousYearRials,
            thisMonthRials = thisMonthRials,
            previousMonthRials = previousMonthRials,
            pricedEntryCount = pricedEntryCount,
            unpricedEntryCount = unpricedEntryCount,
            lowestBillRials = lowestBillRials,
            highestBillRials = highestBillRials,
            averageCostPerKmToman = averageCostPerKmToman,
            bestCostPerKmToman = bestCostPerKmToman,
            worstCostPerKmToman = worstCostPerKmToman,
            dailyAverageRials = dailyAverageRials,
            monthlyAverageRials = monthlyAverageRials,
            totalIncomeRials = totalIncomeRials,
            activeMonthCount = monthAccumulators.size,
        )

        // Precompute chart series once and slice across timeframes
        val allConsumptionPoints = ArrayList<ConsumptionChartPoint>(assignedIntervals.size)
        for (item in assignedIntervals) {
            val dated = item.dated
            allConsumptionPoints.add(
                ConsumptionChartPoint(
                    occurredOn = dated.occurredOn,
                    jalaliLabel = AppCalendar.formatDate(dated.occurredOn, calendarSystem, appLanguage)
                        ?: dated.occurredOn.withLocaleDigits(appLanguage),
                    consumptionL100Km = dated.interval.consumptionL100Km,
                    distanceKm = dated.interval.distanceKm,
                    fuelLiters = dated.interval.fuelLiters,
                ),
            )
        }

        val allMonthlySpendingBars = ArrayList<MonthlySpendingBar>(preparedMonths.size)
        for (item in preparedMonths) {
            val breakdown = item.breakdown
            allMonthlySpendingBars.add(
                MonthlySpendingBar(
                    month = breakdown.month,
                    monthLabel = AppCalendar.formatMonth(
                        CalendarMonth(breakdown.month.year, breakdown.month.month),
                        calendarSystem,
                        appLanguage,
                    ),
                    fuelRials = breakdown.fuelRials,
                    otherRials = breakdown.otherRials,
                ),
            )
        }

        val sortedFuelPriceEntries = fuelPriceEntries.sortedWith(::compareEntriesChronoAsc)
        val validFuelPriceEntries = ArrayList<ParsedEntry>(sortedFuelPriceEntries.size)
        val allFuelPricePoints = ArrayList<FuelPricePoint>(sortedFuelPriceEntries.size)
        for (item in sortedFuelPriceEntries) {
            val price = item.unitPriceRialsPerLiter ?: continue
            validFuelPriceEntries.add(item)
            allFuelPricePoints.add(
                FuelPricePoint(
                    occurredOn = item.entry.occurredOn,
                    jalaliLabel = AppCalendar.formatDate(item.entry.occurredOn, calendarSystem, appLanguage)
                        ?: item.entry.occurredOn.withLocaleDigits(appLanguage),
                    unitPriceRialsPerLiter = price,
                ),
            )
        }

        val chartsByTimeframe = mapOf(
            StatisticsTimeframe.ALL_TIME to buildChartSeries(
                timeframe = StatisticsTimeframe.ALL_TIME,
                range = null,
                rangeDefined = true,
                assignedIntervals = assignedIntervals,
                overallAverageConsumption = overallAverageConsumption,
                allConsumptionPoints = allConsumptionPoints,
                preparedMonths = preparedMonths,
                allMonthlySpendingBars = allMonthlySpendingBars,
                validFuelPriceEntries = validFuelPriceEntries,
                allFuelPricePoints = allFuelPricePoints,
            ),
            StatisticsTimeframe.THIS_YEAR to buildChartSeries(
                timeframe = StatisticsTimeframe.THIS_YEAR,
                range = currentYearRange,
                rangeDefined = currentYearRange != null,
                assignedIntervals = assignedIntervals,
                overallAverageConsumption = null,
                allConsumptionPoints = allConsumptionPoints,
                preparedMonths = preparedMonths,
                allMonthlySpendingBars = allMonthlySpendingBars,
                validFuelPriceEntries = validFuelPriceEntries,
                allFuelPricePoints = allFuelPricePoints,
            ),
            StatisticsTimeframe.PREVIOUS_YEAR to buildChartSeries(
                timeframe = StatisticsTimeframe.PREVIOUS_YEAR,
                range = previousYearRange,
                rangeDefined = previousYearRange != null,
                assignedIntervals = assignedIntervals,
                overallAverageConsumption = null,
                allConsumptionPoints = allConsumptionPoints,
                preparedMonths = preparedMonths,
                allMonthlySpendingBars = allMonthlySpendingBars,
                validFuelPriceEntries = validFuelPriceEntries,
                allFuelPricePoints = allFuelPricePoints,
            ),
            StatisticsTimeframe.LAST_6_MONTHS to buildChartSeries(
                timeframe = StatisticsTimeframe.LAST_6_MONTHS,
                range = lastSixMonthsRange,
                rangeDefined = lastSixMonthsRange != null,
                assignedIntervals = assignedIntervals,
                overallAverageConsumption = null,
                allConsumptionPoints = allConsumptionPoints,
                preparedMonths = preparedMonths,
                allMonthlySpendingBars = allMonthlySpendingBars,
                validFuelPriceEntries = validFuelPriceEntries,
                allFuelPricePoints = allFuelPricePoints,
            ),
        )

        val allPnlMonths = (monthBreakdowns.keys + monthlyIncomeByMonth.keys)
            .toSortedSet(compareBy<JalaliMonth> { it.year }.thenBy { it.month })
        val monthlyIncomeExpenseBars = allPnlMonths.map { month ->
            MonthlyIncomeExpenseBar(
                month = month,
                monthLabel = AppCalendar.formatMonth(
                    CalendarMonth(month.year, month.month),
                    calendarSystem,
                    appLanguage,
                ),
                incomeRials = monthlyIncomeByMonth[month] ?: BigInteger.ZERO,
                expenseRials = monthBreakdowns[month]?.totalRials ?: BigInteger.ZERO,
            )
        }
        val sourceBreakdown = if (totalIncomeRials > BigInteger.ZERO) {
            incomeSourceTotals.entries
                .sortedByDescending { it.value.first }
                .map { (key, pair) ->
                    val share = BigDecimal(pair.first)
                        .multiply(BigDecimal.valueOf(100L))
                        .divide(BigDecimal(totalIncomeRials), 1, RoundingMode.HALF_UP)
                        .toDouble()
                    IncomeSourceBreakdown(
                        sourceKey = key,
                        totalRials = pair.first,
                        entryCount = pair.second,
                        sharePercent = share,
                    )
                }
        } else {
            emptyList()
        }
        fun roundToWholeTomanRials(value: BigDecimal): BigInteger =
            value.divide(BigDecimal.TEN, 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.TEN)
                .toBigInteger()

        val workingDayCount = incomeWorkingDays.size
        val averagePerWorkingDayRials = if (workingDayCount > 0 && totalIncomeRials > BigInteger.ZERO) {
            roundToWholeTomanRials(
                BigDecimal(totalIncomeRials).divide(BigDecimal.valueOf(workingDayCount.toLong()), 2, RoundingMode.HALF_EVEN),
            )
        } else null
        val netPerHourRials = if (totalWorkMinutes > 0L && totalIncomeRials > BigInteger.ZERO) {
            roundToWholeTomanRials(
                BigDecimal(totalIncomeRials)
                    .multiply(BigDecimal.valueOf(60L))
                    .divide(BigDecimal.valueOf(totalWorkMinutes), 2, RoundingMode.HALF_EVEN),
            )
        } else null
        val averagePerTripRials = if (totalTrips > 0L && totalIncomeRials > BigInteger.ZERO) {
            roundToWholeTomanRials(
                BigDecimal(totalIncomeRials).divide(BigDecimal.valueOf(totalTrips), 2, RoundingMode.HALF_EVEN),
            )
        } else null
        val netTotalRials = totalIncomeRials - totalRials
        val netPerKmToman = if (totalIncomeRials > BigInteger.ZERO && distanceStats.totalTrackedDistanceKm != null && distanceStats.totalTrackedDistanceKm > 0L) {
            BigDecimal(netTotalRials)
                .divide(BigDecimal.valueOf(distanceStats.totalTrackedDistanceKm * 10L), 1, RoundingMode.HALF_UP)
                .toDouble()
        } else null

        val incomeStats = IncomeStats(
            totalIncomeRials = totalIncomeRials,
            thisMonthIncomeRials = thisMonthIncomeRials,
            previousMonthIncomeRials = previousMonthIncomeRials,
            ytdIncomeRials = ytdIncomeRials,
            entryCount = incomeEntryCount,
            workingDayCount = workingDayCount,
            totalWorkMinutes = totalWorkMinutes,
            totalTrips = totalTrips,
            totalCommissionRials = totalCommissionRials,
            averagePerWorkingDayRials = averagePerWorkingDayRials,
            netPerHourRials = netPerHourRials,
            netPerKmToman = netPerKmToman,
            averagePerTripRials = averagePerTripRials,
            sourceBreakdown = sourceBreakdown,
            monthlyIncomeExpenseBars = monthlyIncomeExpenseBars,
        )

        return VehicleStatistics(
            homeFuelSummary = homeFuelSummary,
            monthlyComparison = monthlyComparison,
            fillUpStats = fillUpStats,
            costStats = costStats,
            distanceStats = distanceStats,
            unassignedEntryCount = unassignedEntryCount,
            chartsByTimeframe = chartsByTimeframe,
            incomeStats = incomeStats,
        )
    }

    fun calculatePeriodDistanceKm(
        readings: List<OdometerReadingEntity>,
        range: JalaliDateRange,
        targetVehicleId: String? = null,
    ): Long? {
        val parsed = parseAndGroupReadings(readings, targetVehicleId)
        return calculatePeriodDistanceFromParsed(parsed, range)
    }

    fun calculateCostPerKmToman(
        totalRials: BigInteger,
        distanceKm: Long?,
    ): Double? {
        if (distanceKm == null || distanceKm <= 0L || totalRials <= BigInteger.ZERO) return null
        return BigDecimal(totalRials)
            .divide(BigDecimal.TEN, MathContext.DECIMAL64)
            .divide(BigDecimal.valueOf(distanceKm), MathContext.DECIMAL64)
            .toDouble()
    }

    private fun parseAndGroupReadings(
        readings: List<OdometerReadingEntity>,
        targetVehicleId: String?,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): Map<String, List<ParsedReading>> {
        val grouped = mutableMapOf<String, MutableList<ParsedReading>>()
        for (reading in readings) {
            if (targetVehicleId != null && reading.vehicleId != targetVehicleId) continue
            if (reading.kilometers < 0L) continue
            val date = JalaliDates.parseGregorian(reading.occurredOn) ?: continue
            val month = AppCalendar.monthOf(date, calendarSystem)?.toJalaliMonth() ?: continue
            grouped.getOrPut(reading.vehicleId) { mutableListOf() }
                .add(ParsedReading(reading, date, month))
        }
        val readingComparator = compareBy<ParsedReading> { it.date }
            .thenBy { it.reading.kilometers }
            .thenBy { it.reading.id }
        grouped.values.forEach { it.sortWith(readingComparator) }
        return grouped
    }

    private fun calculatePeriodDistanceFromParsed(
        parsedByVehicle: Map<String, List<ParsedReading>>,
        range: JalaliDateRange,
    ): Long? {
        if (range.startInclusive.isAfter(range.endInclusive)) return null
        var total = 0L
        var anyContributed = false
        for (vehicleReadings in parsedByVehicle.values) {
            val startIdx = lowerBoundDate(vehicleReadings, range.startInclusive) { it.date }
            val endExclusiveIdx = upperBoundDate(vehicleReadings, range.endInclusive) { it.date }
            val inPeriodCount = endExclusiveIdx - startIdx
            if (inPeriodCount <= 0) continue
            val anchorBefore = if (startIdx > 0) vehicleReadings[startIdx - 1] else null
            if (anchorBefore == null && inPeriodCount < 2) continue
            val baseline = anchorBefore ?: vehicleReadings[startIdx]
            val end = vehicleReadings[endExclusiveIdx - 1]
            val distance = (end.reading.kilometers - baseline.reading.kilometers).coerceAtLeast(0L)
            total = safeAddLong(total, distance)
            anyContributed = true
        }
        return if (anyContributed) total else null
    }

    private fun buildDistanceStats(
        parsedReadingsByVehicle: Map<String, List<ParsedReading>>,
        currentYearRange: JalaliDateRange?,
        previousYearRange: JalaliDateRange?,
        thisMonthRange: JalaliDateRange?,
        previousMonthRange: JalaliDateRange?,
    ): DistanceStats {
        var totalTrackedDistance = 0L
        var anyTracked = false
        var latestReading: ParsedReading? = null
        var spanFirst: ParsedReading? = null
        var spanLast: ParsedReading? = null

        for (vehicleReadings in parsedReadingsByVehicle.values) {
            if (vehicleReadings.isEmpty()) continue
            val last = vehicleReadings.last()
            if (latestReading == null ||
                last.date.isAfter(latestReading.date) ||
                (last.date == latestReading.date && last.reading.kilometers > latestReading.reading.kilometers)
            ) {
                latestReading = last
            }
            if (vehicleReadings.size >= 2) {
                val first = vehicleReadings.first()
                val delta = (last.reading.kilometers - first.reading.kilometers).coerceAtLeast(0L)
                totalTrackedDistance = safeAddLong(totalTrackedDistance, delta)
                anyTracked = true
                if (spanFirst == null || first.date.isBefore(spanFirst.date)) spanFirst = first
                if (spanLast == null || last.date.isAfter(spanLast.date)) spanLast = last
            }
        }

        val trackedDistanceOrNull = if (anyTracked) totalTrackedDistance else null
        val (dailyAvgKm, monthlyAvgKm) = if (
            trackedDistanceOrNull != null &&
            spanFirst != null &&
            spanLast != null
        ) {
            val days = ChronoUnit.DAYS.between(spanFirst.date, spanLast.date).coerceAtLeast(1L)
            val months = (
                (spanLast.month.year - spanFirst.month.year) * 12 +
                    (spanLast.month.month - spanFirst.month.month) + 1
                ).coerceAtLeast(1)
            (trackedDistanceOrNull / days.toDouble()) to (trackedDistanceOrNull / months.toDouble())
        } else {
            null to null
        }

        return DistanceStats(
            totalTrackedDistanceKm = trackedDistanceOrNull,
            latestOdometerKm = latestReading?.reading?.kilometers,
            ytdDistanceKm = currentYearRange?.let { calculatePeriodDistanceFromParsed(parsedReadingsByVehicle, it) },
            previousYearDistanceKm = previousYearRange?.let { calculatePeriodDistanceFromParsed(parsedReadingsByVehicle, it) },
            thisMonthDistanceKm = thisMonthRange?.let { calculatePeriodDistanceFromParsed(parsedReadingsByVehicle, it) },
            previousMonthDistanceKm = previousMonthRange?.let { calculatePeriodDistanceFromParsed(parsedReadingsByVehicle, it) },
            dailyAverageKm = dailyAvgKm,
            monthlyAverageKm = monthlyAvgKm,
        )
    }

    private fun buildChartSeries(
        timeframe: StatisticsTimeframe,
        range: JalaliDateRange?,
        rangeDefined: Boolean,
        assignedIntervals: List<ParsedInterval>,
        overallAverageConsumption: Double?,
        allConsumptionPoints: List<ConsumptionChartPoint>,
        preparedMonths: List<PreparedMonth>,
        allMonthlySpendingBars: List<MonthlySpendingBar>,
        validFuelPriceEntries: List<ParsedEntry>,
        allFuelPricePoints: List<FuelPricePoint>,
    ): ChartSeriesData {
        if (!rangeDefined || (range != null && range.startInclusive.isAfter(range.endInclusive))) {
            return ChartSeriesData(
                timeframe = timeframe,
                consumptionPoints = emptyList(),
                averageConsumptionL100Km = null,
                monthlySpendingBars = emptyList(),
                fuelPricePoints = emptyList(),
            )
        }

        if (range == null) {
            return ChartSeriesData(
                timeframe = timeframe,
                consumptionPoints = allConsumptionPoints,
                averageConsumptionL100Km = overallAverageConsumption
                    ?: computeDistanceWeightedAverage(assignedIntervals, 0, assignedIntervals.size),
                monthlySpendingBars = allMonthlySpendingBars,
                fuelPricePoints = allFuelPricePoints,
            )
        }

        val cStart = lowerBoundDate(assignedIntervals, range.startInclusive) { it.date }
        val cEnd = upperBoundDate(assignedIntervals, range.endInclusive) { it.date }
        val consumptionPoints = sliceRange(allConsumptionPoints, cStart, cEnd)
        val avgConsumption = overallAverageConsumption
            ?: computeDistanceWeightedAverage(assignedIntervals, cStart, cEnd)

        val mStart = lowerBoundDate(preparedMonths, range.startInclusive) { it.range.endInclusive }
        val mEnd = upperBoundDate(preparedMonths, range.endInclusive) { it.range.startInclusive }
        val monthlySpendingBars = sliceRange(allMonthlySpendingBars, mStart, mEnd)

        val pStart = lowerBoundDate(validFuelPriceEntries, range.startInclusive) { it.date }
        val pEnd = upperBoundDate(validFuelPriceEntries, range.endInclusive) { it.date }
        val fuelPricePoints = sliceRange(allFuelPricePoints, pStart, pEnd)

        return ChartSeriesData(
            timeframe = timeframe,
            consumptionPoints = consumptionPoints,
            averageConsumptionL100Km = avgConsumption,
            monthlySpendingBars = monthlySpendingBars,
            fuelPricePoints = fuelPricePoints,
        )
    }

    private fun computeDistanceWeightedAverage(
        intervals: List<ParsedInterval>,
        startInclusive: Int,
        endExclusive: Int,
    ): Double? {
        if (endExclusive <= startInclusive) return null
        var totalLiters = BigDecimal.ZERO
        var totalDistance = BigInteger.ZERO
        for (i in startInclusive until endExclusive) {
            val interval = intervals[i].dated.interval
            totalLiters = totalLiters.add(BigDecimal.valueOf(interval.fuelLiters))
            totalDistance += BigInteger.valueOf(interval.distanceKm)
        }
        if (totalDistance <= BigInteger.ZERO) return null
        return totalLiters
            .multiply(BigDecimal.valueOf(100L))
            .divide(BigDecimal(totalDistance), MathContext.DECIMAL64)
            .toDouble()
    }

    private inline fun <T> lowerBoundDate(
        items: List<T>,
        target: LocalDate,
        dateOf: (T) -> LocalDate,
    ): Int {
        var low = 0
        var high = items.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (dateOf(items[mid]).isBefore(target)) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return low
    }

    private inline fun <T> upperBoundDate(
        items: List<T>,
        target: LocalDate,
        dateOf: (T) -> LocalDate,
    ): Int {
        var low = 0
        var high = items.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (!dateOf(items[mid]).isAfter(target)) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return low
    }

    private fun <T> sliceRange(allItems: List<T>, startInclusive: Int, endExclusive: Int): List<T> =
        when {
            endExclusive <= startInclusive -> emptyList()
            startInclusive == 0 && endExclusive == allItems.size -> allItems
            else -> allItems.subList(startInclusive, endExclusive)
        }

    private fun compareEntriesChronoAsc(a: ParsedEntry, b: ParsedEntry): Int {
        val dateCmp = a.date.compareTo(b.date)
        if (dateCmp != 0) return dateCmp
        val minA = a.entry.occurredAtMinute?.takeIf { it in 0..1439 } ?: -1
        val minB = b.entry.occurredAtMinute?.takeIf { it in 0..1439 } ?: -1
        val minCmp = minA.compareTo(minB)
        if (minCmp != 0) return minCmp
        val createdCmp = a.entry.createdAtEpochMillis.compareTo(b.entry.createdAtEpochMillis)
        if (createdCmp != 0) return createdCmp
        return a.entry.id.compareTo(b.entry.id)
    }

    private fun emptyMonthCostBreakdown(month: JalaliMonth) = MonthCostBreakdown(
        month = month,
        fuelRials = BigInteger.ZERO,
        otherRials = BigInteger.ZERO,
        totalRials = BigInteger.ZERO,
        entryCount = 0,
        unpricedEntryCount = 0,
    )

    private fun safeAddLong(a: Long, b: Long): Long =
        try {
            Math.addExact(a, b)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }

    private class MonthAccumulator {
        var fuelRials: BigInteger = BigInteger.ZERO
        var otherRials: BigInteger = BigInteger.ZERO
        var entryCount: Int = 0
        var unpricedEntryCount: Int = 0
    }

    private class FillUpAccumulator {
        var count: Int = 0
        var knownVolumeCount: Int = 0
        var totalVolumeMl: BigInteger = BigInteger.ZERO

        fun record(volumeMl: Long?) {
            count++
            if (volumeMl != null && volumeMl > 0L) {
                knownVolumeCount++
                totalVolumeMl += BigInteger.valueOf(volumeMl)
            }
        }

        fun toSummary() = FillUpPeriodSummary(
            count = count,
            knownVolumeCount = knownVolumeCount,
            totalVolumeMl = totalVolumeMl,
        )
    }
}
