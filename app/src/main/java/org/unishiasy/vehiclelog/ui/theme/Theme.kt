package org.unishiasy.vehiclelog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import org.unishiasy.vehiclelog.ui.settings.ThemeMode
import org.unishiasy.vehiclelog.ui.settings.ThemePalette

@Composable
fun VehicleLogTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    themePalette: ThemePalette = ThemePalette.GRAPHITE_MINT,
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

    CompositionLocalProvider(
        LocalVehicleLogSemanticColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VehicleLogTypography,
            shapes = VehicleLogShapes,
            content = content,
        )
    }
}
