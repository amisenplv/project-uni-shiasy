package org.unishiasy.vehiclelog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.settings.ThemeMode
import org.unishiasy.vehiclelog.ui.settings.ThemePalette

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.PERSIAN }
val LocalCalendarSystem = staticCompositionLocalOf { CalendarSystem.JALALI }

@Composable
fun VehicleLogTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    themePalette: ThemePalette = ThemePalette.GRAPHITE_MINT,
    appLanguage: AppLanguage = AppLanguage.PERSIAN,
    calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = resolveColorScheme(themePalette, darkTheme, context)
    val semanticColors = resolveSemanticColors(themePalette, darkTheme, colorScheme)
    val layoutDirection = if (appLanguage == AppLanguage.PERSIAN) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalVehicleLogSemanticColors provides semanticColors,
        LocalAppLanguage provides appLanguage,
        LocalCalendarSystem provides calendarSystem,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = vehicleLogTypography(appLanguage),
            shapes = VehicleLogShapes,
            content = content,
        )
    }
}
