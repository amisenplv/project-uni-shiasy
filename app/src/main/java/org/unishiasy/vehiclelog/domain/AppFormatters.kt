package org.unishiasy.vehiclelog.domain

import java.util.Locale
import org.unishiasy.vehiclelog.ui.settings.AppLanguage

internal fun String.withLocaleDigits(language: AppLanguage): String = when (language) {
    AppLanguage.PERSIAN -> normalizeInputDigits().withPersianDigits()
    AppLanguage.ENGLISH -> normalizeInputDigits()
}

internal fun Long.toLocaleGroupedDigits(language: AppLanguage): String = when (language) {
    AppLanguage.PERSIAN -> toPersianGroupedDigits()
    AppLanguage.ENGLISH -> String.format(Locale.US, "%,d", this)
}

internal fun Int.toLocaleGroupedDigits(language: AppLanguage): String =
    toLong().toLocaleGroupedDigits(language)

internal object AppFormatters {
    fun formatDigits(text: String, language: AppLanguage): String = text.withLocaleDigits(language)

    fun formatDigits(value: Long, language: AppLanguage): String =
        value.toString().withLocaleDigits(language)

    fun formatDigits(value: Int, language: AppLanguage): String =
        value.toString().withLocaleDigits(language)

    fun formatGrouped(value: Long, language: AppLanguage): String =
        value.toLocaleGroupedDigits(language)

    fun formatGrouped(value: Int, language: AppLanguage): String =
        value.toLocaleGroupedDigits(language)

    fun formatDecimal(value: Double, decimals: Int = 1, language: AppLanguage): String {
        val raw = String.format(Locale.US, "%.${decimals}f", value)
        return when (language) {
            AppLanguage.PERSIAN -> raw.replace('.', '٫').withPersianDigits()
            AppLanguage.ENGLISH -> raw
        }
    }

    fun formatPercent(value: Double, decimals: Int = 1, language: AppLanguage): String {
        val num = formatDecimal(value, decimals, language)
        return when (language) {
            AppLanguage.PERSIAN -> "$num٪"
            AppLanguage.ENGLISH -> "$num%"
        }
    }
}
