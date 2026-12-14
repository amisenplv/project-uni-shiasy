package org.unishiasy.vehiclelog.ui

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.ledger.LedgerHost
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.reminders.RemindersViewModel
import org.unishiasy.vehiclelog.ui.settings.BackupPreferences
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M501AccessibilityRobolectricTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
    private val vehicle = VehicleEntity("m501-v-1", "car", "پژو ۲۰۶")
    private lateinit var database: VehicleDatabase

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        context.deleteSharedPreferences("vehicle_log_backup_meta")
    }

    private fun mountCompactHost(
        widthDp: Dp,
        heightDp: Dp,
        fontScale: Float,
        darkTheme: Boolean,
    ): String {
        context.deleteSharedPreferences("vehicle_log_backup_meta")
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        val vehicleRepo = VehicleRepository(database.vehicleDao())
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val backupPrefs = BackupPreferences(context)
        var lastEntryId = ""
        runBlocking {
            database.vehicleDao().insert(vehicle)
            for (i in 1..5) {
                val id = UUID.randomUUID()
                lastEntryId = id.toString()
                ledgerRepo.create(
                    id,
                    1_000L + i,
                    EntryInput(
                        vehicleId = vehicle.id,
                        category = "wash",
                        occurredOn = "2026-03-2$i",
                        amountRials = 500_000L * i,
                    ),
                )
            }
        }

        val act = compose.activity
        act.runOnUiThread {
            val factory = viewModelFactory {
                initializer { HomeViewModel(vehicleRepo, ledgerRepo) }
                initializer { LedgerViewModel(ledgerRepo, clock) }
                initializer { VehicleViewModel(vehicleRepo) }
                initializer { RemindersViewModel(reminderRepo, ledgerRepo, clock) }
            }
            val provider = ViewModelProvider(act, factory)
            val homeVm = provider["m501-home", HomeViewModel::class.java]
            val ledgerVm = provider["m501-ledger", LedgerViewModel::class.java]
            val vehicleVm = provider["m501-vehicles", VehicleViewModel::class.java]
            val reminderVm = provider["m501-reminders", RemindersViewModel::class.java]

            act.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale),
                ) {
                    VehicleLogTheme(darkTheme = darkTheme) {
                        Box(modifier = Modifier.size(width = widthDp, height = heightDp)) {
                            LedgerHost(
                                vehicles = vehicleVm,
                                ledger = ledgerVm,
                                home = homeVm,
                                reminders = reminderVm,
                                backupPreferences = backupPrefs,
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        return lastEntryId
    }

    @Test
    fun compact320dp150PercentDarkThemeClearsFabAndDockAndMeets48dpTargets() {
        val lastEntryId = mountCompactHost(widthDp = 320.dp, heightDp = 640.dp, fontScale = 1.5f, darkTheme = true)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("homeRecent:$lastEntryId").fetchSemanticsNodes().isNotEmpty()
        }

        val fabBounds = compose.onNodeWithTag("entryFab").getUnclippedBoundsInRoot()
        val dockBounds = compose.onNodeWithTag("appBottomDock").getUnclippedBoundsInRoot()
        assertTrue("FAB height >= 48dp", fabBounds.bottom - fabBounds.top >= 48.dp)
        assertTrue("FAB clears bottom dock", fabBounds.bottom <= dockBounds.top)

        compose.onNodeWithTag("homeScreen").performTouchInput {
            repeat(4) { swipeUp() }
        }
        compose.waitForIdle()
        val recentBounds = compose.onNodeWithTag("homeRecent:$lastEntryId").getUnclippedBoundsInRoot()
        assertTrue("Recent row height >= 48dp", recentBounds.bottom - recentBounds.top >= 48.dp)
        assertTrue("Scrolled recent row (${recentBounds.bottom}) clears FAB top (${fabBounds.top})", recentBounds.bottom <= fabBounds.top)

        val switcherBounds = compose.onNodeWithTag("homeOpenVehicleSwitcher").getUnclippedBoundsInRoot()
        val remindersBounds = compose.onNodeWithTag("homeRemindersAction").getUnclippedBoundsInRoot()
        assertTrue("Vehicle switcher >= 48dp", switcherBounds.bottom - switcherBounds.top >= 48.dp)
        assertTrue("Reminders button >= 48dp", remindersBounds.bottom - remindersBounds.top >= 48.dp)
    }

    @Test
    fun standard360dpLightThemeFuelFormErrorAndSaveAreReachable() {
        mountCompactHost(widthDp = 360.dp, heightDp = 640.dp, fontScale = 1.0f, darkTheme = false)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("entryFab").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:fuel").performClick()
        val saveBounds = compose.onNodeWithTag("ledgerSave").getUnclippedBoundsInRoot()
        assertTrue("Save button >= 48dp", saveBounds.bottom - saveBounds.top >= 48.dp)

        // Trigger missing-amount validation error and verify field remains reachable.
        compose.onNodeWithTag("ledgerSave").performClick()
        compose.onNodeWithTag("ledgerAmount").performScrollTo().assertIsDisplayed()
    }
}
