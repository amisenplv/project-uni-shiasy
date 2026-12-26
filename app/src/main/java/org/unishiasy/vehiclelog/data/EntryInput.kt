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
)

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
