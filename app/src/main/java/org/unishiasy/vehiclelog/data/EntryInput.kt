package org.unishiasy.vehiclelog.data

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

data class EntryInput(
    val vehicleId: String,
    val category: String,
    val occurredOn: String,
    val amountRials: Long? = null,
    val fuelVolumeLiters: String? = null,
    val notes: String? = null,
    val stationName: String? = null,
    val isFullTank: Boolean = false,
    val occurredAtMinute: Int? = null,
    val policyType: String? = null,
    val policyExpiresOn: String? = null,
    val policyReminder: Boolean = false,
    val policyInsurer: String? = null,
    val fuelUnitPriceRialsPerLiter: Long? = null,
    val policyNumber: String? = null,
    val policyDiscountPercent: Int? = null,
    val policyCoverageRials: Long? = null,
    val receiptPhotoUri: String? = null,
    val tags: String? = null,
    val incomeSource: String? = null,
    val workMinutes: Int? = null,
    val tripCount: Int? = null,
    val commissionRials: Long? = null,
    val fuelType: String? = null,
    val missedPreviousFillUp: Boolean = false,
)

val FUEL_TYPE_KEYS: List<String> = listOf(
    "regular",
    "super",
    "cng",
    "diesel",
)

val INCOME_SOURCE_KEYS: List<String> = listOf(
    "snapp",
    "tapsi",
    "maxim",
    "taxi",
    "delivery",
    "charter",
    "other_income",
)

internal fun isValidIncomeDetails(
    category: String,
    incomeSource: String?,
    workMinutes: Int?,
    tripCount: Int?,
    commissionRials: Long?,
): Boolean {
    if (category != "income") {
        return incomeSource.isNullOrBlank() &&
            workMinutes == null &&
            tripCount == null &&
            commissionRials == null
    }
    if (incomeSource != null && incomeSource !in INCOME_SOURCE_KEYS) return false
    if (workMinutes != null && workMinutes !in 1..1440) return false
    if (tripCount != null && tripCount !in 1..500) return false
    if (commissionRials != null && commissionRials < 0L) return false
    return true
}

private const val MAX_ENTRY_TAGS = 6
private const val MAX_ENTRY_TAG_LENGTH = 32

internal fun parseEntryTags(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val seen = LinkedHashSet<String>()
    val result = mutableListOf<String>()
    for (part in raw.split(',', '،')) {
        val cleaned = part.trim().take(MAX_ENTRY_TAG_LENGTH)
        if (cleaned.isNotEmpty() && seen.add(cleaned.lowercase())) {
            result.add(cleaned)
            if (result.size >= MAX_ENTRY_TAGS) break
        }
    }
    return result
}

internal fun normalizeEntryTags(tags: Iterable<String>): String? {
    val parsed = parseEntryTags(tags.joinToString(","))
    return parsed.takeIf { it.isNotEmpty() }?.joinToString(",")
}

internal fun normalizeEntryTags(raw: String?): String? =
    parseEntryTags(raw).takeIf { it.isNotEmpty() }?.joinToString(",")

internal fun policyReminderId(entryId: UUID): UUID =
    UUID.nameUUIDFromBytes("policy-expiry:$entryId".toByteArray())

internal fun policyReminderId(entryId: String): String =
    UUID.nameUUIDFromBytes("policy-expiry:$entryId".toByteArray()).toString()

internal fun isValidPolicy(category: String, issuedOn: String, type: String?, expiry: String?, reminder: Boolean): Boolean {
    if (type == null) return expiry == null && !reminder
    if (category != "insurance" || type !in setOf("third_party", "body")) return false
    if (expiry == null) return !reminder
    return isValidOccurrenceDate(expiry) && expiry >= issuedOn
}

internal fun isValidPolicyDetails(
    category: String,
    policyInsurer: String?,
    policyNumber: String?,
    policyDiscountPercent: Int?,
    policyCoverageRials: Long?,
): Boolean {
    if (category != "insurance") {
        return policyInsurer.isNullOrBlank() &&
            policyNumber.isNullOrBlank() &&
            policyDiscountPercent == null &&
            policyCoverageRials == null
    }
    if (policyDiscountPercent != null && policyDiscountPercent !in 0..100) return false
    if (policyCoverageRials != null && policyCoverageRials <= 0L) return false
    return true
}

private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
private val litersPattern = Regex("[0-9]+(?:\\.[0-9]{1,3})?")

internal fun isValidOccurrenceDate(value: String): Boolean {
    if (!datePattern.matches(value)) return false
    return try {
        LocalDate.parse(value).year > 0
    } catch (_: DateTimeParseException) {
        false
    }
}

internal fun parseFuelVolumeMl(value: String): Long? {
    val normalized = value.trim().map { character ->
        when (character) {
            in '۰'..'۹', in '٠'..'٩' -> '0' + character.digitToInt()
            '٫' -> '.'
            else -> character
        }
    }.joinToString("")
    if (!litersPattern.matches(normalized)) return null

    return try {
        normalized.toBigDecimal().movePointRight(3).longValueExact().takeIf { it > 0 }
    } catch (_: ArithmeticException) {
        null
    }
}
