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

enum class AppLanguage(val tag: String) {
    PERSIAN("fa"),
    ENGLISH("en");

    companion object {
        fun fromStorage(name: String?): AppLanguage = when (name?.uppercase()) {
            "ENGLISH", "EN" -> ENGLISH
            else -> PERSIAN
        }
    }
}

enum class CalendarSystem {
    JALALI,
    GREGORIAN;

    companion object {
        fun fromStorage(name: String?): CalendarSystem = when (name?.uppercase()) {
            "GREGORIAN" -> GREGORIAN
            else -> JALALI
        }
    }
}

class AppearancePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()
    private val _themeMode = MutableStateFlow(
        ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _themePalette = MutableStateFlow(
        ThemePalette.fromStorage(prefs.getString(KEY_THEME_PALETTE, ThemePalette.GRAPHITE_MINT.name))
    )
    val themePalette: StateFlow<ThemePalette> = _themePalette.asStateFlow()

    private val _appLanguage = MutableStateFlow(
        AppLanguage.fromStorage(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.PERSIAN.name))
    )
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _calendarSystem = MutableStateFlow(
        CalendarSystem.fromStorage(prefs.getString(KEY_CALENDAR_SYSTEM, CalendarSystem.JALALI.name))
    )
    val calendarSystem: StateFlow<CalendarSystem> = _calendarSystem.asStateFlow()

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

    fun setAppLanguage(language: AppLanguage) {
        synchronized(lock) {
            prefs.edit(commit = true) { putString(KEY_APP_LANGUAGE, language.name) }
            _appLanguage.value = language
        }
    }

    fun setCalendarSystem(calendar: CalendarSystem) {
        synchronized(lock) {
            prefs.edit { putString(KEY_CALENDAR_SYSTEM, calendar.name) }
            _calendarSystem.value = calendar
        }
    }

    companion object {
        private const val PREFS_NAME = "vehicle_log_appearance"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PALETTE = "theme_palette"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_CALENDAR_SYSTEM = "calendar_system"

        fun readLanguage(context: Context): AppLanguage {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AppLanguage.fromStorage(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.PERSIAN.name))
        }

        fun readCalendarSystem(context: Context): CalendarSystem {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return CalendarSystem.fromStorage(prefs.getString(KEY_CALENDAR_SYSTEM, CalendarSystem.JALALI.name))
        }
    }
}
