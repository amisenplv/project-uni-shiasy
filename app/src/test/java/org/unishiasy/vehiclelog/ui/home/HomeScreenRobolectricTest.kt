package org.unishiasy.vehiclelog.ui.home

import android.content.Context
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import android.database.sqlite.SQLiteException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.InvalidationTracker
import androidx.room.Room
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.MainActivity
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.local.BackupDao
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.LedgerDao
import org.unishiasy.vehiclelog.data.local.OdometerDao
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderDao
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleDao
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.BudgetPreferences
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeScreenRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var database: VehicleDatabase
    private lateinit var vehicleRepo: VehicleRepository
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var homeVm: HomeViewModel

    private val testVehicle = VehicleEntity(
        id = "vehicle-207",
        kind = "car",
        displayLabel = "پژو ۲۰۷",
    )

    @Before
    fun setUp() {
        context.deleteSharedPreferences(BudgetPreferences.PREFS_NAME)
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vehicleRepo = VehicleRepository(database.vehicleDao())
        ledgerRepo = LedgerRepository(database)
        homeVm = HomeViewModel(vehicleRepo, ledgerRepo, clock = clock)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) {
            database.close()
        }
        context.deleteSharedPreferences(BudgetPreferences.PREFS_NAME)
    }

    private fun renderHomeScreen(
        state: HomeUiState? = null,
        dueReminders: List<ReminderEntity>? = null,
        onOpenDashboard: (VehicleEntity) -> Unit = {},
        onOpenHistory: (VehicleEntity) -> Unit = {},
        onOpenReminders: (VehicleEntity) -> Unit = {},
        onEditVehicle: (VehicleEntity) -> Unit = {},
        onOpenCharts: (() -> Unit)? = null,
        darkTheme: Boolean = false,
        fontScale: Float = 1.0f,
        widthDp: Int? = null,
    ) {
        val act = compose.activity
        act.runOnUiThread {
            act.setContent {
                val currentDensity = LocalDensity.current
                val density = if (fontScale != 1.0f) {
                    Density(currentDensity.density, fontScale = fontScale)
                } else currentDensity
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides density,
                ) {
                    Box(
                        modifier = if (widthDp != null) Modifier.width(widthDp.dp).fillMaxHeight() else Modifier
                    ) {
                        VehicleLogTheme(darkTheme = darkTheme) {
                            val currentState = if (state != null) {
                                state
                            } else {
                                val s by homeVm.state.collectAsStateWithLifecycle()
                                s
                            }
                            HomeScreen(
                                viewModel = homeVm,
                                state = currentState,
                                onOpenHistory = onOpenHistory,
                                onOpenDashboard = { v, _ -> onOpenDashboard(v) },
                                onAddVehicle = {},
                                onEditVehicle = onEditVehicle,
                                onOpenReminders = onOpenReminders,
                                dueReminders = dueReminders,
                                onOpenCharts = onOpenCharts,
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun vehicleSelectorHeaderDisplaysVehicleNameAndFormattedMileage() {
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 61641L,
            mileageLoaded = true,
        )

        renderHomeScreen(state = state)

        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
            .assertIsDisplayed().assertTextContains(testVehicle.displayLabel)
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertIsDisplayed().assertTextContains("۶۱٬۶۴۱", substring = true)
        compose.onNodeWithTag("homeSelectedVehicleCard").assertIsDisplayed()
        compose.onNodeWithTag("homeOpenVehicleSwitcher").assertIsDisplayed()
    }

    @Test
    fun fuelConsumptionMetricCardUsesCompleteHistoryAndIncludesPartialPurchase() {
        val entry1 = HistoryEntry(
            id = "entry-1",
            vehicleId = testVehicle.id,
            category = "fuel",
            occurredOn = "2026-11-01",
            createdAtEpochMillis = 1000L,
            notes = null,
            amountRials = 120_000_000L,
            fuelVolumeMl = 40_000L,
            linkedOdometerKm = 1_000L,
            isFullTank = true,
        )
        val entry2 = HistoryEntry(
            id = "entry-2",
            vehicleId = testVehicle.id,
            category = "fuel",
            occurredOn = "2026-11-10",
            createdAtEpochMillis = 2000L,
            notes = null,
            amountRials = 120_000_000L,
            fuelVolumeMl = 10_000L,
            linkedOdometerKm = 1_200L,
            isFullTank = true,
        )
        val partial = entry1.copy(
            id = "partial",
            occurredOn = "2026-11-05",
            fuelVolumeMl = 10_000L,
            linkedOdometerKm = null,
            isFullTank = false,
        )

        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 1_200L,
            mileageLoaded = true,
            recentHistory = listOf(entry2, partial),
            allHistory = listOf(entry2, partial, entry1),
        )

        renderHomeScreen(state = state)

        compose.onNodeWithText("میانگین مصرف").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("۱۰٫۰ لیتر").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("در ۱۰۰ کیلومتر").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fa-rIR-w400dp-h800dp")
    fun fuelConsumptionMetricCardShowsUnavailableForAmbiguousFullTanks() {
        val opening = HistoryEntry(
            id = "opening",
            vehicleId = testVehicle.id,
            category = "fuel",
            occurredOn = "2026-11-01",
            createdAtEpochMillis = 1000L,
            notes = null,
            amountRials = 120_000_001L,
            fuelVolumeMl = 10_000L,
            linkedOdometerKm = 1_000L,
            isFullTank = true,
        )
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 60_000L,
            mileageLoaded = true,
            allHistory = listOf(opening, opening.copy(id = "closing", linkedOdometerKm = 1_200L)),
        )

        renderHomeScreen(state = state, widthDp = 400)

        compose.onNodeWithText("میانگین مصرف").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("دادهٔ کافی برای محاسبه نیست").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("۵٫۰ لیتر").assertDoesNotExist()
        compose.onNodeWithText("در ۱۰۰ کیلومتر").assertDoesNotExist()
        val cost = compose.onNodeWithTag("homeMonthlyCostCard").getUnclippedBoundsInRoot()
        val consumption = compose.onNodeWithTag("homeConsumptionCard").getUnclippedBoundsInRoot()
        val sparkline = compose.onNodeWithTag("homeTrendsSparklineCard").getUnclippedBoundsInRoot()
        assertTrue(
            "Monthly cost should appear above 2-column Bento row (fuel + trends): cost=$cost, consumption=$consumption, sparkline=$sparkline",
            cost.bottom < consumption.top &&
                consumption.top == sparkline.top &&
                consumption.bottom == sparkline.bottom &&
                consumption.right == cost.right &&
                sparkline.left == cost.left,
        )
    }

    @Test
    fun fuelConsumptionMetricCardWithholdsReversedSameDayEndpointsAndRecoversAtLaterCleanFill() = runBlocking<Unit> {
        database.vehicleDao().insert(testVehicle)
        val baseInput = org.unishiasy.vehiclelog.data.EntryInput(
            vehicleId = testVehicle.id,
            category = "fuel",
            occurredOn = "2026-03-01",
            amountRials = 1_200_001L,
            fuelVolumeLiters = "55",
            isFullTank = true,
        )
        org.junit.Assert.assertEquals(
            org.unishiasy.vehiclelog.data.EntrySaveResult.Saved,
            ledgerRepo.create(UUID.randomUUID(), 1_000L, baseInput, kilometers = 1_000L),
        )
        org.junit.Assert.assertEquals(
            org.unishiasy.vehiclelog.data.EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                baseInput.copy(occurredOn = "2026-03-03", occurredAtMinute = 540, fuelVolumeLiters = "20"),
                kilometers = 1_200L,
            ),
        )
        org.junit.Assert.assertEquals(
            org.unishiasy.vehiclelog.data.EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                baseInput.copy(occurredOn = "2026-03-03", occurredAtMinute = 600, fuelVolumeLiters = "10"),
                kilometers = 1_100L,
            ),
        )
        org.junit.Assert.assertEquals(
            org.unishiasy.vehiclelog.data.EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                baseInput.copy(occurredOn = "2026-03-04", fuelVolumeLiters = "30"),
                kilometers = 1_300L,
            ),
        )

        renderHomeScreen()
        compose.waitUntil(timeoutMillis = 5_000L) {
            compose.waitForIdle()
            homeVm.state.value.allHistory?.size == 4
        }
        compose.onNodeWithText("میانگین مصرف").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("دادهٔ کافی برای محاسبه نیست").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("۱۲٫۵ لیتر").assertDoesNotExist()
        compose.onNodeWithText("۸٫۳ لیتر").assertDoesNotExist()

        org.junit.Assert.assertEquals(
            org.unishiasy.vehiclelog.data.EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                baseInput.copy(occurredOn = "2026-03-05", fuelVolumeLiters = "16"),
                kilometers = 1_700L,
            ),
        )
        compose.waitUntil(timeoutMillis = 5_000L) {
            compose.waitForIdle()
            homeVm.state.value.allHistory?.size == 5
        }
        compose.onNodeWithText("۴٫۰ لیتر").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("در ۱۰۰ کیلومتر").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun overdueReminderAppearsBetweenVehicleAndMonthlyCost() {
        val dueReminder = ReminderEntity(
            id = "rem-1",
            vehicleId = testVehicle.id,
            title = "تعویض روغن موتور",
            dueOn = "2026-11-20",
            dueKilometers = null,
            state = "due",
        )

        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 61641L,
            mileageLoaded = true,
        )

        var remindersOpened = false
        renderHomeScreen(
            state = state,
            dueReminders = listOf(dueReminder),
            onOpenReminders = { remindersOpened = true },
        )

        compose.onNodeWithTag("homeDue:rem-1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("تعویض روغن موتور").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("سررسیدشده").performScrollTo().assertIsDisplayed()

        val vehicle = compose.onNodeWithTag("homeSelectedVehicleCard").getUnclippedBoundsInRoot()
        val reminder = compose.onNodeWithTag("homeDue:rem-1").getUnclippedBoundsInRoot()
        val cost = compose.onNodeWithTag("homeMonthlyCostCard").getUnclippedBoundsInRoot()
        assertTrue(vehicle.bottom < reminder.top && reminder.bottom < cost.top)

        // Clicking the alert navigates to reminders
        compose.onNodeWithTag("homeDue:rem-1").performClick()
        assertTrue(remindersOpened)
    }

    @Test
    fun monthlyReportAndAllExpensesLinksAreVisibleAndOpenTheirDestinations() {
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 61641L,
            mileageLoaded = true,
        )

        var dashboardOpened = false
        var historyOpened = false
        renderHomeScreen(
            state = state,
            onOpenDashboard = { dashboardOpened = true },
            onOpenHistory = { historyOpened = true },
        )

        compose.onNodeWithTag("homeOpenDashboard")
            .performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(dashboardOpened)
        compose.onNodeWithTag("homeOpenHistory")
            .performScrollTo().assertIsDisplayed().assertTextContains("همهٔ هزینه‌ها")
            .assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(historyOpened)
    }

    @Test
    fun cardPhotoFollowsSelectedVehicleAndFallsBackWhenUnavailable() {
        val localPhoto = Uri.parse("content://vehicle-test/available")
        val imageBytes = ByteArrayOutputStream().also { output ->
            ImageIO.write(BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", output)
        }.toByteArray()
        shadowOf(context.contentResolver).registerInputStreamSupplier(localPhoto) {
            ByteArrayInputStream(imageBytes)
        }
        val unavailablePhoto = Uri.parse("content://vehicle-test/unavailable")
        shadowOf(context.contentResolver).registerInputStreamSupplier(unavailablePhoto) {
            throw SecurityException("Photo access revoked")
        }
        val first = testVehicle.copy(id = "vehicle-a", photoUri = localPhoto.toString())
        val second = testVehicle.copy(
            id = "vehicle-b", displayLabel = "پراید", photoUri = unavailablePhoto.toString(),
        )
        runBlocking {
            database.vehicleDao().insert(first)
            database.vehicleDao().insert(second)
        }
        renderHomeScreen()

        fun awaitTag(tag: String) {
            compose.waitUntil(tag, 5_000) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        }
        fun select(expected: VehicleEntity) {
            compose.onNodeWithTag("homeOpenVehicleSwitcher").performClick()
            val tag = "switchVehicle:${expected.id}"
            awaitTag(tag)
            compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.waitUntil(expected.id, 5_000) {
                homeVm.state.value.selectedVehicle?.id == expected.id
            }
        }
        awaitTag("homeVehiclePhoto")
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true).assertTextContains(first.displayLabel)
        compose.onNodeWithTag("homeVehiclePhoto", useUnmergedTree = true).assertIsDisplayed()
        // Multi-vehicle Home shows the selected vehicle in both HomeVehicleCard and HomeVehicleCarousel.
        assertEquals(2, compose.onAllNodesWithText(first.displayLabel, useUnmergedTree = true).fetchSemanticsNodes().size)

        select(second)
        awaitTag("homeVehicleFallback")
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true).assertTextContains(second.displayLabel)
        compose.onNodeWithTag("homeVehicleFallback", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("homeVehiclePhoto", useUnmergedTree = true).assertDoesNotExist()

        select(first)
        awaitTag("homeVehiclePhoto")
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true).assertTextContains(first.displayLabel)
    }

    @Test
    fun longVehicleNamesDifferingAtEndRemainIdentifiableAtNarrowWidth() {
        val vehicle1 = VehicleEntity(
            id = "vehicle-206-1388",
            kind = "car",
            displayLabel = "پژو ۲۰۶ تیپ ۲ سفید مدل ۱۳۸۸",
        )
        val vehicle2 = VehicleEntity(
            id = "vehicle-206-1390",
            kind = "car",
            displayLabel = "پژو ۲۰۶ تیپ ۲ سفید مدل ۱۳۹۰",
        )

        runBlocking {
            database.vehicleDao().insert(vehicle1)
            database.vehicleDao().insert(vehicle2)
            ledgerRepo.createStandaloneReading(
                UUID.randomUUID(),
                OdometerInput(vehicle1.id, "2026-11-23", 123456L)
            )
            ledgerRepo.createStandaloneReading(
                UUID.randomUUID(),
                OdometerInput(vehicle2.id, "2026-11-23", 123456L)
            )
        }

        renderHomeScreen(
            fontScale = 1.5f,
            widthDp = 320,
        )

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("homeSelectedVehicleCard").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Assert that the full distinguishing text of the selected vehicle is displayed
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("پژو ۲۰۶ تیپ ۲ سفید مدل ۱۳۸۸")
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("۱۲۳٬۴۵۶", substring = true)
            .assertTextContains("کیلومتر", substring = true)

        val nameLayout = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(nameLayout) }
        val layout = nameLayout.single()
        assertTrue("Vehicle name overflow at ${layout.size}: ${layout.lineCount} lines", !layout.hasVisualOverflow)

        // 2. Assert that the switch indicator is displayed
        compose.onNodeWithTag("homeVehicleSwitchIndicator", useUnmergedTree = true)
            .assertIsDisplayed()

        // 3. Assert that the edit button is displayed and has >= 48dp touch target
        compose.onNodeWithTag("homeEditVehicle:${vehicle1.id}")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        compose.onNodeWithTag("homeUpdateMileage").assertHeightIsAtLeast(48.dp)
        val cost = compose.onNodeWithTag("homeMonthlyCostCard").getUnclippedBoundsInRoot()
        val consumption = compose.onNodeWithTag("homeConsumptionCard").getUnclippedBoundsInRoot()
        assertTrue(cost.left == consumption.left && cost.right == consumption.right && cost.bottom < consumption.top)

        // 4. Switch to the second vehicle, verify its distinguishing text is displayed
        compose.onNodeWithTag("homeOpenVehicleSwitcher").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("switchVehicle:${vehicle2.id}").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("switchVehicle:${vehicle1.id}").assertIsSelected()
        compose.onNodeWithTag("switchVehicle:${vehicle2.id}").performClick()

        compose.waitUntil(5_000) {
            homeVm.state.value.selectedVehicle?.id == vehicle2.id
        }

        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("پژو ۲۰۶ تیپ ۲ سفید مدل ۱۳۹۰")
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("۱۲۳٬۴۵۶", substring = true)
            .assertTextContains("کیلومتر", substring = true)
        compose.onNodeWithTag("homeEditVehicle:${vehicle2.id}")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun readFailureBeforeGoodDataShowsUnavailableAndRetryInsteadOfEmptyLedger() = runBlocking<Unit> {
        database.vehicleDao().insert(testVehicle)
        val fault = FaultControl(
            failHistory = true,
            failEntries = true,
            failMileage = true,
            failReadings = true,
        )
        val faultyDb = FaultyVehicleDatabase(database, fault)
        homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(faultyDb.vehicleDao()),
            ledgerRepository = LedgerRepository(faultyDb),
            clock = clock,
        )

        renderHomeScreen()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("homeRetryHistory").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryReport").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryMileage").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryReadings").fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertTextContains("عملیات در حافظهٔ دستگاه انجام نشد. دوباره تلاش کنید.")
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true)
            .assertTextContains("گزارش بارگذاری نشد. دوباره تلاش کنید.")
        compose.onNodeWithTag("homeHistoryError").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeHistoryEmpty").assertDoesNotExist()
        compose.onNodeWithText("هنوز هزینه یا سرویسی ثبت نکرده‌اید.").assertDoesNotExist()
        compose.onNodeWithText("هنوز کارکردی ثبت نشده است.").assertDoesNotExist()

        // Recover to a truly empty ledger
        fault.failHistory = false
        fault.failEntries = false
        fault.failMileage = false
        fault.failReadings = false

        compose.onNodeWithTag("homeRetryMileage").performScrollTo().performClick()
        compose.onNodeWithTag("homeRetryReadings").performScrollTo().performClick()
        compose.onNodeWithTag("homeRetryReport").performScrollTo().performClick()
        compose.onNodeWithTag("homeRetryHistory").performScrollTo().performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("homeHistoryEmpty").fetchSemanticsNodes().isNotEmpty() &&
                homeVm.state.value.mileageState is HomeSectionState.Loaded &&
                homeVm.monthlyReportState.value is HomeSectionState.Loaded &&
                homeVm.state.value.readingsState is HomeSectionState.Loaded
        }

        compose.onNodeWithTag("homeHistoryEmpty").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertTextContains("هنوز کارکردی ثبت نشده است.")
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true)
            .assertTextContains("۰ تومان")

        // Compare truly empty vs unpriced service entry
        org.junit.Assert.assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                EntryInput(
                    vehicleId = testVehicle.id,
                    category = "oil_change",
                    occurredOn = "2026-11-23",
                    amountRials = null,
                ),
            ),
        )
        compose.waitUntil("unpriced entry loaded", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.recentHistory?.size == 1
        }
        compose.onNodeWithTag("homeHistoryEmpty").assertDoesNotExist()
    }

    @Test
    fun faultAfterSuccessfulLoadIsVisibleAndRetryRecoversCorrectRows() = runBlocking<Unit> {
        database.vehicleDao().insert(testVehicle)
        org.junit.Assert.assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                EntryInput(
                    vehicleId = testVehicle.id,
                    category = "repair",
                    occurredOn = "2026-11-23",
                    amountRials = 120_000_000L,
                ),
                kilometers = 55_000L,
            ),
        )
        org.junit.Assert.assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.createStandaloneReading(
                UUID.randomUUID(),
                OdometerInput(testVehicle.id, "2026-11-23", 56_000L),
            ),
        )

        val fault = FaultControl()
        val faultyDb = FaultyVehicleDatabase(database, fault)
        homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(faultyDb.vehicleDao()),
            ledgerRepository = LedgerRepository(faultyDb),
            clock = clock,
        )

        renderHomeScreen()
        compose.waitUntil("initial good load", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.recentHistory?.size == 1 &&
                homeVm.state.value.selectedVehicleMileage == 56_000L &&
                homeVm.monthlyReportState.value is HomeSectionState.Loaded &&
                homeVm.state.value.readingsState is HomeSectionState.Loaded
        }
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true)
            .assertTextContains("۱۲٬۰۰۰٬۰۰۰ تومان")
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertTextContains("۵۶٬۰۰۰", substring = true)

        // Inject mid-stream SQLiteException after good data
        fault.failHistory = true
        fault.failEntries = true
        fault.failMileage = true
        fault.failReadings = true
        fault.triggerMidStreamFailure()

        compose.waitUntil("mid-stream fault visible", 5_000) {
            compose.waitForIdle()
            compose.onAllNodesWithTag("homeRetryHistory").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryReport").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryMileage").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryReadings").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("homeHistoryEmpty").assertDoesNotExist()
        compose.onNodeWithTag("homeHistoryError").performScrollTo().assertIsDisplayed()

        // Clear fault and retry -> recovers correct rows and amounts
        fault.resetMidStreamFailure()
        fault.failHistory = false
        fault.failEntries = false
        fault.failMileage = false
        fault.failReadings = false

        compose.onNodeWithTag("homeRetryMileage").performScrollTo().performClick()
        compose.waitUntil("mileage recovered", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.selectedVehicleMileage == 56_000L
        }
        compose.onNodeWithTag("homeRetryReadings").performScrollTo().performClick()
        compose.waitUntil("readings recovered", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.readingsState is HomeSectionState.Loaded
        }
        compose.onNodeWithTag("homeRetryReport").performScrollTo().performClick()
        compose.waitUntil("report recovered", 5_000) {
            compose.waitForIdle()
            homeVm.monthlyReportState.value is HomeSectionState.Loaded
        }
        compose.onNodeWithTag("homeRetryHistory").performScrollTo().performClick()
        compose.waitUntil("history recovered", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.recentHistory?.size == 1
        }
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true)
            .assertTextContains("۱۲٬۰۰۰٬۰۰۰ تومان")
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertTextContains("۵۶٬۰۰۰", substring = true)
    }

    @Test
    fun switchingVehicleDuringRetryInvalidatesInFlightResultsAndErrorState() = runBlocking<Unit> {
        val vehicleA = testVehicle.copy(id = "vehicle-a", displayLabel = "پژو ۲۰۷")
        val vehicleB = testVehicle.copy(id = "vehicle-b", displayLabel = "سمند LX")
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)

        org.junit.Assert.assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                EntryInput(
                    vehicleId = vehicleA.id,
                    category = "repair",
                    occurredOn = "2026-11-23",
                    amountRials = 50_000_000L,
                ),
                kilometers = 40_000L,
            ),
        )
        org.junit.Assert.assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                2_000L,
                EntryInput(
                    vehicleId = vehicleB.id,
                    category = "wash",
                    occurredOn = "2026-11-23",
                    amountRials = 10_000_000L,
                ),
                kilometers = 20_000L,
            ),
        )

        val gateA = CompletableDeferred<Unit>()
        val fault = FaultControl(
            failVehicleId = vehicleA.id,
            failHistory = true,
            failEntries = true,
            failMileage = true,
            failReadings = true,
        )
        val faultyDb = FaultyVehicleDatabase(database, fault)
        homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(faultyDb.vehicleDao()),
            ledgerRepository = LedgerRepository(faultyDb),
            clock = clock,
        )

        renderHomeScreen()
        compose.waitUntil("vehicle A retry visible", 5_000) {
            compose.waitForIdle()
            compose.onAllNodesWithTag("homeRetryHistory").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("homeRetryReport").fetchSemanticsNodes().isNotEmpty()
        }

        // Start retry for vehicle A while gating its flow in-flight
        fault.failHistory = false
        fault.failEntries = false
        fault.gateVehicleId = vehicleA.id
        fault.gate = gateA
        compose.onNodeWithTag("homeRetryReport").performScrollTo().performClick()
        compose.onNodeWithTag("homeRetryHistory").performScrollTo().performClick()

        // Switch to vehicle B before A's retry completes
        compose.onNodeWithTag("homeOpenVehicleSwitcher").performScrollTo().performClick()
        compose.waitUntil("switcher sheet open", 5_000) {
            compose.waitForIdle()
            compose.onAllNodesWithTag("switchVehicle:${vehicleB.id}", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("switchVehicle:${vehicleB.id}").performSemanticsAction(SemanticsActions.OnClick) { it() }

        compose.waitUntil("vehicle B selected", 5_000) {
            compose.waitForIdle()
            homeVm.state.value.selectedVehicle?.id == vehicleB.id
        }
        compose.waitUntil("vehicle B sections loaded", 5_000) {
            compose.waitForIdle()
            homeVm.monthlyReportState.value is HomeSectionState.Loaded &&
                homeVm.state.value.historyState is HomeSectionState.Loaded &&
                homeVm.state.value.mileageState is HomeSectionState.Loaded &&
                homeVm.state.value.readingsState is HomeSectionState.Loaded
        }

        // Complete A's in-flight deferred; B must never show A's amounts or A's error/retry state
        gateA.complete(Unit)
        compose.waitForIdle()

        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
            .assertTextContains(vehicleB.displayLabel)
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true)
            .assertTextContains("۱٬۰۰۰٬۰۰۰ تومان")
        compose.onNodeWithTag("homeMileageValue", useUnmergedTree = true)
            .assertTextContains("۲۰٬۰۰۰", substring = true)
        compose.onNodeWithText("۵٬۰۰۰٬۰۰۰ تومان").assertDoesNotExist()
        compose.onNodeWithTag("homeRetryHistory").assertDoesNotExist()
        compose.onNodeWithTag("homeRetryReport").assertDoesNotExist()
        compose.onNodeWithTag("homeRetryMileage").assertDoesNotExist()
        compose.onNodeWithTag("homeRetryReadings").assertDoesNotExist()
    }

    @Test
    fun topBarBellBadgeDisplaysPersianDueCountAndHidesWhenZero() {
        val rem1 = ReminderEntity("r1", testVehicle.id, "بیمه", dueOn = "2026-11-20", dueKilometers = null, state = "due")
        val rem2 = ReminderEntity("r2", testVehicle.id, "روغن", dueOn = "2026-11-21", dueKilometers = null, state = "due")
        val baseState = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 50_000L,
            mileageLoaded = true,
        )

        renderHomeScreen(state = baseState, dueReminders = listOf(rem1, rem2))
        compose.onNodeWithTag("homeRemindersAction").assertIsDisplayed()
        compose.onNodeWithTag("homeRemindersBadge")
            .assertIsDisplayed()
            .assertTextContains("۲")

        renderHomeScreen(state = baseState, dueReminders = listOf(rem1))
        compose.onNodeWithTag("homeRemindersBadge")
            .assertIsDisplayed()
            .assertTextContains("۱")

        renderHomeScreen(state = baseState, dueReminders = emptyList())
        assertTrue(
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun approachingRemindersBannerSuppressesWhenDueCountPositiveEvenIfDueListNullAndOpensOnClick() {
        val dueReminder = ReminderEntity(
            id = "rem-due-1",
            vehicleId = testVehicle.id,
            title = "بیمه شخص ثالث",
            dueOn = "2026-11-20",
            dueKilometers = null,
            state = "due",
        )
        val baseState = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 50_000L,
            mileageLoaded = true,
        )

        // 1. Finding 3 case: dueReminders == null while dueRemindersCount > 0 & approachingRemindersCount > 0
        renderHomeScreen(
            state = baseState.copy(dueRemindersCount = 2, approachingRemindersCount = 1),
            dueReminders = null,
        )
        compose.onNodeWithTag("homeRemindersBadge")
            .assertIsDisplayed()
            .assertTextContains("۲")
        compose.onNodeWithTag("homeApproachingReminders").assertDoesNotExist()

        // 2. Active due list non-empty + approaching > 0 -> shows due banner, suppresses approaching banner
        renderHomeScreen(
            state = baseState.copy(dueRemindersCount = 1, approachingRemindersCount = 1),
            dueReminders = listOf(dueReminder),
        )
        compose.onNodeWithTag("homeDue:${dueReminder.id}").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeApproachingReminders").assertDoesNotExist()

        // 3. dueReminders == emptyList() overrides stale state count -> hides badge, shows approaching banner
        var openedVehicleId: String? = null
        renderHomeScreen(
            state = baseState.copy(dueRemindersCount = 1, approachingRemindersCount = 2),
            dueReminders = emptyList(),
            onOpenReminders = { openedVehicleId = it.id },
        )
        assertTrue(
            compose.onAllNodesWithTag("homeRemindersBadge", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        compose.onNodeWithTag("homeApproachingReminders")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertTextContains("۲", substring = true)
            .performClick()
        org.junit.Assert.assertEquals(testVehicle.id, openedVehicleId)

        // 4. dueReminders == null && dueRemindersCount == 0 && approachingRemindersCount > 0 -> shows approaching banner
        renderHomeScreen(
            state = baseState.copy(dueRemindersCount = 0, approachingRemindersCount = 1),
            dueReminders = null,
        )
        compose.onNodeWithTag("homeApproachingReminders")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun fuelCardDisplaysAverageLatestComparisonAndRelativePriceDate() {
        val today = JalaliDates.captureDefaultDate(clock)
        val e1 = HistoryEntry(
            id = "f1",
            vehicleId = testVehicle.id,
            category = "fuel",
            occurredOn = today.minusDays(5).toString(),
            createdAtEpochMillis = 1_000L,
            notes = null,
            amountRials = 1_200_000L,
            fuelVolumeMl = 40_000L,
            linkedOdometerKm = 20_000L,
            isFullTank = true,
            fuelUnitPriceRialsPerLiter = 30_000L,
        )
        val e2 = e1.copy(
            id = "f2",
            occurredOn = today.minusDays(3).toString(),
            createdAtEpochMillis = 2_000L,
            linkedOdometerKm = 20_500L,
        )
        val e3 = e1.copy(
            id = "f3",
            occurredOn = today.minusDays(1).toString(),
            createdAtEpochMillis = 3_000L,
            amountRials = 1_500_000L,
            fuelVolumeMl = 30_000L,
            linkedOdometerKm = 21_000L,
            fuelUnitPriceRialsPerLiter = 50_000L,
        )

        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 21_000L,
                mileageLoaded = true,
                allHistory = listOf(e3, e2, e1),
            ),
        )

        compose.onNodeWithTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeConsumptionCard")) and hasText("۷٫۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeFuelLatestConsumption")) and hasText("۶٫۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeFuelLatestPrice")) and hasText("۵٬۰۰۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeFuelLatestPrice")) and hasText("دیروز", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )

        // Single fuel entry: consumption is insufficient, yet latest fuel unit price still renders
        val singleToday = e1.copy(
            id = "f-single",
            occurredOn = today.toString(),
            amountRials = 900_000L,
            fuelVolumeMl = 30_000L,
            fuelUnitPriceRialsPerLiter = 30_000L,
        )
        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 20_000L,
                mileageLoaded = true,
                allHistory = listOf(singleToday),
            ),
        )
        compose.onNodeWithText("دادهٔ کافی برای محاسبه نیست").performScrollTo().assertIsDisplayed()
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeFuelLatestPrice")) and hasText("۳٬۰۰۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeFuelLatestPrice")) and hasText("امروز", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun costComparisonCardSplitsCurrentAndPreviousJalaliMonthFuelVsOther() {
        val today = JalaliDates.captureDefaultDate(clock)
        val curMonth = checkNotNull(JalaliDates.monthOf(today))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        val curStart = checkNotNull(JalaliDates.monthRange(curMonth)).startInclusive
        val prevStart = checkNotNull(JalaliDates.monthRange(prevMonth)).startInclusive

        val curFuel = HistoryEntry("c1", testVehicle.id, "fuel", curStart.toString(), 1_000L, null, 1_500_000L, 50_000L, null, isFullTank = false)
        val curOther = HistoryEntry("c2", testVehicle.id, "oil_change", curStart.plusDays(1).toString(), 2_000L, null, 3_500_000L, null, null, isFullTank = false)
        val prevFuel = HistoryEntry("p1", testVehicle.id, "fuel", prevStart.plusDays(5).toString(), 3_000L, null, 900_000L, 30_000L, null, isFullTank = false)
        val prevOther = HistoryEntry("p2", testVehicle.id, "wash", prevStart.plusDays(6).toString(), 4_000L, null, 2_100_000L, null, null, isFullTank = false)

        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 30_000L,
                mileageLoaded = true,
                allHistory = listOf(curOther, curFuel, prevOther, prevFuel),
            ),
        )

        compose.onNodeWithTag("homeCostComparisonCard").performScrollTo().assertIsDisplayed()
        // Collapsed by default so Home stays uncluttered
        assertTrue(
            "Comparison breakdown should be collapsed by default",
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeCostComparisonCard")) and hasText("۱۵۰٬۰۰۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isEmpty(),
        )
        compose.onNodeWithTag("homeCostComparisonToggle").performScrollTo().performClick()
        listOf("۱۵۰٬۰۰۰", "۳۵۰٬۰۰۰", "۵۰۰٬۰۰۰", "۹۰٬۰۰۰", "۲۱۰٬۰۰۰", "۳۰۰٬۰۰۰").forEach { expected ->
            assertTrue(
                "Expected '$expected' inside homeCostComparisonCard",
                compose.onAllNodes(
                    hasAnyAncestor(hasTestTag("homeCostComparisonCard")) and hasText(expected, substring = true),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes().isNotEmpty(),
            )
        }
        assertTrue(
            "Expected MoM percent badge on homeMonthlyDeltaBadge",
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeMonthlyDeltaBadge")) and hasText("٪", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )

        // Fault state must not leak zero comparison numbers
        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 30_000L,
                mileageLoaded = true,
                historyState = HomeSectionState.Unavailable(),
            ),
        )
        compose.onNodeWithTag("homeCostComparisonToggle").performScrollTo().performClick()
        compose.onNodeWithTag("homeCostComparisonCard").performScrollTo().assertIsDisplayed()
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeCostComparisonCard")) and hasText("سوخت", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun trendsSparklineCardDisplaysPercentageBaselineAndInvokesOnOpenCharts() {
        val today = JalaliDates.captureDefaultDate(clock)
        val f1 = HistoryEntry("s1", testVehicle.id, "fuel", today.minusDays(10).toString(), 1_000L, null, 1_200_000L, 40_000L, 10_000L, isFullTank = true)
        val f2 = HistoryEntry("s2", testVehicle.id, "fuel", today.minusDays(5).toString(), 2_000L, null, 1_200_000L, 40_000L, 10_500L, isFullTank = true)
        val f3 = HistoryEntry("s3", testVehicle.id, "fuel", today.minusDays(1).toString(), 3_000L, null, 900_000L, 30_000L, 11_000L, isFullTank = true)

        var chartsOpened = false
        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 11_000L,
                mileageLoaded = true,
                allHistory = listOf(f3, f2, f1),
            ),
            onOpenCharts = { chartsOpened = true },
        )

        compose.onNodeWithTag("homeTrendsSparklineCard")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeTrendsSparklineCard")) and hasText("٪", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeTrendsSparklineCard")) and hasText("۷٫۰", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )

        compose.onNodeWithTag("homeTrendsSparklineCard").performClick()
        assertTrue(chartsOpened)

        // Insufficient data state shows explanation rather than fake numbers
        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 11_000L,
                mileageLoaded = true,
                allHistory = emptyList(),
            ),
        )
        compose.onNodeWithTag("homeTrendsSparklineCard").performScrollTo().assertIsDisplayed()
        assertTrue(
            compose.onAllNodes(
                hasAnyAncestor(hasTestTag("homeTrendsSparklineCard")) and hasText("دو سوخت‌گیری باک پر", substring = true),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun recentEntriesShowsUpToFiveCompactRowsAndHidesSixth() {
        val today = JalaliDates.captureDefaultDate(clock)
        val entriesNewestFirst = (6 downTo 1).map { idx ->
            HistoryEntry(
                id = "recent-$idx",
                vehicleId = testVehicle.id,
                category = "wash",
                occurredOn = today.minusDays((6 - idx).toLong()).toString(),
                createdAtEpochMillis = idx * 1_000L,
                notes = null,
                amountRials = idx * 500_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = null,
                isFullTank = false,
            )
        }

        renderHomeScreen(
            state = HomeUiState(
                vehicles = listOf(testVehicle),
                selectedVehicleId = testVehicle.id,
                selectedVehicleMileage = 15_000L,
                mileageLoaded = true,
                allHistory = entriesNewestFirst,
            ),
        )

        for (idx in 6 downTo 2) {
            compose.onNodeWithTag("homeRecent:recent-$idx").performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("homeRecent:recent-1").assertDoesNotExist()
    }

    @Test
    fun r1HomeCardsRenderWithoutOverflowAt320dp150FontScaleInLightAndDarkThemes() {
        val today = JalaliDates.captureDefaultDate(clock)
        val curMonth = checkNotNull(JalaliDates.monthOf(today))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        val prevStart = checkNotNull(JalaliDates.monthRange(prevMonth)).startInclusive

        val entries = listOf(
            HistoryEntry("e6", testVehicle.id, "fuel", today.toString(), 6_000L, null, 1_500_000L, 30_000L, 21_000L, isFullTank = true, fuelUnitPriceRialsPerLiter = 50_000L),
            HistoryEntry("e5", testVehicle.id, "fuel", today.minusDays(2).toString(), 5_000L, null, 1_200_000L, 40_000L, 20_500L, isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
            HistoryEntry("e4", testVehicle.id, "fuel", prevStart.plusDays(3).toString(), 4_000L, null, 1_200_000L, 40_000L, 20_000L, isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
            HistoryEntry("e3", testVehicle.id, "oil_change", today.minusDays(3).toString(), 3_000L, null, 2_000_000L, null, null, isFullTank = false),
            HistoryEntry("e2", testVehicle.id, "wash", today.minusDays(4).toString(), 2_000L, null, 500_000L, null, null, isFullTank = false),
            HistoryEntry("e1", testVehicle.id, "parts", prevStart.toString(), 1_000L, null, 800_000L, null, null, isFullTank = false),
        )
        val narrowVehicle = testVehicle.copy(displayLabel = "پژو ۲۰۷ اتوماتیک سفید مدل ۱۴۰۲")
        val state = HomeUiState(
            vehicles = listOf(narrowVehicle),
            selectedVehicleId = narrowVehicle.id,
            selectedVehicleMileage = 21_000L,
            mileageLoaded = true,
            allHistory = entries,
            dueRemindersCount = 2,
        )

        for (dark in listOf(false, true)) {
            renderHomeScreen(
                state = state,
                darkTheme = dark,
                fontScale = 1.5f,
                widthDp = 320,
            )

            compose.onNodeWithTag("homeOpenVehicleSwitcher").assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("homeRemindersAction").assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("homeRemindersBadge", useUnmergedTree = true).assertIsDisplayed()

            val nameLayout = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(nameLayout) }
            assertTrue(!nameLayout.single().hasVisualOverflow)

            compose.onNodeWithTag("homeOpenDashboard").performScrollTo().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("homeCostComparisonCard").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("homeTrendsSparklineCard").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("homeOpenHistory").performScrollTo().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun bentoRowStacksAtNarrowWidthAndHeroShowsDeltaBadge() {
        val today = JalaliDates.captureDefaultDate(clock)
        val curMonth = checkNotNull(JalaliDates.monthOf(today))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        val curDate = today
        val prevDate = checkNotNull(JalaliDates.monthRange(prevMonth)).startInclusive
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 30_000L,
            mileageLoaded = true,
            allHistory = listOf(
                HistoryEntry("c1", testVehicle.id, "fuel", curDate.toString(), 2_000L, null, 2_000_000L, 40_000L, 30_000L, isFullTank = true),
                HistoryEntry("p1", testVehicle.id, "fuel", prevDate.toString(), 1_000L, null, 1_000_000L, 20_000L, 29_500L, isFullTank = true),
            ),
        )

        renderHomeScreen(state = state, widthDp = 320, fontScale = 1.5f)
        compose.onNodeWithTag("homeMonthlyDeltaBadge", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()
        val fuelBounds = compose.onNodeWithTag("homeConsumptionCard").getUnclippedBoundsInRoot()
        val trendBounds = compose.onNodeWithTag("homeTrendsSparklineCard").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Bento cards to stack vertically at 320dp/1.5x: fuel=$fuelBounds, trend=$trendBounds",
            fuelBounds.left == trendBounds.left && fuelBounds.right == trendBounds.right && fuelBounds.bottom < trendBounds.top,
        )
    }

    @Test
    fun skeletonLoadingSettlesCleanlyWithoutHangingWaitForIdle() {
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            mileageState = HomeSectionState.Loading,
            historyState = HomeSectionState.Loading,
        )

        renderHomeScreen(state = state, widthDp = 400)
        compose.waitForIdle()
        compose.onNodeWithTag("homeHistoryLoading").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeConsumptionCard").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeTrendsSparklineCard").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun oneShotHomeEntrySavedSnackbarDisplaysAndConsumesWithoutReplaying() {
        var consumed = 0
        val showSaved = androidx.compose.runtime.mutableStateOf(true)
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 10_000L,
            mileageLoaded = true,
            allHistory = emptyList(),
        )
        compose.mainClock.autoAdvance = false
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        HomeScreen(
                            viewModel = homeVm,
                            state = state,
                            onOpenHistory = {},
                            onOpenDashboard = { _, _ -> },
                            onAddVehicle = {},
                            onEditVehicle = {},
                            showEntrySavedBanner = showSaved.value,
                            onDismissEntrySaved = {
                                consumed++
                                showSaved.value = false
                            },
                            onQuickAddEntry = {},
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(300L)
        compose.onNodeWithTag("homeEntrySavedBanner").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5_000L)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        org.junit.Assert.assertEquals(1, consumed)
        compose.onNodeWithTag("homeEntrySavedBanner").assertDoesNotExist()
        compose.onNodeWithTag("homeEmptyAddEntry").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun multiMillionTomanComparisonStacksWithZeroOverlapBetweenColumns() {
        val today = JalaliDates.captureDefaultDate(clock)
        val curMonth = checkNotNull(JalaliDates.monthOf(today))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        val prevDate = checkNotNull(JalaliDates.monthRange(prevMonth)).startInclusive
        val state = HomeUiState(
            vehicles = listOf(testVehicle),
            selectedVehicleId = testVehicle.id,
            selectedVehicleMileage = 89_000L,
            mileageLoaded = true,
            allHistory = listOf(
                HistoryEntry("mm-cur-fuel", testVehicle.id, "fuel", today.toString(), 4_000L, null, 60_000_000L, 60_000L, 89_000L, isFullTank = true),
                HistoryEntry("mm-cur-other", testVehicle.id, "repair", today.toString(), 3_000L, null, 65_000_000L, null, null, isFullTank = false),
                HistoryEntry("mm-prev-fuel", testVehicle.id, "fuel", prevDate.toString(), 2_000L, null, 45_000_000L, 45_000L, 88_200L, isFullTank = true),
                HistoryEntry("mm-prev-other", testVehicle.id, "oil_change", prevDate.toString(), 1_000L, null, 42_500_000L, null, null, isFullTank = false),
            ),
        )

        renderHomeScreen(state = state, widthDp = 360)
        compose.onNodeWithTag("homeCostComparisonToggle").performScrollTo().performClick()
        // Scroll the previous-month (lower) column into view first so both bounds are read at the same scroll offset.
        compose.onNodeWithTag("homeComparisonPreviousCol").performScrollTo().assertIsDisplayed()
        val currentBounds = compose.onNodeWithTag("homeComparisonCurrentCol").getUnclippedBoundsInRoot()
        val prevBounds = compose.onNodeWithTag("homeComparisonPreviousCol").getUnclippedBoundsInRoot()
        val verticalClear = currentBounds.bottom <= prevBounds.top || prevBounds.bottom <= currentBounds.top
        val horizontalClear = currentBounds.right <= prevBounds.left || prevBounds.right <= currentBounds.left
        assertTrue(
            "Comparison columns must not overlap with multi-million Toman amounts: current=$currentBounds, prev=$prevBounds",
            verticalClear || horizontalClear,
        )
        assertTrue("Expected stacked layout for >= 10,000,000 Toman comparison", currentBounds.bottom <= prevBounds.top)
    }

    @Test
    fun homeMonthlyBudgetCapPersistsShowsProgressAndClearsCleanly() {
        val today = JalaliDates.captureDefaultDate(clock)
        runBlocking {
            database.vehicleDao().insert(testVehicle)
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                org.unishiasy.vehiclelog.data.EntryInput(testVehicle.id, "other", today.toString(), 20_000_000L),
            )
        }
        renderHomeScreen()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("homeBudgetEditAction").fetchSemanticsNodes().isNotEmpty()
        }

        // Initially no budget progress bar
        compose.onNodeWithTag("homeMonthlyBudgetProgress").assertDoesNotExist()
        compose.onNodeWithTag("homeBudgetEditAction").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeBudgetDialog").assertIsDisplayed()

        // Set cap = 5,000,000 Toman (50,000,000 Rials) -> 2,000,000 / 5,000,000 = 40%
        compose.onNodeWithTag("homeBudgetInput").performTextReplacement("5000000")
        compose.onNodeWithTag("homeBudgetSave").performClick()
        compose.waitForIdle()

        assertEquals(50_000_000L, BudgetPreferences(context).budgetRialsFor(testVehicle.id))
        compose.onNodeWithTag("homeMonthlyBudgetProgress").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("۴۰٪", substring = true).assertIsDisplayed()

        // Tap progress bar to clear cap
        compose.onNodeWithTag("homeMonthlyBudgetProgress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeBudgetClear").performClick()
        compose.waitForIdle()

        assertEquals(null, BudgetPreferences(context).budgetRialsFor(testVehicle.id))
        compose.onNodeWithTag("homeMonthlyBudgetProgress").assertDoesNotExist()
    }

    @Test
    fun homeInlineMonthSwitcherStepsThroughMonthsAndUpdatesDisplayedTotal() {
        val today = JalaliDates.captureDefaultDate(clock)
        val curMonth = checkNotNull(JalaliDates.monthOf(today))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        val prevDate = checkNotNull(JalaliDates.monthRange(prevMonth)).startInclusive
        runBlocking {
            database.vehicleDao().insert(testVehicle)
            ledgerRepo.create(
                UUID.randomUUID(),
                2_000L,
                org.unishiasy.vehiclelog.data.EntryInput(testVehicle.id, "other", today.toString(), 10_000_000L),
            )
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                org.unishiasy.vehiclelog.data.EntryInput(testVehicle.id, "other", prevDate.toString(), 35_000_000L),
            )
        }
        renderHomeScreen()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithText("۱٬۰۰۰٬۰۰۰ تومان", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // Next month is disabled at current month; Prev month steps back and updates total to 3,500,000 Toman
        compose.onNodeWithTag("homeMonthNext").assertIsNotEnabled()
        compose.onNodeWithTag("homeMonthPrev").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("homeMonthTotal").assertTextContains("۳٬۵۰۰٬۰۰۰ تومان")
        compose.onNodeWithTag("homeMonthNext").assertIsEnabled().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeMonthTotal").assertTextContains("۱٬۰۰۰٬۰۰۰ تومان")
    }

    @Test
    fun homeVehicleCarouselAppearsOnlyForMultipleVehiclesAndSwitchesSelection() {
        val secondVehicle = VehicleEntity(id = "vehicle-soren", kind = "car", displayLabel = "سمند سورن")
        runBlocking {
            database.vehicleDao().insert(testVehicle)
        }
        renderHomeScreen()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("homeSelectedVehicleCard").fetchSemanticsNodes().isNotEmpty()
        }
        // Single vehicle -> no carousel clutter
        compose.onNodeWithTag("homeVehicleCarousel").assertDoesNotExist()

        runBlocking {
            database.vehicleDao().insert(secondVehicle)
        }
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("homeVehicleCarousel").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("homeVehicleCarousel").assertIsDisplayed()
        compose.onNodeWithTag("homeVehiclePill:${secondVehicle.id}").performClick()
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            homeVm.state.value.selectedVehicle?.id == secondVehicle.id
        }
        compose.onNodeWithTag("homeSelectedVehicleName", useUnmergedTree = true).assertTextContains("سمند سورن")
    }

    private class FaultControl(
        var failVehicleId: String? = null,
        var failHistory: Boolean = false,
        var failEntries: Boolean = false,
        var failMileage: Boolean = false,
        var failReadings: Boolean = false,
        var gateVehicleId: String? = null,
        var gate: CompletableDeferred<Unit>? = null,
    ) {
        val midStreamFailure = MutableStateFlow(false)

        fun shouldFail(vehicleId: String, flag: Boolean): Boolean =
            flag && (failVehicleId == null || failVehicleId == vehicleId)

        fun triggerMidStreamFailure() {
            midStreamFailure.value = true
        }

        fun resetMidStreamFailure() {
            midStreamFailure.value = false
        }
    }

    private class FaultyVehicleDatabase(
        private val delegate: VehicleDatabase,
        private val fault: FaultControl,
    ) : VehicleDatabase() {
        private val wrappedLedgerDao = object : LedgerDao by delegate.ledgerDao() {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            override fun observeHistoryForVehicle(vehicleId: String): Flow<List<HistoryEntry>> =
                fault.midStreamFailure.flatMapLatest { failedMidStream ->
                    if (failedMidStream && fault.shouldFail(vehicleId, fault.failHistory)) {
                        flow { throw SQLiteException("Simulated history read failure") }
                    } else {
                        delegate.ledgerDao().observeHistoryForVehicle(vehicleId).onStart {
                            if (fault.gateVehicleId == vehicleId) fault.gate?.await()
                            if (fault.shouldFail(vehicleId, fault.failHistory)) {
                                throw SQLiteException("Simulated history read failure")
                            }
                        }
                    }
                }

            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            override fun observeForVehicle(vehicleId: String): Flow<List<EntryEntity>> =
                fault.midStreamFailure.flatMapLatest { failedMidStream ->
                    if (failedMidStream && fault.shouldFail(vehicleId, fault.failEntries)) {
                        flow { throw SQLiteException("Simulated report read failure") }
                    } else {
                        delegate.ledgerDao().observeForVehicle(vehicleId).onStart {
                            if (fault.gateVehicleId == vehicleId) fault.gate?.await()
                            if (fault.shouldFail(vehicleId, fault.failEntries)) {
                                throw SQLiteException("Simulated report read failure")
                            }
                        }
                    }
                }
        }

        private val wrappedOdometerDao = object : OdometerDao by delegate.odometerDao() {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            override fun observeCurrentMileage(vehicleId: String): Flow<Long?> =
                fault.midStreamFailure.flatMapLatest { failedMidStream ->
                    if (failedMidStream && fault.shouldFail(vehicleId, fault.failMileage)) {
                        flow { throw SQLiteException("Simulated mileage read failure") }
                    } else {
                        delegate.odometerDao().observeCurrentMileage(vehicleId).onStart {
                            if (fault.shouldFail(vehicleId, fault.failMileage)) {
                                throw SQLiteException("Simulated mileage read failure")
                            }
                        }
                    }
                }

            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            override fun observeStandaloneForVehicle(vehicleId: String): Flow<List<OdometerReadingEntity>> =
                fault.midStreamFailure.flatMapLatest { failedMidStream ->
                    if (failedMidStream && fault.shouldFail(vehicleId, fault.failReadings)) {
                        flow { throw SQLiteException("Simulated readings read failure") }
                    } else {
                        delegate.odometerDao().observeStandaloneForVehicle(vehicleId).onStart {
                            if (fault.shouldFail(vehicleId, fault.failReadings)) {
                                throw SQLiteException("Simulated readings read failure")
                            }
                        }
                    }
                }
        }

        override fun vehicleDao(): VehicleDao = delegate.vehicleDao()
        override fun ledgerDao(): LedgerDao = wrappedLedgerDao
        override fun odometerDao(): OdometerDao = wrappedOdometerDao
        override fun reminderDao(): ReminderDao = delegate.reminderDao()
        override fun backupDao(): BackupDao = delegate.backupDao()
        override fun entryTemplateDao(): org.unishiasy.vehiclelog.data.local.EntryTemplateDao = delegate.entryTemplateDao()
        override fun tripDao(): org.unishiasy.vehiclelog.data.local.TripDao = delegate.tripDao()
        override fun clearAllTables() = delegate.clearAllTables()
        override fun createInvalidationTracker(): InvalidationTracker =
            InvalidationTracker(this, emptyMap(), emptyMap(), "vehicles", "entries", "odometer_readings", "reminders")
    }
}
