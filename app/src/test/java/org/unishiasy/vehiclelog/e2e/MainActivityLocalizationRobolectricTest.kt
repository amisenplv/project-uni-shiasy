package org.unishiasy.vehiclelog.e2e

import android.content.Context
import android.view.View
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.AppearancePreferences
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

@RunWith(RobolectricTestRunner::class)
class MainActivityLocalizationRobolectricTest {
    @Test
    fun mainActivityLoadsEnglishResourcesWhenLanguagePreferenceIsEnglish() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("vehicle_log_appearance", Context.MODE_PRIVATE).edit().clear().commit()
        val prefs = AppearancePreferences(app)
        prefs.setAppLanguage(AppLanguage.ENGLISH)
        prefs.setCalendarSystem(CalendarSystem.GREGORIAN)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("en", activity.resources.configuration.locales[0].language)
                assertEquals(
                    View.LAYOUT_DIRECTION_LTR,
                    activity.window.decorView.layoutDirection,
                )
                assertEquals(
                    "Add your first vehicle",
                    activity.getString(R.string.home_empty_title),
                )
            }
        }
    }
}
