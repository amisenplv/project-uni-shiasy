package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppearancePreferencesTest {
    @Test
    fun defaultsToPersianAndJalaliAndPersistsUpdates() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("vehicle_log_appearance", Context.MODE_PRIVATE).edit().clear().commit()

        val prefs = AppearancePreferences(context)
        assertEquals(ThemeMode.LIGHT, prefs.themeMode.value)
        assertEquals(AppLanguage.PERSIAN, prefs.appLanguage.value)
        assertEquals(CalendarSystem.JALALI, prefs.calendarSystem.value)

        prefs.setAppLanguage(AppLanguage.ENGLISH)
        prefs.setCalendarSystem(CalendarSystem.GREGORIAN)

        val reloaded = AppearancePreferences(context)
        assertEquals(AppLanguage.ENGLISH, reloaded.appLanguage.value)
        assertEquals(CalendarSystem.GREGORIAN, reloaded.calendarSystem.value)
        assertEquals(AppLanguage.ENGLISH, AppearancePreferences.readLanguage(context))
        assertEquals(CalendarSystem.GREGORIAN, AppearancePreferences.readCalendarSystem(context))
    }

    @Test
    fun localeContextWrapperAppliesSelectedLocaleConfiguration() {
        val base = RuntimeEnvironment.getApplication()
        val faConfig = LocaleContextWrapper.buildConfiguration(base, AppLanguage.PERSIAN)
        val enConfig = LocaleContextWrapper.buildConfiguration(base, AppLanguage.ENGLISH)

        assertEquals("fa", faConfig.locales[0].language)
        assertEquals("en", enConfig.locales[0].language)
        assertEquals(android.view.View.LAYOUT_DIRECTION_RTL, faConfig.layoutDirection)
        assertEquals(android.view.View.LAYOUT_DIRECTION_LTR, enConfig.layoutDirection)
    }
}
