package org.unishiasy.vehiclelog.ui

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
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
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P13AccessibilityAndDatePickerRobolectricTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    // 2026-03-21 == 1405/01/01 in Asia/Tehran
    private val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
    private val vehicle = VehicleEntity("p13-v-1", "car", "سمند LX")
    private lateinit var database: VehicleDatabase
    private lateinit var ledgerVm: LedgerViewModel
    private lateinit var reminderVm: RemindersViewModel

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
    }

    private fun mountHost(fontScale: Float = 1f) {
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        val vehicleRepo = VehicleRepository(database.vehicleDao())
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        runBlocking { database.vehicleDao().insert(vehicle) }

        val act = compose.activity
        act.runOnUiThread {
            val factory = viewModelFactory {
                initializer { HomeViewModel(vehicleRepo, ledgerRepo) }
                initializer { LedgerViewModel(ledgerRepo, clock) }
                initializer { VehicleViewModel(vehicleRepo) }
                initializer { RemindersViewModel(reminderRepo, ledgerRepo, clock) }
            }
            val provider = ViewModelProvider(act, factory)
            val homeVm = provider["p13-home", HomeViewModel::class.java]
            ledgerVm = provider["p13-ledger", LedgerViewModel::class.java]
            val vehicleVm = provider["p13-vehicles", VehicleViewModel::class.java]
            reminderVm = provider["p13-reminders", RemindersViewModel::class.java]

            act.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(baseDensity.density, fontScale),
                ) {
                    VehicleLogTheme {
                        LedgerHost(vehicleVm, ledgerVm, homeVm, reminderVm)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun highFontScaleKeepsFuelDateAndTimeAlignedAndSupportsWheelEdits() {
        mountHost(fontScale = 1.5f)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("entryFab").fetchSemanticsNodes().isNotEmpty() }

        val fabBounds = compose.onNodeWithTag("entryFab").getUnclippedBoundsInRoot()
        assertTrue(fabBounds.bottom - fabBounds.top >= 48.dp)
        compose.onNodeWithTag("entryFab").performClick()
        val fuelBounds = compose.onNodeWithTag("selectorOption:fuel").getUnclippedBoundsInRoot()
        val expenseBounds = compose.onNodeWithTag("selectorOption:expense").getUnclippedBoundsInRoot()
        assertTrue("Expected stacked actions at 1.5x fontScale", expenseBounds.top >= fuelBounds.bottom)
        assertTrue(fuelBounds.bottom - fuelBounds.top >= 48.dp && expenseBounds.bottom - expenseBounds.top >= 48.dp)
        compose.onNodeWithTag("selectorOption:fuel").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("ledgerVolume").performScrollTo()
        compose.waitForIdle()
        val priceBounds = compose.onNodeWithTag("fuelPriceChoices").getUnclippedBoundsInRoot()
        val volumeBounds = compose.onNodeWithTag("ledgerVolume").getUnclippedBoundsInRoot()
        assertTrue("Expected stacked fuel inputs at 1.5x fontScale", priceBounds.top >= volumeBounds.bottom)

        val firstRate = compose.onNodeWithTag("fuelPrice:1500").getUnclippedBoundsInRoot()
        val higherRate = compose.onNodeWithTag("fuelPrice:10000").getUnclippedBoundsInRoot()
        val customRate = compose.onNodeWithTag("fuelPrice:custom").getUnclippedBoundsInRoot()
        assertTrue(higherRate.top - firstRate.bottom >= 8.dp)
        assertTrue(higherRate.top == customRate.top && higherRate.bottom == customRate.bottom)
        val higherWidth = higherRate.right - higherRate.left
        val customWidth = customRate.right - customRate.left
        assertTrue(kotlin.math.abs((higherWidth - customWidth).value) <= 1f)
        assertTrue(customRate.bottom - customRate.top >= 48.dp)

        compose.onNodeWithText("ثبت سوخت‌گیری").assertIsDisplayed()
        assertEquals("۱۴۰۵/۰۱/۰۱", ledgerVm.state.value.draft?.date)
        assertEquals("", ledgerVm.state.value.draft?.time)
        compose.onNodeWithTag("ledgerDateToday").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledgerDateYesterday").performScrollTo().assertIsDisplayed()
        val todayChipBounds = compose.onNodeWithTag("ledgerDateToday").getUnclippedBoundsInRoot()
        val yesterdayChipBounds = compose.onNodeWithTag("ledgerDateYesterday").getUnclippedBoundsInRoot()
        assertTrue(todayChipBounds.bottom - todayChipBounds.top >= 48.dp)
        assertTrue(yesterdayChipBounds.bottom - yesterdayChipBounds.top >= 48.dp)
        compose.onNodeWithTag("ledgerDateYesterday").performClick()
        assertEquals("۱۴۰۴/۱۲/۲۹", ledgerVm.state.value.draft?.date)
        compose.onNodeWithTag("ledgerDateToday").performClick()
        assertEquals("۱۴۰۵/۰۱/۰۱", ledgerVm.state.value.draft?.date)

        compose.onNodeWithTag("entryDateTimeFields").performScrollTo()
        val date = compose.onNodeWithTag("ledgerDatePickerOpen").getUnclippedBoundsInRoot()
        val time = compose.onNodeWithTag("ledgerTimePickerOpen").getUnclippedBoundsInRoot()
        assertTrue(date.left >= time.right && date.top == time.top && date.bottom == time.bottom)
        assertTrue(date.bottom - date.top >= 48.dp)

        // Select leap Esfand 30 using the date wheels.
        compose.onNodeWithTag("ledgerDatePickerOpen").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("jalaliDatePickerDialog").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("jalaliPickerToday").assertDoesNotExist()
        compose.onNodeWithTag("jalaliPickerYearWheel").performScrollToIndex(1403 - 1300)
        compose.onNodeWithTag("jalaliPickerMonthWheel").performScrollToIndex(11)
        compose.onNodeWithTag("jalaliPickerDayWheel").performScrollToIndex(28)
        compose.onNodeWithTag("jalaliPickerDayWheel").performTouchInput { swipeUp() }
        compose.onNodeWithTag("jalaliPickerDay:30").assertIsDisplayed().assertIsSelected()
        assertEquals("۱۴۰۵/۰۱/۰۱", ledgerVm.state.value.draft?.date)
        compose.onNodeWithTag("jalaliPickerConfirm").performClick()
        assertEquals("۱۴۰۳/۱۲/۳۰", ledgerVm.state.value.draft?.date)

        compose.onNodeWithTag("ledgerDatePickerOpen").performScrollTo().performClick()
        compose.onNodeWithTag("jalaliPickerYearWheel").performScrollToIndex(1404 - 1300)
        compose.onNodeWithTag("jalaliPickerDismiss").performClick()
        assertEquals("۱۴۰۳/۱۲/۳۰", ledgerVm.state.value.draft?.date)

        compose.onNodeWithTag("ledgerDatePickerOpen").performScrollTo().performClick()
        compose.onNodeWithTag("jalaliPickerYearWheel").performScrollToIndex(1404 - 1300)
        compose.onNodeWithTag("jalaliPickerConfirm").performClick()
        assertEquals("۱۴۰۴/۱۲/۲۹", ledgerVm.state.value.draft?.date)

        compose.onNodeWithTag("ledgerTimePickerOpen").performScrollTo().performClick()
        val hourBounds = compose.onNodeWithTag("timePickerHourWheel").getUnclippedBoundsInRoot()
        val minuteBounds = compose.onNodeWithTag("timePickerMinuteWheel").getUnclippedBoundsInRoot()
        assertTrue("Hour wheel should be on the left of minute wheel", hourBounds.left < minuteBounds.left)
        compose.onNodeWithTag("timePickerHourWheel").performScrollToIndex(23)
        compose.onNodeWithTag("timePickerMinuteWheel").performScrollToIndex(59)
        assertEquals("", ledgerVm.state.value.draft?.time)
        compose.onNodeWithTag("timePickerConfirm").performScrollTo().performClick()
        assertEquals("۲۳:۵۹", ledgerVm.state.value.draft?.time)

        compose.onNodeWithTag("ledgerTimePickerOpen").performClick()
        compose.onNodeWithTag("timePickerHour:23").assertIsSelected()
        compose.onNodeWithTag("timePickerMinute:59").assertIsSelected()
        compose.onNodeWithTag("timePickerMinuteWheel").performScrollToIndex(0)
        compose.onNodeWithTag("timePickerDismiss").performClick()
        assertEquals("۲۳:۵۹", ledgerVm.state.value.draft?.time)

        compose.onNodeWithTag("ledgerTimePickerOpen").performClick()
        compose.onNodeWithTag("timePickerClear").performScrollTo().performClick()
        assertEquals("", ledgerVm.state.value.draft?.time)
    }

    @Test
    fun reminderQuickPresetAndDatePickerUpdateDraft() {
        mountHost(fontScale = 1f)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("homeRemindersAction").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("homeRemindersAction").performClick()
        compose.waitForIdle()

        val fab = compose.onNodeWithTag("reminderFab").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("appBottomDock").assertDoesNotExist()
        assertTrue(fab.bottom - fab.top >= 48.dp)
        assertTrue(compose.onNodeWithTag("remindersScreen").getUnclippedBoundsInRoot().bottom > fab.bottom)

        // Open the reminder sheet via FAB, then test +3 months from 1405/01/01 -> 1405/04/01
        compose.onNodeWithTag("reminderFab").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("reminderQuick3m").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("reminderQuick3m").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("۱۴۰۵/۰۴/۰۱", reminderVm.state.value.draft.date)

        // Today centers the wheels without changing the draft until confirmation.
        compose.onNodeWithTag("reminderDatePickerOpen").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("jalaliDatePickerDialog").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("jalaliPickerToday").performClick()
        assertEquals("۱۴۰۵/۰۴/۰۱", reminderVm.state.value.draft.date)
        compose.onNodeWithTag("jalaliPickerConfirm").performClick()
        assertEquals("۱۴۰۵/۰۱/۰۱", reminderVm.state.value.draft.date)
    }
}
