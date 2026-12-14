package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStorage(name: String?): ThemeMode = when (name?.uppercase()) {
            "LIGHT" -> LIGHT
            "DARK" -> DARK
            else -> SYSTEM
        }
    }
}

enum class ThemePalette {
    GRAPHITE_MINT,
    NAVY_SLATE,
    AMBER_ASPHALT,
    DYNAMIC;

    companion object {
        fun fromStorage(name: String?): ThemePalette = when (name?.uppercase()) {
            "NAVY_SLATE" -> NAVY_SLATE
            "AMBER_ASPHALT" -> AMBER_ASPHALT
            "DYNAMIC" -> DYNAMIC
            else -> GRAPHITE_MINT
        }
    }
}

class AppearancePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("vehicle_log_appearance", Context.MODE_PRIVATE)
    private val lock = Any()
    private val _themeMode = MutableStateFlow(
        ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _themePalette = MutableStateFlow(
        ThemePalette.fromStorage(prefs.getString(KEY_THEME_PALETTE, ThemePalette.GRAPHITE_MINT.name))
    )
    val themePalette: StateFlow<ThemePalette> = _themePalette.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        synchronized(lock) {
            prefs.edit { putString(KEY_THEME_MODE, mode.name) }
            _themeMode.value = mode
        }
    }

    fun setThemePalette(palette: ThemePalette) {
        synchronized(lock) {
            prefs.edit { putString(KEY_THEME_PALETTE, palette.name) }
            _themePalette.value = palette
        }
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PALETTE = "theme_palette"
    }
}
