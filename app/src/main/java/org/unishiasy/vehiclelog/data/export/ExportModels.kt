package org.unishiasy.vehiclelog.data.export

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

enum class ReportExportType(val mimeType: String) {
    SELLER_MAINTENANCE_PDF("application/pdf"),
    ANNUAL_JALALI_SUMMARY_PDF("application/pdf"),
    CUSTOM_FILTERED_PDF("application/pdf"),
    FULL_LEDGER_CSV("text/csv"),
}

enum class CustomReportRange {
    THIS_MONTH,
    LAST_3_MONTHS,
    THIS_YEAR,
    ALL_TIME,
}

sealed interface ExportOutcome {
    data class Success(val type: ReportExportType, val entryCount: Int) : ExportOutcome
    data object Canceled : ExportOutcome
    data object VehicleNotFound : ExportOutcome
    data object FileUnavailable : ExportOutcome
    data object StorageFailure : ExportOutcome
}

data class SellerServiceLogItem(
    val id: String,
    val occurredOn: String,
    val jalaliDate: String,
    val categoryKey: String,
    val categoryLabelFa: String,
    val odometerKm: Long?,
    val amountRials: Long?,
    val notes: String?,
    val policySummary: String?,
)

data class SellerHistoryReport(
    val vehicle: VehicleEntity,
    val generatedOnJalali: String,
    val latestOdometerKm: Long?,
    val averageConsumptionL100Km: Double?,
    val totalTrackedDistanceKm: Long?,
    val totalServiceCount: Int,
    val totalServiceSpentRials: BigInteger,
    val serviceLogs: List<SellerServiceLogItem>,
    val totalIncomeRials: BigInteger = BigInteger.ZERO,
    val isCustomFiltered: Boolean = false,
)

data class AnnualCategoryBreakdown(
    val categoryKey: String,
    val categoryLabelFa: String,
    val totalRials: BigInteger,
    val entryCount: Int,
    val pricedCount: Int,
    val unpricedCount: Int,
    val sharePercent: Double,
)

data class AnnualMonthSummary(
    val month: JalaliMonth,
    val monthNameFa: String,
    val totalRials: BigInteger,
    val fuelRials: BigInteger,
    val otherRials: BigInteger,
    val entryCount: Int,
)

data class AnnualJalaliSummaryReport(
    val vehicle: VehicleEntity,
    val jalaliYear: Int,
    val isLeapYear: Boolean,
    val generatedOnJalali: String,
    val latestOdometerKm: Long?,
    val totalSpentRials: BigInteger,
    val fuelSpentRials: BigInteger,
    val otherSpentRials: BigInteger,
    val entryCount: Int,
    val pricedEntryCount: Int,
    val unpricedEntryCount: Int,
    val totalFuelVolumeMl: BigInteger,
    val fuelFillUpCount: Int,
    val totalDistanceKm: Long?,
    val averageCostPerKmToman: Double?,
    val categoryTotals: List<AnnualCategoryBreakdown>,
    val monthlyTotals: List<AnnualMonthSummary>,
    val highestSpendingMonth: AnnualMonthSummary?,
    val lowestSpendingMonth: AnnualMonthSummary?,
    val totalIncomeRials: BigInteger = BigInteger.ZERO,
)

internal object VehicleReportBuilder {
    private val canonicalCategoryKeys = listOf(
        "fuel",
        "oil_change",
        "repair",
        "insurance",
        "wash",
        "parts",
        "other",
    )

    val customReportCategoryKeys = listOf(
        "fuel",
        "oil_change",
        "repair",
        "insurance",
        "wash",
        "parts",
        "other",
        "income",
    )

    fun filterEntriesForCustomReport(
        entries: List<HistoryEntry>,
        range: CustomReportRange,
        selectedCategories: Set<String>,
        today: LocalDate,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): List<HistoryEntry> {
        if (selectedCategories.isEmpty()) return emptyList()
        val normalizedSelected = selectedCategories.map { it.lowercase() }.toSet()
        val currentMonth = AppCalendar.monthOf(today, calendarSystem)
        val monthRange = currentMonth?.let { AppCalendar.monthRange(it, calendarSystem) }
        val yearRange = currentMonth?.let { AppCalendar.yearRange(it.year, calendarSystem) }
        val threeMonthsAgo = today.minusMonths(3)

        return entries.filter { entry ->
            if (entry.category.lowercase() !in normalizedSelected) return@filter false
            if (range == CustomReportRange.ALL_TIME) return@filter true
            val date = JalaliDates.parseGregorian(entry.occurredOn) ?: return@filter false
            when (range) {
                CustomReportRange.THIS_MONTH -> monthRange != null && date in monthRange
                CustomReportRange.LAST_3_MONTHS -> !date.isBefore(threeMonthsAgo) && !date.isAfter(today)
                CustomReportRange.THIS_YEAR -> yearRange != null && date in yearRange
                CustomReportRange.ALL_TIME -> true
            }
        }
    }

    fun buildCustomFilteredReport(
        vehicle: VehicleEntity,
        entries: List<HistoryEntry>,
        readings: List<OdometerReadingEntity>,
        range: CustomReportRange,
        selectedCategories: Set<String>,
        today: LocalDate,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): SellerHistoryReport {
        val vehicleEntries = entries.filter { it.vehicleId == vehicle.id }
        val vehicleReadings = readings.filter { it.vehicleId == vehicle.id }
        val stats = VehicleStatisticsCalculator.calculate(
            entries = vehicleEntries,
            readings = vehicleReadings,
            today = today,
            targetVehicleId = vehicle.id,
            calendarSystem = calendarSystem,
            appLanguage = language,
        )
        val latestOdometer = stats.distanceStats.latestOdometerKm
            ?: vehicleEntries.mapNotNull { it.linkedOdometerKm }.maxOrNull()

        val filteredEntries = filterEntriesForCustomReport(
            entries = vehicleEntries,
            range = range,
            selectedCategories = selectedCategories,
            today = today,
            calendarSystem = calendarSystem,
        ).sortedWith(
            compareBy<HistoryEntry> { it.occurredOn }
                .thenBy { it.occurredAtMinute ?: Int.MIN_VALUE }
                .thenBy { it.createdAtEpochMillis }
                .thenBy { it.id },
        )

        var totalSpent = BigInteger.ZERO
        var totalIncome = BigInteger.ZERO
        val logs = filteredEntries.map { entry ->
            val rials = entry.amountRials?.takeIf { it > 0L }
            if (rials != null) {
                if (entry.category.equals("income", ignoreCase = true)) {
                    totalIncome = totalIncome.add(BigInteger.valueOf(rials))
                } else {
                    totalSpent = totalSpent.add(BigInteger.valueOf(rials))
                }
            }
            SellerServiceLogItem(
                id = entry.id,
                occurredOn = entry.occurredOn,
                jalaliDate = AppCalendar.formatDateInput(entry.occurredOn, calendarSystem, language)
                    ?: entry.occurredOn.withLocaleDigits(language),
                categoryKey = entry.category,
                categoryLabelFa = categoryLabel(entry.category, language),
                odometerKm = entry.linkedOdometerKm,
                amountRials = rials,
                notes = entry.notes?.trim()?.takeIf { it.isNotEmpty() },
                policySummary = policySummary(entry, calendarSystem, language),
            )
        }

        val generatedOn = AppCalendar.formatDateInput(today.toString(), calendarSystem, language)
            ?: today.toString().withLocaleDigits(language)

        return SellerHistoryReport(
            vehicle = vehicle,
            generatedOnJalali = generatedOn,
            latestOdometerKm = latestOdometer,
            averageConsumptionL100Km = stats.homeFuelSummary.averageConsumptionL100Km,
            totalTrackedDistanceKm = stats.distanceStats.totalTrackedDistanceKm,
            totalServiceCount = logs.size,
            totalServiceSpentRials = totalSpent,
            serviceLogs = logs,
            totalIncomeRials = totalIncome,
            isCustomFiltered = true,
        )
    }

    fun availableJalaliYears(
        entries: List<HistoryEntry>,
        readings: List<OdometerReadingEntity>,
        today: LocalDate,
        targetVehicleId: String? = null,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): List<Int> {
        val currentYear = AppCalendar.monthOf(today, calendarSystem)?.year
            ?: if (calendarSystem == CalendarSystem.JALALI) 1405 else today.year
        val firstYear = AppCalendar.firstSupportedYear(calendarSystem)
        val years = sortedSetOf<Int>(compareByDescending { it })
        years.add(currentYear)
        years.add((currentYear - 1).coerceAtLeast(firstYear))
        for (entry in entries) {
            if (targetVehicleId != null && entry.vehicleId != targetVehicleId) continue
            JalaliDates.parseGregorian(entry.occurredOn)
                ?.let { AppCalendar.monthOf(it, calendarSystem) }
                ?.year
                ?.let(years::add)
        }
        for (reading in readings) {
            if (targetVehicleId != null && reading.vehicleId != targetVehicleId) continue
            JalaliDates.parseGregorian(reading.occurredOn)
                ?.let { AppCalendar.monthOf(it, calendarSystem) }
                ?.year
                ?.let(years::add)
        }
        return years.toList()
    }

    fun buildSellerHistoryReport(
        vehicle: VehicleEntity,
        entries: List<HistoryEntry>,
        readings: List<OdometerReadingEntity>,
        today: LocalDate,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): SellerHistoryReport {
        val vehicleEntries = entries.filter { it.vehicleId == vehicle.id }
        val vehicleReadings = readings.filter { it.vehicleId == vehicle.id }
        val stats = VehicleStatisticsCalculator.calculate(
            entries = vehicleEntries,
            readings = vehicleReadings,
            today = today,
            targetVehicleId = vehicle.id,
            calendarSystem = calendarSystem,
            appLanguage = language,
        )

        val latestOdometer = stats.distanceStats.latestOdometerKm
            ?: vehicleEntries.mapNotNull { it.linkedOdometerKm }.maxOrNull()

        val serviceEntries = vehicleEntries
            .filterNot {
                it.category.equals("fuel", ignoreCase = true) ||
                    it.category.equals("income", ignoreCase = true)
            }
            .sortedWith(
                compareBy<HistoryEntry> { it.occurredOn }
                    .thenBy { it.occurredAtMinute ?: Int.MIN_VALUE }
                    .thenBy { it.createdAtEpochMillis }
                    .thenBy { it.id },
            )

        var totalServiceSpent = BigInteger.ZERO
        val serviceLogs = serviceEntries.map { entry ->
            val rials = entry.amountRials?.takeIf { it > 0L }
            if (rials != null) {
                totalServiceSpent = totalServiceSpent.add(BigInteger.valueOf(rials))
            }
            SellerServiceLogItem(
                id = entry.id,
                occurredOn = entry.occurredOn,
                jalaliDate = AppCalendar.formatDateInput(entry.occurredOn, calendarSystem, language)
                    ?: entry.occurredOn.withLocaleDigits(language),
                categoryKey = entry.category,
                categoryLabelFa = categoryLabel(entry.category, language),
                odometerKm = entry.linkedOdometerKm,
                amountRials = rials,
                notes = entry.notes?.trim()?.takeIf { it.isNotEmpty() },
                policySummary = policySummary(entry, calendarSystem, language),
            )
        }

        val generatedOn = AppCalendar.formatDateInput(today.toString(), calendarSystem, language)
            ?: today.toString().withLocaleDigits(language)

        return SellerHistoryReport(
            vehicle = vehicle,
            generatedOnJalali = generatedOn,
            latestOdometerKm = latestOdometer,
            averageConsumptionL100Km = stats.homeFuelSummary.averageConsumptionL100Km,
            totalTrackedDistanceKm = stats.distanceStats.totalTrackedDistanceKm,
            totalServiceCount = serviceLogs.size,
            totalServiceSpentRials = totalServiceSpent,
            serviceLogs = serviceLogs,
        )
    }

    fun buildAnnualJalaliSummaryReport(
        vehicle: VehicleEntity,
        jalaliYear: Int,
        entries: List<HistoryEntry>,
        readings: List<OdometerReadingEntity>,
        today: LocalDate,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): AnnualJalaliSummaryReport {
        val vehicleEntries = entries.filter { it.vehicleId == vehicle.id }
        val vehicleReadings = readings.filter { it.vehicleId == vehicle.id }
        val stats = VehicleStatisticsCalculator.calculate(
            entries = vehicleEntries,
            readings = vehicleReadings,
            today = today,
            targetVehicleId = vehicle.id,
            calendarSystem = calendarSystem,
            appLanguage = language,
        )
        val yearRange = AppCalendar.yearRange(jalaliYear, calendarSystem)

        var totalSpentRials = BigInteger.ZERO
        var totalIncomeRials = BigInteger.ZERO
        var fuelSpentRials = BigInteger.ZERO
        var otherSpentRials = BigInteger.ZERO
        var totalFuelVolumeMl = BigInteger.ZERO
        var entryCount = 0
        var pricedEntryCount = 0
        var unpricedEntryCount = 0
        var fuelFillUpCount = 0

        class CategoryAcc {
            var totalRials: BigInteger = BigInteger.ZERO
            var count: Int = 0
            var priced: Int = 0
            var unpriced: Int = 0
        }

        class MonthAcc {
            var totalRials: BigInteger = BigInteger.ZERO
            var fuelRials: BigInteger = BigInteger.ZERO
            var otherRials: BigInteger = BigInteger.ZERO
            var count: Int = 0
        }

        val categoryAccs = linkedMapOf<String, CategoryAcc>().apply {
            canonicalCategoryKeys.forEach { put(it, CategoryAcc()) }
        }
        val monthAccs = (1..12).associateWith { MonthAcc() }

        for (entry in vehicleEntries) {
            val date = JalaliDates.parseGregorian(entry.occurredOn) ?: continue
            if (yearRange == null || date !in yearRange) continue
            val jMonth = AppCalendar.monthOf(date, calendarSystem) ?: continue
            if (jMonth.year != jalaliYear) continue
            if (entry.category.equals("income", ignoreCase = true)) {
                entry.amountRials?.takeIf { it > 0L }?.let { totalIncomeRials = totalIncomeRials.add(BigInteger.valueOf(it)) }
                continue
            }

            entryCount++
            val isFuel = entry.category.equals("fuel", ignoreCase = true)
            if (isFuel) {
                fuelFillUpCount++
                entry.fuelVolumeMl?.takeIf { it > 0L }?.let { ml ->
                    totalFuelVolumeMl = totalFuelVolumeMl.add(BigInteger.valueOf(ml))
                }
            }

            val rials = entry.amountRials?.takeIf { it > 0L }
            val catAcc = categoryAccs.getOrPut(entry.category) { CategoryAcc() }
            val mAcc = monthAccs[jMonth.month]
            catAcc.count++
            if (mAcc != null) mAcc.count++

            if (rials != null) {
                val rialsBig = BigInteger.valueOf(rials)
                pricedEntryCount++
                totalSpentRials = totalSpentRials.add(rialsBig)
                if (isFuel) {
                    fuelSpentRials = fuelSpentRials.add(rialsBig)
                } else {
                    otherSpentRials = otherSpentRials.add(rialsBig)
                }
                catAcc.priced++
                catAcc.totalRials = catAcc.totalRials.add(rialsBig)
                if (mAcc != null) {
                    mAcc.totalRials = mAcc.totalRials.add(rialsBig)
                    if (isFuel) {
                        mAcc.fuelRials = mAcc.fuelRials.add(rialsBig)
                    } else {
                        mAcc.otherRials = mAcc.otherRials.add(rialsBig)
                    }
                }
            } else {
                unpricedEntryCount++
                catAcc.unpriced++
            }
        }

        val categoryTotals = categoryAccs.entries.map { (key, acc) ->
            val share = if (totalSpentRials > BigInteger.ZERO && acc.totalRials > BigInteger.ZERO) {
                BigDecimal(acc.totalRials)
                    .multiply(BigDecimal.valueOf(100L))
                    .divide(BigDecimal(totalSpentRials), MathContext.DECIMAL64)
                    .setScale(1, RoundingMode.HALF_UP)
                    .toDouble()
            } else {
                0.0
            }
            AnnualCategoryBreakdown(
                categoryKey = key,
                categoryLabelFa = categoryLabel(key, language),
                totalRials = acc.totalRials,
                entryCount = acc.count,
                pricedCount = acc.priced,
                unpricedCount = acc.unpriced,
                sharePercent = share,
            )
        }

        val monthlyTotals = (1..12).map { monthNumber ->
            val acc = monthAccs.getValue(monthNumber)
            AnnualMonthSummary(
                month = JalaliMonth(jalaliYear, monthNumber),
                monthNameFa = AppCalendar.monthName(monthNumber, calendarSystem, language),
                totalRials = acc.totalRials,
                fuelRials = acc.fuelRials,
                otherRials = acc.otherRials,
                entryCount = acc.count,
            )
        }

        val pricedMonths = monthlyTotals.filter { it.totalRials > BigInteger.ZERO }
        val highestMonth = pricedMonths.maxByOrNull { it.totalRials }
        val lowestMonth = pricedMonths.minByOrNull { it.totalRials }

        val totalDistanceKm = yearRange?.let {
            VehicleStatisticsCalculator.calculatePeriodDistanceKm(vehicleReadings, it, vehicle.id)
        }
        val avgCostPerKm = VehicleStatisticsCalculator.calculateCostPerKmToman(totalSpentRials, totalDistanceKm)
        val generatedOnJalali = AppCalendar.formatDateInput(today.toString(), calendarSystem, language)
            ?: today.toString().withLocaleDigits(language)

        return AnnualJalaliSummaryReport(
            vehicle = vehicle,
            jalaliYear = jalaliYear,
            isLeapYear = AppCalendar.isLeapYear(jalaliYear, calendarSystem),
            generatedOnJalali = generatedOnJalali,
            latestOdometerKm = stats.distanceStats.latestOdometerKm,
            totalSpentRials = totalSpentRials,
            fuelSpentRials = fuelSpentRials,
            otherSpentRials = otherSpentRials,
            entryCount = entryCount,
            pricedEntryCount = pricedEntryCount,
            unpricedEntryCount = unpricedEntryCount,
            totalFuelVolumeMl = totalFuelVolumeMl,
            fuelFillUpCount = fuelFillUpCount,
            totalDistanceKm = totalDistanceKm,
            averageCostPerKmToman = avgCostPerKm,
            categoryTotals = categoryTotals,
            monthlyTotals = monthlyTotals,
            highestSpendingMonth = highestMonth,
            lowestSpendingMonth = lowestMonth,
            totalIncomeRials = totalIncomeRials,
        )
    }

    fun categoryLabel(categoryKey: String, language: AppLanguage = AppLanguage.PERSIAN): String =
        when (language) {
            AppLanguage.PERSIAN -> when (categoryKey) {
                "fuel" -> "سوخت"
                "oil_change" -> "تعویض روغن"
                "repair" -> "تعمیر"
                "insurance" -> "بیمه"
                "wash" -> "کارواش"
                "parts" -> "تعویض قطعات"
                "other" -> "سایر"
                "income" -> "درآمد"
                else -> categoryKey
            }
            AppLanguage.ENGLISH -> when (categoryKey) {
                "fuel" -> "Fuel"
                "oil_change" -> "Oil change"
                "repair" -> "Repair"
                "insurance" -> "Insurance"
                "wash" -> "Car wash"
                "parts" -> "Parts"
                "other" -> "Other"
                "income" -> "Income"
                else -> categoryKey
            }
        }

    fun categoryLabelFa(categoryKey: String): String = categoryLabel(categoryKey, AppLanguage.PERSIAN)

    fun policySummary(
        entry: HistoryEntry,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): String? {
        if (!entry.category.equals("insurance", ignoreCase = true)) return null
        val parts = mutableListOf<String>()
        when (entry.policyType) {
            "third_party" -> parts.add(if (language == AppLanguage.PERSIAN) "شخص ثالث" else "Third-party")
            "body" -> parts.add(if (language == AppLanguage.PERSIAN) "بدنه" else "Comprehensive")
            else -> entry.policyType?.takeIf { it.isNotBlank() }?.let(parts::add)
        }
        entry.policyInsurer?.trim()?.takeIf { it.isNotEmpty() }?.let(parts::add)
        entry.policyExpiresOn?.let { exp ->
            val formattedExp = AppCalendar.formatDateInput(exp, calendarSystem, language)
                ?: exp.withLocaleDigits(language)
            val prefix = if (language == AppLanguage.PERSIAN) "انقضا" else "Expires"
            parts.add("$prefix $formattedExp")
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" / ")
    }

    fun policySummaryFa(entry: HistoryEntry): String? =
        policySummary(entry, CalendarSystem.JALALI, AppLanguage.PERSIAN)
}
