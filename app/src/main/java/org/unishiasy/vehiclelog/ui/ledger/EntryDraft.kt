package org.unishiasy.vehiclelog.ui.ledger

import androidx.annotation.StringRes
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.EntryWithReading
import org.unishiasy.vehiclelog.data.LinkedReadingEdit
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.allowsUnpricedEntry
import org.unishiasy.vehiclelog.data.normalizeEntryTags
import org.unishiasy.vehiclelog.data.parseEntryTags
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.parseFuelVolumeMl
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.TomanParseResult
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold

internal enum class EntryCategory(val key: String, @field:StringRes val label: Int) {
    Fuel("fuel", R.string.ledger_fuel),
    OilChange("oil_change", R.string.ledger_oil_change),
    Repair("repair", R.string.ledger_repair),
    Insurance("insurance", R.string.ledger_insurance),
    Wash("wash", R.string.ledger_wash),
    Parts("parts", R.string.ledger_parts),
    Other("other", R.string.ledger_other),
    Income("income", R.string.ledger_income),
}

internal enum class FuelPrice(val rialsPerLiter: Long?) {
    Quota(15_000),
    Standard(30_000),
    Higher(100_000),
    Custom(null),
}

internal fun autoPolicyExpiry(
    issuedDateInput: String,
    calendar: CalendarSystem = CalendarSystem.JALALI,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val gregorian = AppCalendar.parseDateInput(issuedDateInput, calendar) ?: return ""
    val plusOneYear = AppCalendar.addMonths(gregorian, 12, calendar) ?: return ""
    return AppCalendar.formatDateInput(plusOneYear, calendar, language).orEmpty()
}

internal fun autoPolicyExpiryJalali(issuedDateJalali: String): String =
    autoPolicyExpiry(issuedDateJalali, CalendarSystem.JALALI, AppLanguage.PERSIAN)

internal enum class EntryField {
    Mileage, Category, CustomTitle, PartName, Amount, Volume, UnitPrice, Date, Notes, StationName, Time,
    ServiceReminderPart,
    PolicyType, PolicyExpiry, PolicyInsurer, PolicyNumber, PolicyDiscount, PolicyCoverage,
    ServiceReminder,
    IncomeWorkHours, IncomeTripCount, IncomeCommission,
}

internal val commonCarPartsFa = listOf(
    "لنت ترمز",
    "تسمه تایم",
    "باتری",
    "شمع",
    "لاستیک",
    "جلوبندی",
    "دیسک و صفحه",
    "فیلتر",
)

internal val commonCarPartsEn = listOf(
    "Brake pads",
    "Timing belt",
    "Battery",
    "Spark plugs",
    "Tires",
    "Suspension",
    "Clutch kit",
    "Filter",
)

internal val commonCarParts = commonCarPartsFa

internal fun commonCarPartsFor(language: AppLanguage): List<String> = when (language) {
    AppLanguage.PERSIAN -> commonCarPartsFa
    AppLanguage.ENGLISH -> commonCarPartsEn
}

private const val PART_NOTE_PREFIX_FA = "قطعه: "
private const val PART_NOTE_PREFIX_EN = "Part: "
private const val CUSTOM_TITLE_PREFIX_FA = "عنوان: "
private const val CUSTOM_TITLE_PREFIX_EN = "Title: "

internal fun extractPartAndNotes(category: EntryCategory?, rawNotes: String?): Pair<String, String> {
    val text = rawNotes.orEmpty()
    if (category != EntryCategory.Repair && category != EntryCategory.Parts) return "" to text
    val lines = text.lines()
    val first = lines.firstOrNull().orEmpty()
    val matchedPrefix = when {
        first.startsWith(PART_NOTE_PREFIX_FA) -> PART_NOTE_PREFIX_FA
        first.startsWith(PART_NOTE_PREFIX_EN) -> PART_NOTE_PREFIX_EN
        else -> return "" to text
    }
    val part = first.removePrefix(matchedPrefix).trim()
    val rest = lines.drop(1).joinToString("\n").trimStart('\n')
    return part to rest
}

internal fun extractCustomTitleAndNotes(category: EntryCategory?, rawNotes: String?): Pair<String, String> {
    val text = rawNotes.orEmpty()
    if (category != EntryCategory.Other) return "" to text
    val lines = text.lines()
    val first = lines.firstOrNull().orEmpty()
    val matchedPrefix = when {
        first.startsWith(CUSTOM_TITLE_PREFIX_FA) -> CUSTOM_TITLE_PREFIX_FA
        first.startsWith(CUSTOM_TITLE_PREFIX_EN) -> CUSTOM_TITLE_PREFIX_EN
        else -> return "" to text
    }
    val title = first.removePrefix(matchedPrefix).trim()
    val rest = lines.drop(1).joinToString("\n").trimStart('\n')
    return title to rest
}

internal fun extractEntryTitleAndNotes(categoryKey: String, rawNotes: String?): Pair<String?, String> {
    val category = EntryCategory.entries.firstOrNull { it.key == categoryKey }
    return when (category) {
        EntryCategory.Other -> {
            val (title, rest) = extractCustomTitleAndNotes(category, rawNotes)
            title.takeIf { it.isNotBlank() } to rest
        }
        EntryCategory.Repair, EntryCategory.Parts -> {
            val (part, rest) = extractPartAndNotes(category, rawNotes)
            part.takeIf { it.isNotBlank() } to rest
        }
        else -> null to rawNotes.orEmpty()
    }
}

internal fun formatEntryDisplayTitle(
    categoryKey: String,
    rawNotes: String?,
    defaultCategoryLabel: String,
): String {
    val (extractedTitle, _) = extractEntryTitleAndNotes(categoryKey, rawNotes)
    if (extractedTitle.isNullOrBlank()) return defaultCategoryLabel
    return when (categoryKey) {
        EntryCategory.Other.key -> extractedTitle
        EntryCategory.Repair.key, EntryCategory.Parts.key -> "$defaultCategoryLabel · $extractedTitle"
        else -> defaultCategoryLabel
    }
}

internal fun combinePartAndNotes(
    category: EntryCategory?,
    partName: String,
    notes: String,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val trimmedNotes = notes.trim()
    if (category != EntryCategory.Repair && category != EntryCategory.Parts) return trimmedNotes
    val trimmedPart = partName.trim()
    if (trimmedPart.isEmpty()) return trimmedNotes
    val prefix = if (language == AppLanguage.ENGLISH) PART_NOTE_PREFIX_EN else PART_NOTE_PREFIX_FA
    val header = "$prefix$trimmedPart"
    return if (trimmedNotes.isEmpty()) header else "$header\n$trimmedNotes"
}

internal fun combineEntryStructuredNotes(
    category: EntryCategory?,
    partName: String,
    customTitle: String,
    notes: String,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    if (category == EntryCategory.Other) {
        val trimmedNotes = notes.trim()
        val trimmedTitle = customTitle.trim()
        if (trimmedTitle.isEmpty()) return trimmedNotes
        val prefix = if (language == AppLanguage.ENGLISH) CUSTOM_TITLE_PREFIX_EN else CUSTOM_TITLE_PREFIX_FA
        val header = "$prefix$trimmedTitle"
        return if (trimmedNotes.isEmpty()) header else "$header\n$trimmedNotes"
    }
    return combinePartAndNotes(category, partName, notes, language)
}

internal const val DEFAULT_SERVICE_INTERVAL_KM = 5_000L
internal const val DEFAULT_SERVICE_INTERVAL_MONTHS = 6
internal val serviceReminderKmIntervals = listOf(3_000L, 5_000L, 10_000L)
internal val serviceReminderMonthIntervals = listOf(3, 6, 12)

internal val EntryCategory.supportsServiceReminder: Boolean
    get() = this == EntryCategory.OilChange ||
        this == EntryCategory.Repair ||
        this == EntryCategory.Parts ||
        this == EntryCategory.Wash ||
        this == EntryCategory.Other

internal fun EntryCategory.defaultServiceReminderTitle(
    partName: String = "",
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val cleanPart = partName.trim()
    return when (language) {
        AppLanguage.PERSIAN -> when (this) {
            EntryCategory.OilChange -> "تعویض روغن بعدی"
            EntryCategory.Repair -> if (cleanPart.isNotEmpty()) "تعمیر بعدی: $cleanPart" else "پیگیری تعمیر بعدی"
            EntryCategory.Parts -> if (cleanPart.isNotEmpty()) "تعویض بعدی: $cleanPart" else "بازبینی قطعات بعدی"
            EntryCategory.Wash -> "کارواش بعدی"
            EntryCategory.Other -> if (cleanPart.isNotEmpty()) "یادآور بعدی: $cleanPart" else "یادآور هزینه بعدی"
            else -> ""
        }
        AppLanguage.ENGLISH -> when (this) {
            EntryCategory.OilChange -> "Next oil change"
            EntryCategory.Repair -> if (cleanPart.isNotEmpty()) "Next repair: $cleanPart" else "Next repair follow-up"
            EntryCategory.Parts -> if (cleanPart.isNotEmpty()) "Next replacement: $cleanPart" else "Next parts check"
            EntryCategory.Wash -> "Next car wash"
            EntryCategory.Other -> if (cleanPart.isNotEmpty()) "Next reminder: $cleanPart" else "Next expense reminder"
            else -> ""
        }
    }
}

internal fun formatFuelVolumeInput(
    volumeMl: Long,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val plain = java.math.BigDecimal.valueOf(volumeMl, 3).stripTrailingZeros().toPlainString()
    return when (language) {
        AppLanguage.PERSIAN -> AppFormatters.formatDigits(plain.replace('.', '٫'), language)
        AppLanguage.ENGLISH -> plain
    }
}

internal sealed interface OdometerConflictDetail {
    data class LowerThanEarlier(val earlierKm: Long, val earlierDateGregorian: String) : OdometerConflictDetail
    data class HigherThanLater(val laterKm: Long, val laterDateGregorian: String) : OdometerConflictDetail
}

internal fun findOdometerConflict(
    readings: List<OdometerReadingEntity>,
    occurredOnGregorian: String,
    kilometers: Long,
    excludedEntryId: String? = null,
    excludedReadingId: String? = null,
): OdometerConflictDetail? {
    val relevant = readings.filter { reading ->
        (excludedEntryId == null || reading.entryId != excludedEntryId) &&
            (excludedReadingId == null || reading.id != excludedReadingId)
    }
    val maxEarlier = relevant
        .filter { it.occurredOn < occurredOnGregorian }
        .maxWithOrNull(compareBy<OdometerReadingEntity> { it.kilometers }.thenBy { it.occurredOn })
    if (maxEarlier != null && kilometers < maxEarlier.kilometers) {
        return OdometerConflictDetail.LowerThanEarlier(maxEarlier.kilometers, maxEarlier.occurredOn)
    }
    val minLater = relevant
        .filter { it.occurredOn > occurredOnGregorian }
        .minWithOrNull(compareBy<OdometerReadingEntity> { it.kilometers }.thenBy { it.occurredOn })
    if (minLater != null && kilometers > minLater.kilometers) {
        return OdometerConflictDetail.HigherThanLater(minLater.kilometers, minLater.occurredOn)
    }
    return null
}

internal fun computeNextServiceDate(
    baseGregorian: String,
    months: Int,
    calendar: CalendarSystem = CalendarSystem.JALALI,
): String? =
    AppCalendar.addMonths(baseGregorian, months, calendar) ?: runCatching {
        LocalDate.parse(baseGregorian).plusMonths(months.toLong())
            .takeIf { it.year in 1..9999 }?.toString()
    }.getOrNull()

internal fun saturatingAddKilometers(baseKm: Long, intervalKm: Long): Long =
    if (baseKm > Long.MAX_VALUE - intervalKm) Long.MAX_VALUE else baseKm + intervalKm

internal data class EntryDraft(
    val vehicleId: String,
    val id: UUID,
    val createdAt: Long,
    val editing: Boolean = false,
    val category: EntryCategory? = EntryCategory.Fuel,
    val amount: String = "",
    val date: String = "",
    val originalGregorianDate: String? = null,
    val volume: String = "",
    val mileage: String = "",
    val originalMileage: Long? = null,
    val omitMileage: Boolean = false,
    val notes: String = "",
    val customTitle: String = "",
    val partName: String = "",
    val serviceReminderPartName: String = "",
    val stationName: String = "",
    val isFullTank: Boolean = false,
    val time: String = "",
    val policyType: String? = null,
    val policyExpiry: String = "",
    val policyReminder: Boolean = false,
    val policyInsurer: String = "",
    val policyNumber: String = "",
    val policyDiscountPercent: String = "",
    val policyCoverage: String = "",
    val originalFuelAmountRials: Long? = null,
    val originalFuelVolumeMl: Long? = null,
    val fuelPrice: FuelPrice? = null,
    val customFuelPrice: String = "",
    val autoFilledFuelField: EntryField? = null,
    val createServiceReminder: Boolean = false,
    val serviceReminderThreshold: ReminderThreshold? = null,
    val serviceReminderIntervalKm: Long = DEFAULT_SERVICE_INTERVAL_KM,
    val serviceReminderUseCustomKm: Boolean = false,
    val serviceReminderCustomKm: String = "",
    val serviceReminderIntervalMonths: Int = DEFAULT_SERVICE_INTERVAL_MONTHS,
    val serviceReminderUseCustomDate: Boolean = false,
    val serviceReminderCustomDate: String = "",
    val receiptPhotoUri: String? = null,
    val tags: List<String> = emptyList(),
    val saveAsTemplate: Boolean = false,
    val templateName: String = "",
    val incomeSource: String? = null,
    val incomeWorkHours: String = "",
    val incomeTripCount: String = "",
    val incomeCommissionPercent: Int? = null,
    val incomeCommissionAmount: String = "",
    val fuelType: String = "regular",
    val missedPreviousFillUp: Boolean = false,
    val mileageTripMode: Boolean = false,
) {
    companion object {
        fun create(
            vehicleId: String,
            clock: Clock,
            calendar: CalendarSystem = CalendarSystem.JALALI,
            language: AppLanguage = AppLanguage.PERSIAN,
        ): EntryDraft {
            val instant = clock.instant()
            val date = JalaliDates.captureDefaultDate(Clock.fixed(instant, ZoneOffset.UTC))
            val formattedDate = AppCalendar.formatDateInput(date.toString(), calendar, language).orEmpty()
            return EntryDraft(
                vehicleId, UUID.randomUUID(), instant.toEpochMilli(),
                date = formattedDate,
                policyExpiry = autoPolicyExpiry(formattedDate, calendar, language),
            )
        }

        fun edit(
            saved: EntryWithReading,
            calendar: CalendarSystem = CalendarSystem.JALALI,
            language: AppLanguage = AppLanguage.PERSIAN,
        ): EntryDraft? {
            val entry = saved.entry
            val id = runCatching { UUID.fromString(entry.id) }.getOrNull() ?: return null
            val category = EntryCategory.entries.firstOrNull { it.key == entry.category } ?: return null
            val formattedDate = AppCalendar.formatDateInput(entry.occurredOn, calendar, language)
            val (parsedPartName, afterPartNotes) = extractPartAndNotes(category, entry.notes)
            val (parsedCustomTitle, parsedNotes) = extractCustomTitleAndNotes(category, afterPartNotes)
            val hasCommission = category == EntryCategory.Income &&
                entry.commissionRials != null &&
                entry.commissionRials > 0L &&
                entry.amountRials != null
            val displayAmountRials = if (hasCommission) {
                entry.amountRials!! + entry.commissionRials!!
            } else {
                entry.amountRials
            }
            val workHoursText = entry.workMinutes?.takeIf { it > 0 }?.let { mins ->
                val hoursDecimal = java.math.BigDecimal.valueOf(mins.toLong())
                    .divide(java.math.BigDecimal.valueOf(60L), 2, java.math.RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
                if (language == AppLanguage.PERSIAN) {
                    AppFormatters.formatDigits(hoursDecimal.replace('.', '٫'), language)
                } else {
                    hoursDecimal
                }
            }.orEmpty()
            return EntryDraft(
                vehicleId = entry.vehicleId,
                id = id,
                createdAt = entry.createdAtEpochMillis,
                editing = true,
                category = category,
                amount = Money.formatTomanInput(displayAmountRials, language),
                date = formattedDate.orEmpty(),
                originalGregorianDate = entry.occurredOn.takeIf { formattedDate == null },
                volume = entry.fuelVolumeMl?.let { formatFuelVolumeInput(it, language) }.orEmpty(),
                mileage = saved.reading?.kilometers?.let { AppFormatters.formatDigits(it, language) }.orEmpty(),
                originalMileage = saved.reading?.kilometers,
                notes = parsedNotes,
                customTitle = parsedCustomTitle,
                partName = parsedPartName,
                stationName = entry.stationName.orEmpty(),
                isFullTank = entry.isFullTank,
                time = formatEntryTime(entry.occurredAtMinute, language).orEmpty(),
                policyType = entry.policyType,
                policyExpiry = entry.policyExpiresOn?.let { AppCalendar.formatDateInput(it, calendar, language) }.orEmpty(),
                policyReminder = entry.policyReminder,
                policyInsurer = entry.policyInsurer.orEmpty(),
                policyNumber = entry.policyNumber.orEmpty(),
                policyDiscountPercent = entry.policyDiscountPercent?.let { AppFormatters.formatDigits(it, language) }.orEmpty(),
                policyCoverage = Money.formatTomanInput(entry.policyCoverageRials, language),
                originalFuelAmountRials = entry.amountRials.takeIf { category == EntryCategory.Fuel },
                originalFuelVolumeMl = entry.fuelVolumeMl,
                fuelPrice = entry.fuelUnitPriceRialsPerLiter?.let { rate ->
                    FuelPrice.entries.firstOrNull { it.rialsPerLiter == rate } ?: FuelPrice.Custom
                },
                customFuelPrice = entry.fuelUnitPriceRialsPerLiter?.takeIf { rate ->
                    FuelPrice.entries.none { it.rialsPerLiter == rate }
                }?.let { Money.formatTomanInput(it, language) }.orEmpty(),
                receiptPhotoUri = entry.receiptPhotoUri,
                tags = parseEntryTags(entry.tags),
                incomeSource = entry.incomeSource,
                incomeWorkHours = workHoursText,
                incomeTripCount = entry.tripCount?.let { AppFormatters.formatDigits(it, language) }.orEmpty(),
                incomeCommissionAmount = if (hasCommission) Money.formatTomanInput(entry.commissionRials, language) else "",
                fuelType = entry.fuelType ?: "regular",
                missedPreviousFillUp = entry.missedPreviousFillUp,
            )
        }
    }

    fun savedFuelRate(language: AppLanguage = AppLanguage.PERSIAN): String? =
        Money.formatFuelUnitCost(originalFuelAmountRials, originalFuelVolumeMl, language)

    val savedFuelRate: String?
        get() = savedFuelRate(AppLanguage.PERSIAN)

    private val explicitFuelRateRials: Long?
        get() = when (fuelPrice) {
            FuelPrice.Custom -> (Money.parseToman(customFuelPrice) as? TomanParseResult.Amount)?.rials
            else -> fuelPrice?.rialsPerLiter
        }

    fun fuelAmountRials(volumeMl: Long? = parseFuelVolumeMl(volume)): Long? {
        if (volumeMl == null) return null
        if (fuelPrice != null) {
            val rate = explicitFuelRateRials ?: return null
            return Money.calculateFuelCost(rate, volumeMl)
        }
        val savedAmount = originalFuelAmountRials ?: return null
        val savedVolume = originalFuelVolumeMl ?: return null
        return if (volumeMl == savedVolume) savedAmount else Money.calculateFuelCost(savedAmount, volumeMl, savedVolume)
    }

    private val typedAmountRials: Long?
        get() = (Money.parseToman(amount) as? TomanParseResult.Amount)?.rials

    /** The paid total shown under the fuel form: the typed amount wins over a rate-based calculation. */
    val displayFuelTotalRials: Long?
        get() = typedAmountRials ?: fuelAmountRials()

    /**
     * Auto-calculates the 3rd fuel field whenever any 2 of {Volume, UnitPrice, Amount} are provided.
     * Respects manual overrides: only fills a field when it is blank/unset or was previously auto-filled.
     */
    fun withFuelAutoCalculation(
        editedField: EntryField,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): EntryDraft {
        if (category != EntryCategory.Fuel) return this
        var next = if (autoFilledFuelField == editedField) copy(autoFilledFuelField = null) else this

        val editedBlank = when (editedField) {
            EntryField.Volume -> next.volume.isBlank()
            EntryField.Amount -> next.amount.isBlank()
            EntryField.UnitPrice -> next.fuelPrice == null ||
                (next.fuelPrice == FuelPrice.Custom && next.customFuelPrice.isBlank())
            else -> false
        }
        if (editedBlank) {
            return when (next.autoFilledFuelField) {
                EntryField.Amount -> next.copy(amount = "", autoFilledFuelField = null)
                EntryField.Volume -> next.copy(volume = "", autoFilledFuelField = null)
                EntryField.UnitPrice -> next.copy(fuelPrice = null, customFuelPrice = "", autoFilledFuelField = null)
                else -> next
            }
        }

        val volMl = parseFuelVolumeMl(next.volume)
        val rateRials = next.explicitFuelRateRials
        val amtRials = next.typedAmountRials

        fun applyDerivedRate(derivedRials: Long): EntryDraft {
            val preset = FuelPrice.entries.firstOrNull { it.rialsPerLiter == derivedRials }
            return if (preset != null) {
                next.copy(fuelPrice = preset, customFuelPrice = "", autoFilledFuelField = EntryField.UnitPrice)
            } else {
                next.copy(
                    fuelPrice = FuelPrice.Custom,
                    customFuelPrice = Money.formatTomanInput(derivedRials, language),
                    autoFilledFuelField = EntryField.UnitPrice,
                )
            }
        }

        return when (editedField) {
            EntryField.Volume, EntryField.UnitPrice -> {
                if (volMl != null && rateRials != null &&
                    (next.amount.isBlank() || next.autoFilledFuelField == EntryField.Amount)
                ) {
                    val calcAmt = Money.calculateFuelCost(rateRials, volMl)
                    if (calcAmt != null) {
                        next.copy(amount = Money.formatTomanInput(calcAmt, language), autoFilledFuelField = EntryField.Amount)
                    } else {
                        next
                    }
                } else if (editedField == EntryField.Volume && volMl != null && amtRials != null &&
                    (next.fuelPrice == null || next.autoFilledFuelField == EntryField.UnitPrice)
                ) {
                    val derivedRate = Money.effectiveFuelUnitPriceRialsPerLiter(null, amtRials, volMl)
                    if (derivedRate != null) applyDerivedRate(derivedRate) else next
                } else {
                    next
                }
            }
            EntryField.Amount -> {
                if (amtRials != null && rateRials != null &&
                    (next.volume.isBlank() || next.autoFilledFuelField == EntryField.Volume)
                ) {
                    val calcVolMl = Money.calculateFuelVolumeMl(amtRials, rateRials)
                    if (calcVolMl != null) {
                        next.copy(volume = formatFuelVolumeInput(calcVolMl, language), autoFilledFuelField = EntryField.Volume)
                    } else {
                        next
                    }
                } else if (amtRials != null && volMl != null &&
                    (next.fuelPrice == null || next.autoFilledFuelField == EntryField.UnitPrice)
                ) {
                    val derivedRate = Money.effectiveFuelUnitPriceRialsPerLiter(null, amtRials, volMl)
                    if (derivedRate != null) applyDerivedRate(derivedRate) else next
                } else {
                    next
                }
            }
            else -> next
        }
    }

    /** Approximate per-liter rate implied by a typed amount and volume when no explicit rate is chosen. */
    fun derivedFuelRate(language: AppLanguage = AppLanguage.PERSIAN): String? =
        if (fuelPrice == null) {
            Money.formatFuelUnitCost(typedAmountRials, parseFuelVolumeMl(volume), language)
        } else {
            null
        }

    val derivedFuelRate: String?
        get() = derivedFuelRate(AppLanguage.PERSIAN)

    /** Computes live (netRials, commissionRials) for Income entries when a commission % or custom amount is set. */
    fun effectiveIncomeNetAndCommissionRials(): Pair<Long?, Long?> {
        if (category != EntryCategory.Income) return null to null
        val gross = (Money.parseToman(amount) as? TomanParseResult.Amount)?.rials ?: return null to null
        val pct = incomeCommissionPercent
        if (pct != null && pct > 0) {
            val commission = ((gross * pct) + 50L) / 100L
            val net = (gross - commission).takeIf { it > 0L }
            return net to commission
        }
        if (incomeCommissionAmount.isNotBlank()) {
            val commission = (Money.parseToman(incomeCommissionAmount) as? TomanParseResult.Amount)?.rials ?: return null to null
            val net = (gross - commission).takeIf { it > 0L }
            return net to commission
        }
        return gross to null
    }

    fun parsedValidKilometers(latestMileageKm: Long? = null): Long? {
        if (omitMileage || mileage.isBlank()) return null
        val digits = mileage.trim().normalizeInputDigits()
        val parsed = digits.takeIf { it.all { digit -> digit in '0'..'9' } }?.toLongOrNull() ?: return null
        return if (mileageTripMode && !editing && latestMileageKm != null) {
            if (parsed <= 0L) null else saturatingAddKilometers(latestMileageKm, parsed)
        } else {
            parsed
        }
    }

    fun effectiveServiceReminderThreshold(): ReminderThreshold =
        serviceReminderThreshold ?: if (parsedValidKilometers() != null) {
            ReminderThreshold.Mileage
        } else {
            ReminderThreshold.Date
        }

    fun effectiveServiceReminderIntervalKm(): Long? = if (!serviceReminderUseCustomKm) {
        serviceReminderIntervalKm
    } else {
        val digits = serviceReminderCustomKm.trim().normalizeInputDigits()
        digits.takeIf { it.isNotEmpty() && it.all { ch -> ch in '0'..'9' } }
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
    }

    fun validate(
        fallbackMileageKm: Long? = null,
        tankCapacityMl: Long? = null,
        calendar: CalendarSystem = CalendarSystem.JALALI,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): DraftValidation {
        val category = category ?: return DraftValidation.Invalid(
            mapOf(EntryField.Category to R.string.ledger_category_invalid),
        )
        val errors = mutableMapOf<EntryField, Int>()
        val isFuel = category == EntryCategory.Fuel
        val liters = volume.trim().takeIf { isFuel && it.isNotEmpty() }
        val volumeMl = if (liters != null) {
            parseFuelVolumeMl(liters).also { parsed ->
                if (parsed == null) {
                    errors[EntryField.Volume] = R.string.ledger_volume_invalid
                } else if (tankCapacityMl != null && parsed > tankCapacityMl) {
                    errors[EntryField.Volume] = R.string.ledger_volume_exceeds_tank
                }
            }
        } else {
            null
        }
        val explicitRate = if (isFuel) {
            if (fuelPrice == FuelPrice.Custom && explicitFuelRateRials == null) {
                errors[EntryField.UnitPrice] = R.string.ledger_fuel_price_invalid
            }
            explicitFuelRateRials
        } else {
            null
        }
        val rials = when (val parsed = Money.parseToman(amount)) {
            is TomanParseResult.Amount -> parsed.rials
            TomanParseResult.Blank -> {
                val calculated = if (isFuel && volumeMl != null) fuelAmountRials(volumeMl) else null
                if (calculated != null) {
                    calculated
                } else {
                    if (isFuel && volumeMl != null && fuelPrice != null && explicitFuelRateRials != null) {
                        errors[EntryField.UnitPrice] = R.string.ledger_fuel_total_invalid
                    } else if (isFuel && volumeMl != null && fuelPrice == null) {
                        errors[EntryField.Amount] = R.string.ledger_fuel_amount_or_rate_required
                    } else if (!allowsUnpricedEntry(category.key)) {
                        errors[EntryField.Amount] = R.string.ledger_amount_required
                    }
                    null
                }
            }
            TomanParseResult.Invalid -> {
                errors[EntryField.Amount] = R.string.ledger_amount_invalid
                null
            }
        }
        val gregorian = if (date.isBlank()) originalGregorianDate else AppCalendar.parseDateInput(date, calendar)
        if (gregorian == null) errors[EntryField.Date] = R.string.ledger_date_invalid
        val minute = time.trim().takeIf(String::isNotEmpty)?.let { text ->
            val parsed = runCatching {
                java.time.LocalTime.parse(text.normalizeInputDigits())
            }.getOrNull()
            if (parsed == null || text.length != 5) errors[EntryField.Time] = R.string.ledger_time_invalid
            parsed?.let { it.hour * 60 + it.minute }
        }
        val isPolicy = category == EntryCategory.Insurance
        val expiry = policyExpiry.takeIf { isPolicy && it.isNotBlank() }?.let {
            AppCalendar.parseDateInput(it, calendar)
        }
        val discountPercent = if (isPolicy && policyDiscountPercent.isNotBlank()) {
            val normalized = policyDiscountPercent.trim().normalizeInputDigits()
            val parsed = normalized.takeIf { it.all { ch -> ch in '0'..'9' } }?.toIntOrNull()
            if (parsed == null || parsed !in 0..100) {
                errors[EntryField.PolicyDiscount] = R.string.ledger_policy_discount_invalid
                null
            } else {
                parsed
            }
        } else {
            null
        }
        val coverageRials = if (isPolicy && policyCoverage.isNotBlank()) {
            when (val parsed = Money.parseToman(policyCoverage)) {
                is TomanParseResult.Amount -> parsed.rials
                TomanParseResult.Blank -> null
                TomanParseResult.Invalid -> {
                    errors[EntryField.PolicyCoverage] = R.string.ledger_policy_coverage_invalid
                    null
                }
            }
        } else {
            null
        }
        if (isPolicy) {
            if (!editing && policyType == null) errors[EntryField.PolicyType] = R.string.ledger_policy_type_required
            if (expiry == null && (policyExpiry.isNotBlank() || policyReminder) ||
                (expiry != null && (policyType == null || (gregorian != null && expiry < gregorian)))
            ) errors[EntryField.PolicyExpiry] = R.string.ledger_policy_expiry_invalid
        }
        val isIncome = category == EntryCategory.Income
        val parsedWorkMinutes = if (isIncome && incomeWorkHours.isNotBlank()) {
            val normalized = incomeWorkHours.trim().normalizeInputDigits().replace('٫', '.').replace(',', '.')
            val hours = normalized.toDoubleOrNull()
            val minutes = hours?.let { kotlin.math.round(it * 60.0).toInt() }
            if (minutes == null || minutes !in 1..1440) {
                errors[EntryField.IncomeWorkHours] = R.string.ledger_income_hours_invalid
                null
            } else {
                minutes
            }
        } else {
            null
        }
        val parsedTripCount = if (isIncome && incomeTripCount.isNotBlank()) {
            val normalized = incomeTripCount.trim().normalizeInputDigits()
            val trips = normalized.takeIf { it.all { ch -> ch in '0'..'9' } }?.toIntOrNull()
            if (trips == null || trips !in 1..500) {
                errors[EntryField.IncomeTripCount] = R.string.ledger_income_trips_invalid
                null
            } else {
                trips
            }
        } else {
            null
        }
        var finalAmountRials = rials
        var parsedCommissionRials: Long? = null
        if (isIncome && rials != null) {
            val pct = incomeCommissionPercent
            if (pct != null && pct > 0) {
                val commission = ((rials * pct) + 50L) / 100L
                val net = rials - commission
                if (net <= 0L) {
                    errors[EntryField.IncomeCommission] = R.string.ledger_income_commission_invalid
                } else {
                    finalAmountRials = net
                    parsedCommissionRials = commission
                }
            } else if (incomeCommissionAmount.isNotBlank()) {
                when (val parsedComm = Money.parseToman(incomeCommissionAmount)) {
                    is TomanParseResult.Amount -> {
                        val net = rials - parsedComm.rials
                        if (net <= 0L) {
                            errors[EntryField.IncomeCommission] = R.string.ledger_income_commission_invalid
                        } else {
                            finalAmountRials = net
                            parsedCommissionRials = parsedComm.rials
                        }
                    }
                    TomanParseResult.Blank -> Unit
                    TomanParseResult.Invalid -> {
                        errors[EntryField.IncomeCommission] = R.string.ledger_income_commission_invalid
                    }
                }
            }
        }
        val requiresMileage = (category == EntryCategory.OilChange ||
            category == EntryCategory.Repair ||
            category == EntryCategory.Parts) && !(editing && originalMileage == null)
        val kilometers = if (omitMileage || mileage.isBlank()) {
            if (requiresMileage && !omitMileage) {
                errors[EntryField.Mileage] = R.string.ledger_mileage_required
            }
            null
        } else {
            val parsed = parsedValidKilometers(fallbackMileageKm)
            if (parsed == null) errors[EntryField.Mileage] = R.string.ledger_mileage_invalid
            parsed
        }
        val reminderPart = serviceReminderPartName.trim()
            .ifEmpty { partName.trim() }
            .ifEmpty { if (category == EntryCategory.Other) customTitle.trim() else "" }
        val serviceReminder = if (!editing && category.supportsServiceReminder && createServiceReminder && gregorian != null) {
            fun resolveDueOn(): String? = if (serviceReminderUseCustomDate) {
                val parsedDue = AppCalendar.parseDateInput(serviceReminderCustomDate, calendar)
                if (parsedDue == null || parsedDue < gregorian) {
                    errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_custom_date_invalid
                    null
                } else {
                    parsedDue
                }
            } else {
                computeNextServiceDate(gregorian, serviceReminderIntervalMonths, calendar).also {
                    if (it == null) {
                        errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_date_overflow
                    }
                }
            }

            fun resolveDueKm(): Long? {
                val baseKm = kilometers ?: fallbackMileageKm
                val intervalKm = effectiveServiceReminderIntervalKm()
                return when {
                    baseKm == null -> {
                        if (!errors.containsKey(EntryField.Mileage)) {
                            errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_mileage_required
                        }
                        null
                    }
                    intervalKm == null -> {
                        errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_custom_km_invalid
                        null
                    }
                    else -> saturatingAddKilometers(baseKm, intervalKm)
                }
            }

            when (effectiveServiceReminderThreshold()) {
                ReminderThreshold.Mileage -> resolveDueKm()?.let { dueKm ->
                    ReminderInput(
                        title = category.defaultServiceReminderTitle(reminderPart, language),
                        dueOn = null,
                        dueKilometers = dueKm,
                    )
                }
                ReminderThreshold.Date -> resolveDueOn()?.let { dueOn ->
                    ReminderInput(
                        title = category.defaultServiceReminderTitle(reminderPart, language),
                        dueOn = dueOn,
                        dueKilometers = null,
                    )
                }
                ReminderThreshold.Both -> {
                    val dueKm = resolveDueKm()
                    val dueOn = resolveDueOn()
                    if (dueKm != null && dueOn != null) {
                        ReminderInput(
                            title = category.defaultServiceReminderTitle(reminderPart, language),
                            dueOn = dueOn,
                            dueKilometers = dueKm,
                        )
                    } else {
                        null
                    }
                }
            }
        } else {
            null
        }
        if (errors.isNotEmpty() || gregorian == null) return DraftValidation.Invalid(errors)

        val edit = when {
            omitMileage || (kilometers == null && originalMileage != null) -> LinkedReadingEdit.Remove
            kilometers == null || kilometers == originalMileage -> LinkedReadingEdit.Keep
            else -> LinkedReadingEdit.Set(kilometers)
        }
        return DraftValidation.Valid(
            EntryInput(
                vehicleId = vehicleId,
                category = category.key,
                occurredOn = gregorian,
                amountRials = finalAmountRials,
                fuelVolumeLiters = liters,
                notes = combineEntryStructuredNotes(category, partName, customTitle, notes, language),
                stationName = stationName.trim().takeIf { (isFuel || category == EntryCategory.Wash) && it.isNotBlank() },
                isFullTank = isFullTank && category == EntryCategory.Fuel,
                occurredAtMinute = minute,
                policyType = policyType.takeIf { isPolicy },
                policyExpiresOn = expiry,
                policyReminder = isPolicy && policyReminder,
                policyInsurer = policyInsurer.trim().takeIf { isPolicy && it.isNotEmpty() },
                fuelUnitPriceRialsPerLiter = explicitRate,
                policyNumber = policyNumber.trim().takeIf { isPolicy && it.isNotEmpty() },
                policyDiscountPercent = discountPercent.takeIf { isPolicy },
                policyCoverageRials = coverageRials.takeIf { isPolicy },
                receiptPhotoUri = receiptPhotoUri?.trim()?.takeIf { it.isNotEmpty() },
                tags = normalizeEntryTags(tags),
                incomeSource = incomeSource.takeIf { isIncome },
                workMinutes = parsedWorkMinutes.takeIf { isIncome },
                tripCount = parsedTripCount.takeIf { isIncome },
                commissionRials = parsedCommissionRials.takeIf { isIncome },
                fuelType = fuelType.takeIf { isFuel },
                missedPreviousFillUp = isFuel && missedPreviousFillUp,
            ),
            kilometers,
            edit,
            serviceReminder,
        )
    }
}

internal sealed interface DraftValidation {
    data class Invalid(val errors: Map<EntryField, Int>) : DraftValidation
    data class Valid(
        val input: EntryInput,
        val kilometers: Long?,
        val readingEdit: LinkedReadingEdit,
        val serviceReminder: ReminderInput? = null,
    ) : DraftValidation
}

internal fun formatEntryTime(minute: Int?, language: AppLanguage = AppLanguage.PERSIAN): String? = minute?.let {
    "${(it / 60).toString().padStart(2, '0')}:${(it % 60).toString().padStart(2, '0')}".withLocaleDigits(language)
}

internal fun formatEntryDate(
    occurredOn: String,
    minute: Int?,
    calendar: CalendarSystem = CalendarSystem.JALALI,
    language: AppLanguage = AppLanguage.PERSIAN,
): String {
    val day = AppCalendar.formatDate(occurredOn, calendar, language)
        ?: "\u2066${occurredOn.withLocaleDigits(language)}\u2069"
    return formatEntryTime(minute, language)?.let { "$day · \u2066$it\u2069" } ?: day
}
