package org.unishiasy.vehiclelog.ui.theme

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.VehicleLedgerApplication
import org.unishiasy.vehiclelog.ui.settings.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FarmoonWindowThemeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startupUsesLightAndSystemBarIconsFollowThemeChoice() {
        val activity = compose.activity
        val app = activity.application as VehicleLedgerApplication
        val appearance = app.container.appearancePreferences
        assertEquals(
            activity.getColor(R.color.farmoon_splash_background),
            activity.getColor(R.color.farmoon_startup_background),
        )

        for ((mode, darkIcons) in listOf(ThemeMode.DARK to false, ThemeMode.LIGHT to true, ThemeMode.DARK to false)) {
            compose.runOnIdle { appearance.setThemeMode(mode) }
            compose.waitForIdle()
            compose.runOnIdle {
                val insets = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                assertEquals(darkIcons, insets.isAppearanceLightStatusBars)
                assertEquals(darkIcons, insets.isAppearanceLightNavigationBars)
            }
        }
    }
}
