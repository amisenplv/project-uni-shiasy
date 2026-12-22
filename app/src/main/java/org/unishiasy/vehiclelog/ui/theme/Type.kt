package org.unishiasy.vehiclelog.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.settings.AppLanguage

private val PersianLocales = LocaleList("fa")
private val EnglishLocales = LocaleList("en")

@OptIn(ExperimentalTextApi::class)
val VazirmatnFontFamily = FontFamily(
    Font(
        R.font.vazirmatn,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight)),
    ),
    Font(
        R.font.vazirmatn,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Medium.weight)),
    ),
    Font(
        R.font.vazirmatn,
        FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.SemiBold.weight)),
    ),
    Font(
        R.font.vazirmatn,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight)),
    ),
)

@OptIn(ExperimentalTextApi::class)
val InterFontFamily = FontFamily(
    Font(
        R.font.inter,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight)),
    ),
    Font(
        R.font.inter,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Medium.weight)),
    ),
    Font(
        R.font.inter,
        FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.SemiBold.weight)),
    ),
    Font(
        R.font.inter,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight)),
    ),
)

val OxaniumBrandFontFamily = FontFamily(
    Font(R.font.oxanium_bold, FontWeight.Bold),
)

/**
 * Typography scale grounded in Vazirmatn for Persian (RTL) and Inter with
 * tabular numerals (`tnum`) for English (LTR).
 */
fun vehicleLogTypography(language: AppLanguage = AppLanguage.PERSIAN): Typography {
    val isPersian = language == AppLanguage.PERSIAN
    val fontFamily = if (isPersian) VazirmatnFontFamily else InterFontFamily
    val locales = if (isPersian) PersianLocales else EnglishLocales
    val textDirection = if (isPersian) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr
    val featureSettings = if (isPersian) null else "tnum"
    fun style(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
        fontFamily = fontFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = featureSettings,
        localeList = locales,
        textDirection = textDirection,
    )
    return Typography(
        displayLarge = style(FontWeight.Bold, 30, 38),
        displayMedium = style(FontWeight.Bold, 26, 34),
        displaySmall = style(FontWeight.Bold, 22, 30),
        headlineLarge = style(FontWeight.Bold, 22, 30),
        headlineMedium = style(FontWeight.Bold, 18, 26),
        headlineSmall = style(FontWeight.SemiBold, 18, 26),
        titleLarge = style(FontWeight.Bold, 18, 26),
        titleMedium = style(FontWeight.Bold, 16, 24),
        titleSmall = style(FontWeight.Medium, 14, 22),
        bodyLarge = style(FontWeight.Normal, 16, 25),
        bodyMedium = style(FontWeight.Normal, 14, 22),
        bodySmall = style(FontWeight.Normal, 13, 20),
        labelLarge = style(FontWeight.Bold, 16, 25),
        labelMedium = style(FontWeight.Bold, 14, 22),
        labelSmall = style(FontWeight.Bold, 12, 18),
    )
}

val VehicleLogTypography = vehicleLogTypography(AppLanguage.PERSIAN)
