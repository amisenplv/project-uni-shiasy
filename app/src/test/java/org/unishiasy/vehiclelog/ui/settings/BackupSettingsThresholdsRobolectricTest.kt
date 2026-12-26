package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupSettingsThresholdsRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var database: VehicleDatabase
    private lateinit var reminderPrefs: ReminderPreferences

    @Before
    fun setUp() {
        RuntimeEnvironment.setFontScale(1.0f)
        context.deleteSharedPreferences(ReminderPreferences.PREFS_NAME)
        context.deleteSharedPreferences("vehicle_log_appearance")
        context.deleteSharedPreferences("vehicle_log_backup_meta")
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        reminderPrefs = ReminderPreferences(context)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        RuntimeEnvironment.setFontScale(1.0f)
        context.deleteSharedPreferences(ReminderPreferences.PREFS_NAME)
        context.deleteSharedPreferences("vehicle_log_appearance")
        context.deleteSharedPreferences("vehicle_log_backup_meta")
    }

    private fun mountSettings(
        darkTheme: Boolean = false,
        widthDp: Dp? = null,
        heightDp: Dp? = null,
        fontScale: Float = 1.0f,
    ) {
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo)
        val notifications = ReminderNotifications(context, reminderRepo::activeDateReminders)
        val backupRepo = BackupRepository(database, notifications, {})
        val settingsVm = BackupSettingsViewModel(backupRepo, context.contentResolver)
        settingsVm.open()

        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale),
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        val content: @androidx.compose.runtime.Composable () -> Unit = {
                            BackupSettingsScreen(
                                state = BackupSettingsState(open = true),
                                viewModel = settingsVm,
                                appearancePreferences = AppearancePreferences(context),
                                backupPreferences = BackupPreferences(context),
                                reminderPreferences = reminderPrefs,
                            )
                        }
                        if (widthDp != null && heightDp != null) {
                            Box(modifier = Modifier.size(widthDp, heightDp)) { content() }
                        } else {
                            content()
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun displaysDefaultsPersistsValidImmediatelyRejectsInvalidAndResetsCleanly() {
        mountSettings(darkTheme = false)

        val daysField = compose.onNodeWithTag("settingsEarlyWarningDays").performScrollTo()
        val kmField = compose.onNodeWithTag("settingsEarlyWarningKm").performScrollTo()
        val resetBtn = compose.onNodeWithTag("settingsEarlyWarningReset").performScrollTo()

        daysField.assertIsDisplayed().assertTextContains("۱۴")
        kmField.assertIsDisplayed().assertTextContains("۵۰۰")
        resetBtn.assertIsNotEnabled()

        // Valid ASCII & Persian digits persist immediately without Save button
        daysField.performTextReplacement("20")
        kmField.performTextReplacement("۱٬۰۰۰")
        compose.waitForIdle()
        assertEquals(ReminderThresholds(20, 1_000L), reminderPrefs.thresholds.value)
        assertEquals(ReminderThresholds(20, 1_000L), ReminderPreferences(context).thresholds.value)
        resetBtn.assertIsEnabled()

        // Invalid inputs show inline error and do NOT overwrite persisted preferences
        daysField.performTextReplacement("-10")
        kmField.performTextReplacement("abc")
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.settings_early_warning_days_invalid)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.settings_early_warning_km_invalid)).assertIsDisplayed()
        assertEquals(ReminderThresholds(20, 1_000L), reminderPrefs.thresholds.value)

        // Reset restores defaults and clears errors
        resetBtn.performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(ReminderThresholds(14, 500L), reminderPrefs.thresholds.value)
        daysField.assertTextContains("۱۴")
        kmField.assertTextContains("۵۰۰")
        resetBtn.assertIsNotEnabled()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun darkCompactRtl150PercentFontScaleMeets48dpTargets() {
        RuntimeEnvironment.setFontScale(1.5f)
        mountSettings(darkTheme = true, widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.5f)

        val daysBounds = compose.onNodeWithTag("settingsEarlyWarningDays").performScrollTo().getUnclippedBoundsInRoot()
        val kmBounds = compose.onNodeWithTag("settingsEarlyWarningKm").performScrollTo().getUnclippedBoundsInRoot()
        val resetBounds = compose.onNodeWithTag("settingsEarlyWarningReset").performScrollTo().getUnclippedBoundsInRoot()

        assertTrue("Days field height >= 48dp", daysBounds.bottom - daysBounds.top >= 48.dp)
        assertTrue("Km field height >= 48dp", kmBounds.bottom - kmBounds.top >= 48.dp)
        assertTrue("Reset button height >= 48dp", resetBounds.bottom - resetBounds.top >= 48.dp)
    }

    @Test
    fun segmentedAppearanceControlsAndBackupCadencePersistAndMeet48dpTargets() {
        mountSettings(darkTheme = false)

        val darkModeNode = compose.onNodeWithTag("themeMode:DARK").performScrollTo()
        val darkBounds = darkModeNode.getUnclippedBoundsInRoot()
        assertTrue("Theme mode segment height >= 48dp", darkBounds.bottom - darkBounds.top >= 48.dp)
        darkModeNode.performClick()

        val paletteNode = compose.onNodeWithTag("themePalette:NAVY_SLATE").performScrollTo()
        val paletteBounds = paletteNode.getUnclippedBoundsInRoot()
        assertTrue("Palette swatch height >= 48dp", paletteBounds.bottom - paletteBounds.top >= 48.dp)
        paletteNode.performClick()

        val cadenceNode = compose.onNodeWithTag("backupCadence:MONTHLY").performScrollTo()
        val cadenceBounds = cadenceNode.getUnclippedBoundsInRoot()
        assertTrue("Backup cadence segment height >= 48dp", cadenceBounds.bottom - cadenceBounds.top >= 48.dp)
        cadenceNode.performClick()

        compose.waitForIdle()
        assertEquals(ThemeMode.DARK, AppearancePreferences(context).themeMode.value)
        assertEquals(ThemePalette.NAVY_SLATE, AppearancePreferences(context).themePalette.value)
        assertEquals(BackupReminderCadence.MONTHLY, BackupPreferences(context).reminderCadence.value)
    }
}
