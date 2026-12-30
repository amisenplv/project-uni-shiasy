package org.unishiasy.vehiclelog.ui.ledger

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import java.math.BigInteger
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.MonthlyReport
import org.unishiasy.vehiclelog.data.ReportTotals
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.ui.settings.BackupPreferences
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsScreen
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsState
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MonthlyDashboardScreenRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val vehicle = VehicleEntity(
        id = "v1",
        kind = "car",
        displayLabel = "پراید سفید",
    )
    private val current = JalaliMonth(1405, 1)
    private var dbToClose: VehicleDatabase? = null

    @After
    fun tearDown() {
        dbToClose?.close()
    }

    private fun renderDashboard(state: MonthlyDashboardState) {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                VehicleLogTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        MonthlyDashboardScreen(
                            vehicle = vehicle,
                            state = state,
                            onSelect = {},
                            onRetry = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun zeroEntryMonthDisplaysRecordedSpendingLabelAndZeroCounts() {
        renderDashboard(
            MonthlyDashboardState(
                currentMonth = current,
                report = VehicleMonthlyReport(emptyList(), emptyList()),
            ),
        )
        compose.onNodeWithText(context.getString(R.string.dashboard_total_label)).assertIsDisplayed()
        compose.onNodeWithTag("dashboardTotal").assertTextContains("۰ تومان")
        compose.onNodeWithTag("dashboardEntryCount").assertTextContains("تعداد ثبت‌ها: ۰")
        compose.onNodeWithTag("dashboardPricedCount").assertTextContains("ثبت‌های با مبلغ: ۰")
        compose.onNodeWithTag("dashboardUnpricedCount").assertTextContains("ثبت‌های بدون مبلغ: ۰")
        compose.onNodeWithTag("dashboardSpendingNote").assertDoesNotExist()
        compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardEmptyCard"))
        compose.onNodeWithText(context.getString(R.string.dashboard_empty)).assertIsDisplayed()
    }

    @Test
    fun unpricedOnlyMonthExplainsZeroRecordedTotalAndCategoryCounts() {
        val monthReport = MonthlyReport(
            month = current,
            totals = ReportTotals(entryCount = 2, totalRials = BigInteger.ZERO, unpricedEntryCount = 2),
            categories = mapOf(
                "repair" to ReportTotals(entryCount = 2, totalRials = BigInteger.ZERO, unpricedEntryCount = 2),
            ),
        )
        renderDashboard(
            MonthlyDashboardState(
                currentMonth = current,
                report = VehicleMonthlyReport(listOf(monthReport), emptyList()),
            ),
        )
        compose.onNodeWithTag("dashboardTotal").assertTextContains("۰ تومان")
        compose.onNodeWithTag("dashboardEntryCount").assertTextContains("تعداد ثبت‌ها: ۲")
        compose.onNodeWithTag("dashboardPricedCount").assertTextContains("ثبت‌های با مبلغ: ۰")
        compose.onNodeWithTag("dashboardUnpricedCount").assertTextContains("ثبت‌های بدون مبلغ: ۲")
        compose.onNodeWithTag("dashboardSpendingNote")
            .assertTextContains(context.getString(R.string.dashboard_unpriced_only_note))
        compose.onNodeWithTag("monthlyDashboard")
            .performScrollToNode(hasTestTag("dashboardCategoryCounts:repair"))
        compose.onNodeWithTag("dashboardCategoryCounts:repair")
            .assertTextContains("۲ ثبت بدون مبلغ")
    }

    @Test
    fun mixedMonthSeparatesPricedAndUnpricedCountsAcrossSummaryAndCategories() {
        val monthReport = MonthlyReport(
            month = current,
            totals = ReportTotals(entryCount = 3, totalRials = BigInteger.valueOf(500_000L), unpricedEntryCount = 1),
            categories = mapOf(
                "fuel" to ReportTotals(entryCount = 2, totalRials = BigInteger.valueOf(500_000L), unpricedEntryCount = 0),
                "repair" to ReportTotals(entryCount = 1, totalRials = BigInteger.ZERO, unpricedEntryCount = 1),
            ),
        )
        renderDashboard(
            MonthlyDashboardState(
                currentMonth = current,
                report = VehicleMonthlyReport(listOf(monthReport), emptyList()),
            ),
        )
        compose.onNodeWithTag("dashboardTotal").assertTextContains("۵۰٬۰۰۰ تومان")
        compose.onNodeWithTag("dashboardEntryCount").assertTextContains("تعداد ثبت‌ها: ۳")
        compose.onNodeWithTag("dashboardPricedCount").assertTextContains("ثبت‌های با مبلغ: ۲")
        compose.onNodeWithTag("dashboardUnpricedCount").assertTextContains("ثبت‌های بدون مبلغ: ۱")
        compose.onNodeWithTag("dashboardSpendingNote")
            .assertTextContains("۲ ثبت با مبلغ", substring = true)
            .assertTextContains("۱ ثبت بدون مبلغ", substring = true)
        compose.onNodeWithTag("monthlyDashboard")
            .performScrollToNode(hasTestTag("dashboardCategoryCounts:fuel"))
        compose.onNodeWithTag("dashboardCategoryCounts:fuel")
            .assertTextContains("۲ ثبت با مبلغ")
        compose.onNodeWithTag("monthlyDashboard")
            .performScrollToNode(hasTestTag("dashboardCategoryCounts:repair"))
        compose.onNodeWithTag("dashboardCategoryCounts:repair")
            .assertTextContains("۱ ثبت بدون مبلغ")
    }

    @Test
    fun backupSettingsScreenDisplaysAllHonestRecoveryAndPrivacyDisclosures() {
        val db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dbToClose = db
        val backupPrefs = BackupPreferences(context)
        val notifications = org.unishiasy.vehiclelog.reminders.ReminderNotifications(context, { emptyList() })
        val vm = BackupSettingsViewModel(
            repository = BackupRepository(db, notifications, {}),
            resolver = context.contentResolver,
        )

        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                VehicleLogTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        BackupSettingsScreen(
                            state = BackupSettingsState(),
                            viewModel = vm,
                            backupPreferences = backupPrefs,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settingsNotificationPrivacyNote")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(context.getString(R.string.settings_notification_lockscreen_disclosure))
        compose.onNodeWithText(context.getString(R.string.backup_export_explanation))
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("backupLastExportDisclaimer")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(context.getString(R.string.backup_last_export_meaning))
        compose.onNodeWithTag("backupExportPhotoDisclosure")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(context.getString(R.string.backup_photo_exclusion_disclosure))
        compose.onNodeWithTag("backupLocalEraseDisclosure")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(context.getString(R.string.backup_local_erase_disclosure))
    }
}
