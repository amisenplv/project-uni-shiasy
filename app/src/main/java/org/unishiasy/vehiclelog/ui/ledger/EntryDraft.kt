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
import org.unishiasy.vehiclelog.data.parseFuelVolumeMl
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.TomanParseResult
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.domain.withPersianDigits
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold

internal enum class EntryCategory(val key: String, @field:StringRes val label: Int) {
    Fuel("fuel", R.string.ledger_fuel),
    OilChange("oil_change", R.string.ledger_oil_change),
    Repair("repair", R.string.ledger_repair),
    Insurance("insurance", R.string.ledger_insurance),
    Wash("wash", R.string.ledger_wash),
    Parts("parts", R.string.ledger_parts),
    Other("other", R.string.ledger_other),
}

internal enum class FuelPrice(val rialsPerLiter: Long?) {
    Quota(15_000),
    Standard(50_000),
    Higher(100_000),
    Custom(null),
}

internal fun autoPolicyExpiryJalali(issuedDateJalali: String): String {
    val gregorian = JalaliDates.parseJalali(issuedDateJalali) ?: return ""
    val plusOneYear = JalaliDates.addMonths(gregorian, 12) ?: return ""
    return JalaliDates.formatJalaliInput(plusOneYear).orEmpty()
}

internal enum class EntryField { Category, Amount, Volume, UnitPrice, Date, Mileage, Notes, StationName, Time, PolicyType, PolicyExpiry, PolicyInsurer, ServiceReminder }

internal const val DEFAULT_SERVICE_INTERVAL_KM = 5_000L
internal const val DEFAULT_SERVICE_INTERVAL_MONTHS = 6
internal val serviceReminderKmIntervals = listOf(3_000L, 5_000L, 10_000L)
internal val serviceReminderMonthIntervals = listOf(3, 6, 12)

internal val EntryCategory.supportsServiceReminder: Boolean
    get() = this == EntryCategory.OilChange || this == EntryCategory.Repair || this == EntryCategory.Parts

internal fun EntryCategory.defaultServiceReminderTitle(): String = when (this) {
    EntryCategory.OilChange -> "تعویض روغن بعدی"
    EntryCategory.Repair -> "پیگیری تعمیر بعدی"
    EntryCategory.Parts -> "بازبینی قطعات بعدی"
    else -> ""
}

internal fun computeNextServiceDate(baseGregorian: String, months: Int): String? =
    JalaliDates.addMonths(baseGregorian, months) ?: runCatching {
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
    val stationName: String = "",
    val isFullTank: Boolean = false,
    val time: String = "",
    val policyType: String? = null,
    val policyExpiry: String = "",
    val policyReminder: Boolean = false,
    val policyInsurer: String = "",
    val originalFuelAmountRials: Long? = null,
    val originalFuelVolumeMl: Long? = null,
    val fuelPrice: FuelPrice? = null,
    val customFuelPrice: String = "",
    val createServiceReminder: Boolean = false,
    val serviceReminderThreshold: ReminderThreshold? = null,
    val serviceReminderIntervalKm: Long = DEFAULT_SERVICE_INTERVAL_KM,
    val serviceReminderIntervalMonths: Int = DEFAULT_SERVICE_INTERVAL_MONTHS,
) {
    companion object {
        fun create(vehicleId: String, clock: Clock): EntryDraft {
            val instant = clock.instant()
            val date = JalaliDates.captureDefaultDate(Clock.fixed(instant, ZoneOffset.UTC))
            val jalaliDate = JalaliDates.formatJalaliInput(date.toString()).orEmpty()
            return EntryDraft(
                vehicleId, UUID.randomUUID(), instant.toEpochMilli(),
                date = jalaliDate,
                policyExpiry = autoPolicyExpiryJalali(jalaliDate),
            )
        }

        fun edit(saved: EntryWithReading): EntryDraft? {
            val entry = saved.entry
            val id = runCatching { UUID.fromString(entry.id) }.getOrNull() ?: return null
            val category = EntryCategory.entries.firstOrNull { it.key == entry.category } ?: return null
            val jalali = JalaliDates.formatJalaliInput(entry.occurredOn)
            return EntryDraft(
                vehicleId = entry.vehicleId,
                id = id,
                createdAt = entry.createdAtEpochMillis,
                editing = true,
                category = category,
                amount = Money.formatTomanInput(entry.amountRials),
                date = jalali.orEmpty(),
                originalGregorianDate = entry.occurredOn.takeIf { jalali == null },
                volume = entry.fuelVolumeMl?.let {
                    java.math.BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
                        .replace('.', '٫').withPersianDigits()
                }.orEmpty(),
                mileage = saved.reading?.kilometers?.toString()?.withPersianDigits().orEmpty(),
                originalMileage = saved.reading?.kilometers,
                notes = entry.notes.orEmpty(),
                stationName = entry.stationName.orEmpty(),
                isFullTank = entry.isFullTank,
                time = formatEntryTime(entry.occurredAtMinute).orEmpty(),
                policyType = entry.policyType,
                policyExpiry = entry.policyExpiresOn?.let(JalaliDates::formatJalaliInput).orEmpty(),
                policyReminder = entry.policyReminder,
                policyInsurer = entry.policyInsurer.orEmpty(),
                originalFuelAmountRials = entry.amountRials.takeIf { category == EntryCategory.Fuel },
                originalFuelVolumeMl = entry.fuelVolumeMl,
                fuelPrice = entry.fuelUnitPriceRialsPerLiter?.let { rate ->
                    FuelPrice.entries.firstOrNull { it.rialsPerLiter == rate } ?: FuelPrice.Custom
                },
                customFuelPrice = entry.fuelUnitPriceRialsPerLiter?.takeIf { rate ->
                    FuelPrice.entries.none { it.rialsPerLiter == rate }
                }?.let { Money.formatTomanInput(it) }.orEmpty(),
            )
        }
    }

    val savedFuelRate: String?
        get() = Money.formatFuelUnitCost(originalFuelAmountRials, originalFuelVolumeMl)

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

    /** Approximate per-liter rate implied by a typed amount and volume when no explicit rate is chosen. */
    val derivedFuelRate: String?
        get() = if (fuelPrice == null) {
            Money.formatFuelUnitCost(typedAmountRials, parseFuelVolumeMl(volume))
        } else {
            null
        }

    fun parsedValidKilometers(): Long? {
        if (omitMileage || mileage.isBlank()) return null
        val digits = mileage.trim().normalizeInputDigits()
        return digits.takeIf { it.all { digit -> digit in '0'..'9' } }?.toLongOrNull()
    }

    fun effectiveServiceReminderThreshold(): ReminderThreshold =
        serviceReminderThreshold ?: if (parsedValidKilometers() != null) {
            ReminderThreshold.Mileage
        } else {
            ReminderThreshold.Date
        }

    fun validate(fallbackMileageKm: Long? = null): DraftValidation {
        val category = category ?: return DraftValidation.Invalid(
            mapOf(EntryField.Category to R.string.ledger_category_invalid),
        )
        val errors = mutableMapOf<EntryField, Int>()
        val isFuel = category == EntryCategory.Fuel
        val liters = volume.trim().takeIf { isFuel && it.isNotEmpty() }
        val volumeMl = if (liters != null) {
            parseFuelVolumeMl(liters).also { parsed ->
                if (parsed == null) errors[EntryField.Volume] = R.string.ledger_volume_invalid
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
        val gregorian = if (date.isBlank()) originalGregorianDate else JalaliDates.parseJalali(date)
        if (gregorian == null) errors[EntryField.Date] = R.string.ledger_date_invalid
        val minute = time.trim().takeIf(String::isNotEmpty)?.let { text ->
            val parsed = runCatching {
                java.time.LocalTime.parse(text.normalizeInputDigits())
            }.getOrNull()
            if (parsed == null || text.length != 5) errors[EntryField.Time] = R.string.ledger_time_invalid
            parsed?.let { it.hour * 60 + it.minute }
        }
        val isPolicy = category == EntryCategory.Insurance
        val expiry = policyExpiry.takeIf { isPolicy && it.isNotBlank() }?.let(JalaliDates::parseJalali)
        if (isPolicy) {
            if (!editing && policyType == null) errors[EntryField.PolicyType] = R.string.ledger_policy_type_required
            if (expiry == null && (policyExpiry.isNotBlank() || policyReminder) ||
                (expiry != null && (policyType == null || (gregorian != null && expiry < gregorian)))
            ) errors[EntryField.PolicyExpiry] = R.string.ledger_policy_expiry_invalid
        }
        val kilometers = if (omitMileage || mileage.isBlank()) {
            null
        } else {
            val parsed = parsedValidKilometers()
            if (parsed == null) errors[EntryField.Mileage] = R.string.ledger_mileage_invalid
            parsed
        }
        val serviceReminder = if (!editing && category.supportsServiceReminder && createServiceReminder && gregorian != null) {
            when (effectiveServiceReminderThreshold()) {
                ReminderThreshold.Mileage -> {
                    val baseKm = kilometers ?: fallbackMileageKm
                    if (baseKm == null) {
                        if (!errors.containsKey(EntryField.Mileage)) {
                            errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_mileage_required
                        }
                        null
                    } else {
                        ReminderInput(
                            title = category.defaultServiceReminderTitle(),
                            dueOn = null,
                            dueKilometers = saturatingAddKilometers(baseKm, serviceReminderIntervalKm),
                        )
                    }
                }
                ReminderThreshold.Date -> {
                    val dueOn = computeNextServiceDate(gregorian, serviceReminderIntervalMonths)
                    if (dueOn == null) {
                        errors[EntryField.ServiceReminder] = R.string.entry_service_reminder_date_overflow
                        null
                    } else {
                        ReminderInput(
                            title = category.defaultServiceReminderTitle(),
                            dueOn = dueOn,
                            dueKilometers = null,
                        )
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
                amountRials = rials,
                fuelVolumeLiters = liters,
                notes = notes,
                stationName = stationName.trim().takeIf { it.isNotBlank() },
                isFullTank = isFullTank && category == EntryCategory.Fuel,
                occurredAtMinute = minute,
                policyType = policyType.takeIf { isPolicy },
                policyExpiresOn = expiry,
                policyReminder = isPolicy && policyReminder,
                policyInsurer = policyInsurer.trim().takeIf { isPolicy && it.isNotEmpty() },
                fuelUnitPriceRialsPerLiter = explicitRate,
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

internal fun formatEntryTime(minute: Int?): String? = minute?.let {
    "${(it / 60).toString().padStart(2, '0')}:${(it % 60).toString().padStart(2, '0')}".withPersianDigits()
}

internal fun formatEntryDate(occurredOn: String, minute: Int?): String {
    val day = JalaliDates.formatGregorian(occurredOn) ?: "\u2066${occurredOn.withPersianDigits()}\u2069"
    return formatEntryTime(minute)?.let { "$day · \u2066$it\u2069" } ?: day
}
