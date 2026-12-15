package org.unishiasy.vehiclelog.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import org.unishiasy.vehiclelog.ui.settings.AppLanguage

internal sealed interface TomanParseResult {
    data class Amount(val rials: Long) : TomanParseResult
    data object Blank : TomanParseResult
    data object Invalid : TomanParseResult
}

internal object Money {
    private const val rialsPerToman = 10
    private val amountPattern = Regex(
        """([0-9]++|[0-9]{1,3}(?:,[0-9]{3})++|[0-9]{1,3}(?:٬[0-9]{3})++)(?:[.٫]([0-9]))?""",
    )

    // The caller passes Blank as null to the existing category validation.
    fun parseToman(input: String): TomanParseResult {
        val text = input.trim()
        if (text.isEmpty()) return TomanParseResult.Blank
        val match = amountPattern.matchEntire(text.normalizeInputDigits()) ?: return TomanParseResult.Invalid
        val (whole, fraction) = match.destructured
        val wholeDigits = whole.replace(",", "").replace("٬", "")
        val rials = (wholeDigits + fraction.ifEmpty { "0" }).toLongOrNull()
        return if (rials != null && rials > 0) TomanParseResult.Amount(rials) else TomanParseResult.Invalid
    }

    fun formatTomanInput(amountRials: Long?, language: AppLanguage = AppLanguage.PERSIAN): String {
        if (amountRials == null) return ""
        require(amountRials > 0)
        return formatTomanTotal(BigInteger.valueOf(amountRials), language)
    }

    fun formatTomanTotal(amountRials: BigInteger, language: AppLanguage = AppLanguage.PERSIAN): String {
        val (wholeToman, remainder) = amountRials.abs().divideAndRemainder(BigInteger.valueOf(rialsPerToman.toLong()))
        val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
        val decimalSep = if (language == AppLanguage.PERSIAN) "٫" else "."
        val whole = wholeToman.toString().reversed().chunked(3).joinToString(groupSep).reversed()
        val amount = if (remainder == BigInteger.ZERO) whole else "$whole$decimalSep$remainder"
        val sign = if (amountRials.signum() < 0) {
            if (language == AppLanguage.PERSIAN) "−" else "-"
        } else {
            ""
        }
        return "$sign$amount".withLocaleDigits(language)
    }

    fun calculateFuelCost(priceRials: Long, volumeMl: Long, pricedVolumeMl: Long = 1_000): Long? {
        if (priceRials <= 0 || volumeMl <= 0 || pricedVolumeMl <= 0) return null
        return try {
            BigDecimal.valueOf(priceRials).multiply(BigDecimal.valueOf(volumeMl))
                .divide(BigDecimal.valueOf(pricedVolumeMl), 0, RoundingMode.HALF_EVEN)
                .longValueExact().takeIf { it > 0 }
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun calculateFuelVolumeMl(amountRials: Long, priceRialsPerLiter: Long): Long? {
        if (amountRials <= 0L || priceRialsPerLiter <= 0L) return null
        return try {
            val litersTwoDecimals = BigDecimal.valueOf(amountRials)
                .divide(BigDecimal.valueOf(priceRialsPerLiter), 2, RoundingMode.HALF_EVEN)
            val roundedMl = litersTwoDecimals.movePointRight(3).longValueExact()
            if (roundedMl > 0L) {
                roundedMl
            } else {
                BigDecimal.valueOf(amountRials)
                    .multiply(BigDecimal.valueOf(1_000L))
                    .divide(BigDecimal.valueOf(priceRialsPerLiter), 0, RoundingMode.HALF_EVEN)
                    .longValueExact()
                    .takeIf { it > 0L }
            }
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun formatFuelUnitCost(
        amountRials: Long?,
        volumeMl: Long?,
        language: AppLanguage = AppLanguage.PERSIAN,
    ): String? {
        if (amountRials == null || volumeMl == null || volumeMl <= 0) return null
        val tomanPerLiter = BigDecimal.valueOf(amountRials, 1)
            .divide(BigDecimal.valueOf(volumeMl, 3), 0, RoundingMode.HALF_EVEN)
        return formatTomanTotal(tomanPerLiter.toBigIntegerExact().multiply(BigInteger.TEN), language)
    }

    fun effectiveFuelUnitPriceRialsPerLiter(
        explicitUnitPriceRialsPerLiter: Long?,
        amountRials: Long?,
        fuelVolumeMl: Long?,
    ): Long? {
        if (explicitUnitPriceRialsPerLiter != null && explicitUnitPriceRialsPerLiter > 0L) {
            return explicitUnitPriceRialsPerLiter
        }
        if (amountRials == null || amountRials <= 0L || fuelVolumeMl == null || fuelVolumeMl <= 0L) {
            return null
        }
        return try {
            BigDecimal.valueOf(amountRials)
                .multiply(BigDecimal.valueOf(1_000L))
                .divide(BigDecimal.valueOf(fuelVolumeMl), 0, RoundingMode.HALF_EVEN)
                .longValueExact()
                .takeIf { it > 0L }
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun formatTomanLabel(amountRials: Long?, language: AppLanguage = AppLanguage.PERSIAN): String = when (language) {
        AppLanguage.PERSIAN -> if (amountRials == null) "مبلغ ثبت نشده" else "${formatTomanInput(amountRials, language)} تومان"
        AppLanguage.ENGLISH -> if (amountRials == null) "Amount not set" else "${formatTomanInput(amountRials, language)} Toman"
    }
}
