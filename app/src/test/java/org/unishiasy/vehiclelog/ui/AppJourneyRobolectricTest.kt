package org.unishiasy.vehiclelog.ui

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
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
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.export.ReportExportRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.ledger.LedgerHost
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.reminders.RemindersViewModel
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.tools.ReportsExportViewModel
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppJourneyRobolectricTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
    private val vehicle = VehicleEntity(
        id = "00000000-0000-4000-8000-000000000001",
        kind = "car",
        displayLabel = "سمند LX",
        productionYear = 1400,
        productionYearCalendar = "solar_hijri",
    )
    private lateinit var database: VehicleDatabase
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var ledgerVm: LedgerViewModel
    private lateinit var reminderVm: RemindersViewModel
    private lateinit var vehicleVm: VehicleViewModel

    private var hostJobs: List<Job> = emptyList()

    @After
    fun tearDown() {
        stopHost()
        if (::database.isInitialized) database.close()
    }

    private fun stopHost() {
        if (hostJobs.isEmpty()) return
        val activity = compose.activity
        compose.runOnIdle {
            activity.setContent { }
            activity.viewModelStore.clear()
            hostJobs.forEach { it.cancel() }
        }
        compose.waitForIdle()
        hostJobs = emptyList()
    }


    private fun mountHost(
        seedVehicle: Boolean = true,
        beforeMount: suspend (LedgerRepository, ReminderRepository) -> Unit = { _, _ -> },
    ) {
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        val vehicleRepo = VehicleRepository(database.vehicleDao())
        ledgerRepo = LedgerRepository(database)
        reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val exportRepo = ReportExportRepository(context, vehicleRepo, ledgerRepo, clock = clock)
        runBlocking {
            if (seedVehicle) {
                database.vehicleDao().insert(vehicle)
            }
            beforeMount(ledgerRepo, reminderRepo)
        }
        val act = compose.activity
        act.runOnUiThread {
            val factory = viewModelFactory {
                initializer { HomeViewModel(vehicleRepo, ledgerRepo, clock = clock, reminderRepository = reminderRepo) }
                initializer { LedgerViewModel(ledgerRepo, clock) }
                initializer { VehicleViewModel(vehicleRepo) }
                initializer { RemindersViewModel(reminderRepo, ledgerRepo, clock) }
                initializer { ReportsExportViewModel(exportRepo, vehicleRepo, ledgerRepo, context.contentResolver, clock = clock) }
            }
            val provider = ViewModelProvider(act, factory)
            val homeVm = provider["robo-home", HomeViewModel::class.java]
            ledgerVm = provider["robo-ledger", LedgerViewModel::class.java]
            vehicleVm = provider["robo-vehicles", VehicleViewModel::class.java]
            reminderVm = provider["robo-reminders", RemindersViewModel::class.java]
            val reportsExportVm = provider["robo-reports-export", ReportsExportViewModel::class.java]
            hostJobs = listOf(homeVm, ledgerVm, vehicleVm, reminderVm, reportsExportVm).mapNotNull { it.viewModelScope.coroutineContext[Job] }

            act.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    VehicleLogTheme {
                        LedgerHost(vehicleVm, ledgerVm, homeVm, reminderVm, reportsExport = reportsExportVm)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun entryFabHidesDuringHomeAndTimelineScrollInBothDirections() {
        val oldestId = UUID.randomUUID()
        val lastHomeEntryId = UUID.randomUUID()
        val entryCount = 24
        mountHost { ledger, _ ->
            ledger.create(oldestId, 0L, EntryInput(vehicle.id, "other", "2026-03-20", 10_000L))
            repeat(entryCount) { index ->
                ledger.create(
                    if (index == entryCount - 3) lastHomeEntryId else UUID.randomUUID(),
                    index.toLong(),
                    EntryInput(vehicle.id, "other", "2026-03-21", 10_000L),
                )
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("entryFab").fetchSemanticsNodes().isNotEmpty()
        }
        val fab = compose.onNodeWithTag("entryFab")
        val dock = compose.onNodeWithTag("appBottomDock")
        fab.assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.dock_new_entry)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.dock_new_entry)).assertDoesNotExist()
        assertTrue(fab.fetchSemanticsNode().boundsInRoot.bottom <= dock.fetchSemanticsNode().boundsInRoot.top)

        fun verifyDuringScroll(tag: String) {
            val content = compose.onNodeWithTag(tag)
            for (direction in listOf(-1, 1)) {
                compose.mainClock.autoAdvance = false
                try {
                    content.performTouchInput {
                        down(center)
                        moveBy(Offset(0f, height * 0.3f * direction))
                    }
                    compose.mainClock.advanceTimeBy(600)
                    fab.assertDoesNotExist()
                } finally {
                    content.performTouchInput { cancel() }
                    compose.mainClock.autoAdvance = true
                }
                compose.waitForIdle()
                fab.assertIsDisplayed()
            }
        }

        val home = compose.onNodeWithTag("homeScreen")
        val floatingDock = compose.onNodeWithTag("floatingBottomDock")
        assertTrue(home.fetchSemanticsNode().boundsInRoot.bottom >= floatingDock.fetchSemanticsNode().boundsInRoot.bottom)
        verifyDuringScroll("homeScreen")
        home.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
        compose.waitForIdle()
        val lastHomeRow = compose.onNodeWithTag("homeRecent:$lastHomeEntryId").assertIsDisplayed()
        assertTrue(lastHomeRow.fetchSemanticsNode().boundsInRoot.bottom <= fab.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("ledgerHistoryList").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            compose.onNodeWithTag("ledgerHistoryList").fetchSemanticsNode().boundsInRoot.bottom >=
                floatingDock.fetchSemanticsNode().boundsInRoot.bottom,
        )
        verifyDuringScroll("ledgerHistoryList")
        compose.onNodeWithTag("ledgerHistoryList").performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, 10_000f)
        }
        compose.waitForIdle()
        val lastRow = compose.onNodeWithTag("ledgerRecent:$oldestId").assertIsDisplayed()
        val rowBottom = lastRow.fetchSemanticsNode().boundsInRoot.bottom
        val fabTop = fab.fetchSemanticsNode().boundsInRoot.top
        assertTrue("Last row bottom ($rowBottom) must be above FAB top ($fabTop)", rowBottom <= fabTop)
        fab.performClick()
        compose.onNodeWithTag("entrySelectorSheet").assertIsDisplayed()
    }

    @Test
    fun editingLegacyFuelNotesPreservesExactStoredAmount() {
        val id = UUID.randomUUID()
        val amount = 123_451L
        mountHost { ledger, _ ->
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(id, 1, EntryInput(vehicle.id, "fuel", "2026-03-21", amount, "7.25")),
            )
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("ledgerRecent:$id").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("ledgerRecent:$id").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("entryDetailEdit").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entryDetailEdit").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { it() }
        val details = compose.onNodeWithTag("ledgerDetailsToggle")
        if (compose.onAllNodesWithTag("ledgerNotes").fetchSemanticsNodes().isEmpty()) {
            details.performScrollTo().performClick()
        }
        compose.onNodeWithTag("ledgerNotes").performScrollTo().performTextReplacement("یادداشت جدید")
        compose.onNodeWithTag("ledgerSave").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val state = ledgerVm.state.value
            state.draft == null || state.result != null || state.fieldErrors.isNotEmpty()
        }
        val state = ledgerVm.state.value
        assertEquals("Fuel save failed with ${state.fieldErrors} and ${state.result}", null, state.draft)
        val entry = runBlocking { ledgerRepo.findById(id) }
        assertEquals(amount, entry?.amountRials)
        assertEquals(7_250L, entry?.fuelVolumeMl)
        assertEquals("یادداشت جدید", entry?.notes)
    }

    @Test
    fun selectedVehicleReopensWithItsPhotoAndSavedModelCalendar() {
        val first = vehicle.copy(photoUri = "content://photos/samand")
        val second = vehicle.copy(id = "test-v-2", displayLabel = "پژو", photoUri = "content://photos/peugeot")
        mountHost { _, _ ->
            database.vehicleDao().update(first)
            database.vehicleDao().insert(second)
        }
        fun editSelected(expected: VehicleEntity) {
            val editTag = "homeEditVehicle:${expected.id}"
            compose.waitUntil(5_000) { compose.onAllNodesWithTag(editTag).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(editTag).performScrollTo().performClick()
            assertEquals(expected.id, vehicleVm.state.value.draft?.id)
            assertEquals(expected.photoUri, vehicleVm.state.value.draft?.input?.photoUri)
        }
        val profiles = listOf(
            Triple(first, "۱۴۰۲", R.string.vehicle_solar_hijri),
            Triple(second, "۲۰۲۰", R.string.vehicle_gregorian),
        )
        for ((profile, year, calendar) in profiles) {
            if (profile == second) {
                compose.onNodeWithTag("homeOpenVehicleSwitcher").performClick()
                compose.onNodeWithTag("switchVehicle:${profile.id}").performClick()
            }
            editSelected(profile)
            val expectedCalendar = if (calendar == R.string.vehicle_solar_hijri) "solar_hijri" else "gregorian"
            val picker = hasAnyAncestor(hasTestTag("vehicleModelPicker"))
            val pickerOpen = compose.onNodeWithTag("vehicleModelPickerOpen")
            val yearNumber = if (calendar == R.string.vehicle_solar_hijri) 1402 else 2020
            val initialInput = vehicleVm.state.value.draft?.input

            pickerOpen.performScrollTo().performClick()
            compose.onNode(hasText(context.getString(calendar)) and picker)
                .performSemanticsAction(SemanticsActions.OnClick) { it() }
            assertEquals(initialInput, vehicleVm.state.value.draft?.input)
            if (calendar == R.string.vehicle_gregorian) {
                compose.onNode(hasText(context.getString(R.string.date_picker_close)) and picker).performClick()
                assertEquals(initialInput, vehicleVm.state.value.draft?.input)
                pickerOpen.performScrollTo().performClick()
                compose.onNode(hasText(context.getString(calendar)) and picker)
                    .performSemanticsAction(SemanticsActions.OnClick) { it() }
            }
            compose.onNodeWithTag("vehicleModelYears").performScrollToKey(yearNumber)
            compose.onNodeWithTag("vehicleModelYear:$yearNumber").performClick()
            assertEquals(expectedCalendar, vehicleVm.state.value.draft?.input?.productionYearCalendar)
            assertEquals(year, vehicleVm.state.value.draft?.input?.productionYear)
            compose.onNodeWithTag("vehicleSave").assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.OnClick) { it() }
            compose.waitUntil(5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vehicleVm.state.value.draft == null || vehicleVm.state.value.saveResult != null
            }
            assertEquals("Vehicle save result: ${vehicleVm.state.value.saveResult}", null, vehicleVm.state.value.draft)
            val saved = runBlocking { checkNotNull(database.vehicleDao().findById(profile.id)) }
            assertEquals(expectedCalendar, saved.productionYearCalendar)
            assertEquals(profile.photoUri, saved.photoUri)
            compose.waitUntil(5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vehicleVm.state.value.vehicles?.contains(saved) == true
            }
            editSelected(profile)
            assertEquals(year, vehicleVm.state.value.draft?.input?.productionYear)
            assertEquals(expectedCalendar, vehicleVm.state.value.draft?.input?.productionYearCalendar)
            compose.runOnIdle { vehicleVm.cancel() }
        }
    }

    @Test
    fun createsVehicleWithOnlyItsNameFromTheIme() {
        mountHost(seedVehicle = false)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("vehicleAddButton").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("vehicleAddButton").performScrollTo().performClick()
        val name = compose.onNodeWithTag("vehicleName").assertTextContains("نام خودرو")
        compose.onNodeWithText("مشخصات اختیاری خودرو").assertIsDisplayed()
        compose.onNodeWithTag("vehicleSave").assertIsDisplayed()
        name.performTextReplacement("سمند LX")
        name.performImeAction()
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vehicleVm.state.value.draft == null && vehicleVm.state.value.vehicles?.size == 1
        }
        val saved = runBlocking { database.vehicleDao().observeAll().first().single() }
        assertEquals(VehicleEntity(saved.id, "car", "سمند LX"), saved)
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }

    @Test
    fun registersPolicyWithInsurerAndKeepsOnlyNotesInTheDisclosure() {
        mountHost()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("entryFab").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:insurance").performScrollTo().performClick()
        val currencyLabel = "هزینه بیمه (تومان)"
        val amount = compose.onNodeWithTag("ledgerAmount").assertTextContains(currencyLabel)
        val insurer = compose.onNodeWithTag("ledgerPolicyInsurer")
        val typeChoices = compose.onNodeWithTag("policyTypeChoices")
        assertTrue(amount.getUnclippedBoundsInRoot().bottom <= insurer.getUnclippedBoundsInRoot().top)
        assertTrue(insurer.getUnclippedBoundsInRoot().bottom <= typeChoices.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("ledgerDateToday").assertDoesNotExist()
        compose.onNodeWithTag("ledgerDateYesterday").assertDoesNotExist()
        compose.onNodeWithTag("ledgerTime").assertDoesNotExist()
        compose.onNodeWithTag("ledgerTimePickerOpen").assertDoesNotExist()
        compose.onNodeWithTag("ledgerMileage").assertDoesNotExist()
        compose.onNodeWithTag("ledgerPolicyExtrasToggle").assertExists()
        compose.onNodeWithTag("ledgerPolicyNumber").assertDoesNotExist()
        compose.onNodeWithTag("ledgerStationName").assertDoesNotExist()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()
        amount.performScrollTo().performClick()
        amount.assertIsFocused().assertTextContains(currencyLabel)
        amount.performImeAction()
        amount.assertTextContains(currencyLabel).assert(SemanticsMatcher.expectValue(
            SemanticsProperties.Error,
            context.getString(R.string.ledger_amount_required),
        ))
        insurer.performScrollTo().performTextReplacement("بیمهٔ نمونه")
        compose.onNodeWithText("شخص ثالث").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerDetailsToggle").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerNotes").performScrollTo().performTextReplacement("تمدید شد")
        compose.onNodeWithTag("ledgerStationName").assertDoesNotExist()
        assertEquals("third_party", ledgerVm.state.value.draft?.policyType)
        amount.performScrollTo().performTextReplacement("۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵۸۰٫۸")
        amount.performImeAction()
        amount.assertTextContains(currencyLabel).assert(SemanticsMatcher.expectValue(
            SemanticsProperties.Error,
            context.getString(R.string.ledger_amount_invalid),
        ))
        assertEquals("۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵۸۰٫۸", ledgerVm.state.value.draft?.amount)
        assertEquals("بیمهٔ نمونه", ledgerVm.state.value.draft?.policyInsurer)
        assertTrue(runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first().isEmpty() })
        amount.performTextReplacement("۳۰۰٬۰۰۰")
        amount.assertTextContains(currencyLabel)
        amount.performImeAction()

        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val state = ledgerVm.state.value
            state.draft == null || state.fieldErrors.isNotEmpty() || state.result != null
        }
        val state = ledgerVm.state.value
        assertEquals("Policy save failed with ${state.fieldErrors} and ${state.result}", null, state.draft)
        val history = runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first() }
        val entry = history.single()
        assertEquals("insurance", entry.category)
        assertEquals("third_party", entry.policyType)
        assertEquals(3_000_000L, entry.amountRials)
        assertEquals(null, entry.occurredAtMinute)
        assertEquals(null, entry.linkedOdometerKm)
        assertEquals(JalaliDates.addMonths(entry.occurredOn, 12), entry.policyExpiresOn)
        assertEquals("بیمهٔ نمونه", entry.policyInsurer)
        assertEquals("تمدید شد", entry.notes)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.waitForIdle()
        fun verifyMonthlyTotal(formatted: String) {
            compose.onNodeWithTag("ledgerOpenDashboard").performClick()
            compose.waitUntil(5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                compose.onAllNodesWithTag("dashboardTotal").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("dashboardTotal").assertTextContains(formatted)
            compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag("dashboardCategory:insurance"))
            compose.onNodeWithTag("dashboardCategory:insurance").assertTextContains(formatted)
            compose.onNodeWithContentDescription(context.getString(R.string.dashboard_back)).performClick()
        }
        verifyMonthlyTotal("۳۰۰٬۰۰۰ تومان")

        val entryTag = "ledgerRecent:${entry.id}"
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag(entryTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag(entryTag))
        compose.onNodeWithTag(entryTag).performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("entryDetailEdit").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("بیمهٔ نمونه").assertExists()
        compose.onNode(hasText("۳۰۰٬۰۰۰ تومان") and hasAnyAncestor(hasTestTag("entryDetailSheet"))).assertExists()
        compose.onNodeWithTag("entryDetailEdit").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            ledgerVm.state.value.draft?.editing == true
        }
        insurer.performScrollTo().assertTextContains("بیمهٔ نمونه")
        amount.performScrollTo().assertTextContains(currencyLabel).assertTextContains("۳۰۰٬۰۰۰")
        amount.performTextReplacement("٣٠٠٬٠٠٠٫١")
        amount.performImeAction()
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            ledgerVm.state.value.draft == null
        }
        val updated = runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first().single() }
        assertEquals(entry.copy(amountRials = 3_000_001L), updated)
        verifyMonthlyTotal("۳۰۰٬۰۰۰٫۱ تومان")

        runBlocking {
            val exported = ByteArrayOutputStream()
            val notifications = ReminderNotifications(context, { emptyList() })
            assertEquals(BackupOutcome.Exported, BackupRepository(database, notifications, {}).export { exported })
            val target = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
                .addCallback(reminderConstraints).allowMainThreadQueries().build()
            try {
                val backup = BackupRepository(target, notifications, {})
                assertEquals(BackupOutcome.Restored, backup.restore { ByteArrayInputStream(exported.toByteArray()) })
                val restored = LedgerRepository(target)
                assertEquals(updated, restored.observeHistoryForVehicle(vehicle.id).first().single())
                assertEquals(3_000_001L, restored.observeMonthlyReport(vehicle.id).first()
                    .months.single().totals.totalRialsAsLongOrNull())
            } finally {
                target.close()
            }
        }
    }

    @Test
    fun newExpenseClosesFromTheLeftOfTheMaterialTopBarBackToHomeWithoutSaving() {
        mountHost()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("entryFab").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:expense").performClick()

        val close = compose.onNodeWithContentDescription(context.getString(R.string.ledger_close_new_entry))
        val title = compose.onNodeWithText("ثبت هزینه و سرویس")
        close.assertIsDisplayed()
        assertTrue(close.fetchSemanticsNode().boundsInRoot.right <= title.fetchSemanticsNode().boundsInRoot.left)
        compose.onNodeWithText("انصراف").assertDoesNotExist()
        compose.onNodeWithTag("ledgerSave").assertIsDisplayed()

        close.performClick()
        compose.waitUntil(5_000) { ledgerVm.state.value.vehicle == null }
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }

    @Test
    fun historyFabOpensFuelAndBackProtectsTheDraft() {
        mountHost()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:history").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:history").performClick()
        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:fuel").performClick()
        compose.onNodeWithTag("ledgerAmount").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledgerVolume").performTextReplacement("۲٫۵")
        compose.onNodeWithTag("fuelPrice:1500").performScrollTo().performClick()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(context.getString(R.string.ledger_keep_draft)).performClick()
        compose.onNodeWithTag("fuelCalculatedTotal").performScrollTo().assertTextContains("۳٬۷۵۰", substring = true)

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(context.getString(R.string.ledger_discard_draft_action)).performClick()
        compose.onNodeWithTag("ledgerHistoryList").assertIsDisplayed()
        assertEquals(vehicle.id, ledgerVm.state.value.vehicle?.id)
        assertEquals(null, ledgerVm.state.value.draft)
    }

    @Test
    fun homeVehicleSwitcherOpensVehicleManagementAndReturnsToHome() {
        mountHost()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("homeScreen").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithTag("homeOpenVehicleSwitcher").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("manageVehiclesButton").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("manageVehiclesButton").performClick()
        compose.waitForIdle()

        compose.onNodeWithText(context.getString(R.string.vehicle_list_title)).assertIsDisplayed()
        compose.onNodeWithTag("vehicleAddButton").assertIsDisplayed()

        compose.onNodeWithTag("vehicleManageBack").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }

    @Test
    fun remindersHideMissingMileageWarningWhenMileageExistsAndConfirmCancel() {
        val reminderId = UUID.randomUUID()
        mountHost { ledger, reminders ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, "2026-03-20", 12_000L))
            reminders.create(vehicle.id, reminderId, ReminderInput("تعویض روغن", dueKilometers = 15_000L))
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("homeRemindersAction").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("homeRemindersAction").performClick()
        compose.waitUntil(5_000) { reminderVm.state.value.list?.mileage == 12_000L }

        compose.onNodeWithTag("reminderFab").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("reminderMileageType").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("reminderMileageType").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.reminder_missing_mileage)).assertDoesNotExist()
        compose.onNodeWithText("آخرین کارکرد ثبت‌شده", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("reminderSheetClose").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderCancel:$reminderId"))
        compose.onNodeWithTag("reminderCancel:$reminderId").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("reminderDismissCancel").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminderCancel:$reminderId"))
        compose.onNodeWithTag("reminderCancel:$reminderId").assertIsDisplayed()

        compose.onNodeWithTag("reminderCancel:$reminderId").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("reminderConfirmCancel").performClick()
        compose.waitUntil(5_000) { reminderVm.state.value.list?.rows?.singleOrNull()?.state == "canceled" }
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("remindersClosedToggle"))
        compose.onNodeWithTag("remindersClosedToggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("reminder:$reminderId"))
        compose.onNodeWithText(context.getString(R.string.reminder_status_canceled)).assertIsDisplayed()
        compose.onNodeWithTag("remindersScreen").performScrollToNode(hasText(context.getString(R.string.reminder_canceled)))
        compose.onNodeWithText(context.getString(R.string.reminder_canceled)).assertIsDisplayed()
    }

    @Test
    fun fuelMileageStaysAvailableOnConflictWhileNotesStayCollapsed() {
        val entryId = UUID.randomUUID()
        mountHost { ledger, _ ->
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, "2026-03-22", 20_000L))
            ledger.create(entryId, 1_794_000_000_000L, EntryInput(vehicle.id, "repair", "2026-03-21", 500_000L))
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("homeRecent:$entryId").fetchSemanticsNodes().isNotEmpty() }

        // Scroll the last entry above the floating navigation and FAB before tapping it.
        compose.onNodeWithTag("homeScreen").performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, 10_000f)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("homeRecent:$entryId").assertIsDisplayed().performClick()
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("entryDetailEdit").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("entryDetailEdit").performClick()
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            ledgerVm.state.value.draft?.id == entryId
        }
        compose.waitForIdle()
        compose.onNodeWithTag("ledgerMileage").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()

        // In a new fuel entry, the notes stay collapsed while mileage is directly editable
        compose.activity.runOnUiThread {
            ledgerVm.back()
            ledgerVm.newEntry()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()
        compose.onNodeWithTag("ledgerMileage").assertExists()
        compose.onNodeWithTag("ledgerVolume").performTextReplacement("۳۰")
        compose.onNodeWithTag("fuelPrice:custom").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerUnitPrice").performScrollTo().performTextReplacement("۴۰۰۰")
        compose.onNodeWithTag("ledgerMileage").performScrollTo().performTextReplacement("۲۵۰۰۰")
        compose.onNodeWithTag("ledgerSave").assertIsDisplayed().performClick()

        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithText(context.getString(R.string.ledger_mileage_conflict_action))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(EntrySaveResult.MileageConflict, ledgerVm.state.value.result)
        compose.onNodeWithTag("ledgerMileage").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()
    }

    @Test
    fun savedFuelAndOilChangeReconcileInHomeHistoryAndReport() {
        val otherVehicle = vehicle.copy(id = "test-v-2", displayLabel = "خودروی دوم")
        val dueId = UUID.randomUUID()
        mountHost { _, reminders ->
            database.vehicleDao().insert(otherVehicle)
            reminders.create(vehicle.id, dueId, ReminderInput("یادآور نمونه", dueOn = "2026-03-21"))
        }

        fun awaitTag(tag: String) {
            compose.waitUntil(5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                compose.onAllNodesWithTag(tag, useUnmergedTree = tag == "homeMonthTotal").fetchSemanticsNodes().isNotEmpty()
            }
        }
        fun saveEntry(expectedCount: Int) {
            compose.onNodeWithTag("ledgerSave").assertIsDisplayed().performClick()
            compose.waitUntil(5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                val state = ledgerVm.state.value
                state.vehicle == null &&
                    state.draft == null &&
                    compose.onAllNodesWithTag("homeScreen").fetchSemanticsNodes().isNotEmpty() &&
                    runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first().size == expectedCount }
            }
        }

        awaitTag("entryFab")
        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:fuel").performClick()
        awaitTag("ledgerVolume")
        compose.onNodeWithTag("ledgerVolume").performScrollTo().performTextReplacement("۳۰")
        compose.onNodeWithTag("fuelPrice:5000").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerTimePickerOpen").performScrollTo().performClick()
        compose.onNodeWithTag("timePickerHourWheel").performScrollToIndex(14)
        compose.onNodeWithTag("timePickerMinuteWheel").performScrollToIndex(30)
        compose.onNodeWithTag("timePickerConfirm").performClick()
        saveEntry(1)

        awaitTag("entryFab")
        compose.onNodeWithTag("entryFab").performClick()
        compose.onNodeWithTag("selectorOption:expense").performClick()
        awaitTag("ledgerCategory")
        val category = compose.onNodeWithTag("ledgerCategory").assertTextContains("انتخاب دسته‌بندی")
        val mileage = compose.onNodeWithTag("ledgerMileage")
        val amount = compose.onNodeWithTag("ledgerAmount")
        assertTrue(category.getUnclippedBoundsInRoot().bottom <= amount.getUnclippedBoundsInRoot().top)
        assertTrue(amount.getUnclippedBoundsInRoot().bottom <= mileage.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("ledgerDateToday").assertDoesNotExist()
        compose.onNodeWithTag("ledgerDateYesterday").assertDoesNotExist()
        compose.onNodeWithTag("ledgerStationName").assertDoesNotExist()
        compose.onNodeWithTag("ledgerNotes").assertDoesNotExist()
        compose.onNodeWithTag("ledgerSave").performClick()
        compose.onNodeWithText(context.getString(R.string.ledger_category_invalid)).assertIsDisplayed()
        assertEquals(null, ledgerVm.state.value.draft?.category)

        category.performScrollTo().performClick()
        val categoryPositions = listOf("oil_change", "repair", "wash", "parts", "other").map { key ->
            compose.onNodeWithTag("ledgerCategory:$key").getUnclippedBoundsInRoot().top
        }
        assertTrue(categoryPositions.zipWithNext().all { (before, after) -> before < after })
        compose.onNodeWithTag("ledgerCategory:oil_change").performClick()
        amount.assertTextContains("مبلغ (تومان)")
        amount.performScrollTo().performTextReplacement("۸۵۰٬۰۰۰")
        mileage.performScrollTo().performTextReplacement("۵۶۰۰۰")
        compose.onNodeWithTag("ledgerDatePickerOpen").performScrollTo().performClick()
        compose.onNodeWithTag("jalaliPickerToday").assertDoesNotExist()
        compose.onNodeWithTag("jalaliPickerConfirm").performClick()
        compose.onNodeWithTag("ledgerTimePickerOpen").performScrollTo().performClick()
        compose.onNodeWithTag("timePickerHourWheel").performScrollToIndex(16)
        compose.onNodeWithTag("timePickerMinuteWheel").performScrollToIndex(45)
        compose.onNodeWithTag("timePickerConfirm").performClick()
        compose.onNodeWithTag("ledgerDetailsToggle").performScrollTo().performClick()
        compose.onNodeWithTag("ledgerNotes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ledgerStationName").assertDoesNotExist()
        saveEntry(2)

        val entries = runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first() }.associateBy { it.category }
        assertEquals(setOf("fuel", "oil_change"), entries.keys)
        assertEquals(setOf("2026-03-21"), entries.values.map { it.occurredOn }.toSet())
        val fuel = entries.getValue("fuel")
        val oil = entries.getValue("oil_change")
        assertEquals(30_000L, fuel.fuelVolumeMl)
        assertEquals(1_500_000L, fuel.amountRials)
        assertEquals(14 * 60 + 30, fuel.occurredAtMinute)
        assertEquals(null, fuel.linkedOdometerKm)
        assertEquals(null, fuel.stationName)
        assertEquals(8_500_000L, oil.amountRials)
        assertEquals(56_000L, oil.linkedOdometerKm)
        assertEquals(16 * 60 + 45, oil.occurredAtMinute)

        awaitTag("dockTab:history")
        compose.onNodeWithTag("dockTab:history").performClick()
        awaitTag("ledgerHistoryList")
        val oilTag = "ledgerRecent:${oil.id}"
        awaitTag(oilTag)
        compose.onNodeWithTag("ledgerHistoryList").performScrollToNode(hasTestTag(oilTag))
        compose.onNodeWithTag(oilTag).assertIsDisplayed()
            .assertTextContains(checkNotNull(JalaliDates.formatGregorian(oil.occurredOn)), substring = true)
            .assertTextContains("۵۶٬۰۰۰", substring = true)

        val total = "۱٬۰۰۰٬۰۰۰ تومان"
        compose.activity.runOnUiThread { ledgerVm.back() }
        awaitTag("homeMonthTotal")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(total).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true).assertTextContains(total)
        compose.onNodeWithTag("homeOpenDashboard").performScrollTo().performClick()
        awaitTag("dashboardTotal")
        compose.onNodeWithTag("dashboardVehicle").assertTextContains(vehicle.displayLabel)
        compose.onNodeWithTag("dashboardMonth").assertTextContains("فروردین ۱۴۰۵")
        compose.onNodeWithTag("dashboardTotal").assertTextContains(total)
        for ((category, subtotal) in listOf("fuel" to "۱۵۰٬۰۰۰ تومان", "oil_change" to "۸۵۰٬۰۰۰ تومان")) {
            val tag = "dashboardCategory:$category"
            compose.onNodeWithTag("monthlyDashboard").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertTextContains(subtotal)
        }

        compose.onNodeWithContentDescription(context.getString(R.string.dashboard_back)).performClick()
        awaitTag("homeDue:$dueId")
        awaitTag("homeOpenVehicleSwitcher")
        compose.onNodeWithTag("homeOpenVehicleSwitcher").performScrollTo().performClick()
        awaitTag("switchVehicle:${otherVehicle.id}")
        compose.onNodeWithTag("switchVehicle:${otherVehicle.id}").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("۰ تومان").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true).assertTextContains("۰ تومان")
        compose.onNodeWithTag("homeRecent:${oil.id}").assertDoesNotExist()
        compose.onNodeWithTag("homeRecent:${fuel.id}").assertDoesNotExist()
        compose.onNodeWithTag("homeDue:$dueId").assertDoesNotExist()
        compose.onNodeWithTag("homeOpenDashboard").performScrollTo().performClick()
        awaitTag("dashboardTotal")
        compose.onNodeWithTag("dashboardVehicle").assertTextContains(otherVehicle.displayLabel)
        compose.onNodeWithTag("dashboardMonth").assertTextContains("فروردین ۱۴۰۵")
        compose.onNodeWithTag("dashboardTotal").assertTextContains("۰ تومان")
    }

    @Test
    fun mandatoryOfflineJourneysRecoverRecordsTotalsAndRemindersAfterReopen() {
        val dbFile = File(context.cacheDir, "offline-journey-${UUID.randomUUID()}.db")
        val oilId = UUID.randomUUID()
        fun openDb(): VehicleDatabase = Room.databaseBuilder(context, VehicleDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()

        fun mount(keyPrefix: String, db: VehicleDatabase) {
            val vRepo = VehicleRepository(db.vehicleDao())
            ledgerRepo = LedgerRepository(db)
            reminderRepo = ReminderRepository(db, ledgerRepo, clock)
            val act = compose.activity
            act.runOnUiThread {
                val factory = viewModelFactory {
                    initializer { HomeViewModel(vRepo, ledgerRepo, clock = clock) }
                    initializer { LedgerViewModel(ledgerRepo, clock) }
                    initializer { VehicleViewModel(vRepo) }
                    initializer { RemindersViewModel(reminderRepo, ledgerRepo, clock) }
                }
                val provider = ViewModelProvider(act, factory)
                val homeVm = provider["$keyPrefix-home", HomeViewModel::class.java]
                ledgerVm = provider["$keyPrefix-ledger", LedgerViewModel::class.java]
                val vehicleVm = provider["$keyPrefix-vehicles", VehicleViewModel::class.java]
                reminderVm = provider["$keyPrefix-reminders", RemindersViewModel::class.java]
                hostJobs = listOf(homeVm, ledgerVm, vehicleVm, reminderVm).mapNotNull { it.viewModelScope.coroutineContext[Job] }
                act.setContent {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        VehicleLogTheme {
                            LedgerHost(vehicleVm, ledgerVm, homeVm, reminderVm)
                        }
                    }
                }
            }
            compose.waitForIdle()
        }

        fun awaitState(description: String, predicate: () -> Boolean) {
            compose.waitUntil(description, 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                predicate()
            }
        }

        fun awaitTag(tag: String) = awaitState(tag) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }

        fun scrollToReminderTag(tag: String) {
            compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag(tag))
            val dockTop = compose.onNodeWithTag("appBottomDock").getUnclippedBoundsInRoot().top
            if (compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().bottom > dockTop) {
                compose.onNodeWithTag("remindersScreen").performTouchInput {
                    swipeUp(startY = height * 0.6f, endY = height * 0.45f)
                }
            }
        }

        fun openReminders() {
            awaitTag("homeRemindersAction")
            compose.onNodeWithTag("homeRemindersAction").performClick()
            awaitTag("remindersScreen")
        }

        fun openCreateForm(dueCount: Int) {
            awaitState("$dueCount due reminders") { reminderVm.state.value.list?.due?.size == dueCount }
            if (compose.onAllNodesWithTag("reminderFormSheet").fetchSemanticsNodes().isEmpty()) {
                awaitTag("reminderFab")
                compose.onNodeWithTag("reminderFab").performClick()
            }
            awaitTag("reminderTitle")
            compose.waitUntil(5_000) {
                try {
                    compose.onNodeWithTag("reminderTitle").assertIsFocused()
                    true
                } catch (_: AssertionError) {
                    false
                }
            }
            compose.onNodeWithTag("reminderTitle").assertIsDisplayed().assertIsFocused()
        }

        fun enterReminderField(tag: String, value: String) {
            compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
        }

        fun saveReminder() {
            compose.onNodeWithTag("reminderSave").performScrollTo().performClick()
        }

        val total = "۱٬۰۰۰٬۰۰۰ تومان"
        val futureTitle = "سرویس دوره‌ای بعدی"
        val dueTitle = "تعویض فیلتر"
        val extraId = UUID.randomUUID()
        fun verifyHomeTotal() {
            awaitState("Home total $total") {
                compose.onAllNodesWithText(total).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("homeMonthTotal", useUnmergedTree = true).assertTextContains(total)
        }

        try {
            database = openDb()
            runBlocking {
                database.vehicleDao().insert(vehicle)
                assertEquals(
                    EntrySaveResult.Saved,
                    LedgerRepository(database).create(
                        oilId, 1_774_087_000_000L,
                        EntryInput(vehicle.id, "oil_change", "2026-03-21", 8_500_000L),
                        kilometers = 56_000L,
                    ),
                )
            }
            mount("run1", database)

            awaitTag("entryFab")
            compose.onNodeWithTag("entryFab").performClick()
            compose.onNodeWithTag("selectorOption:fuel").performClick()
            awaitTag("ledgerVolume")
            compose.onNodeWithTag("ledgerVolume").performScrollTo().performTextReplacement("۳۰")
            compose.onNodeWithTag("fuelPrice:5000").performScrollTo().performClick()
            compose.onNodeWithTag("ledgerSave").assertIsDisplayed().performClick()
            awaitState("two saved ledger entries returned to home") {
                ledgerVm.state.value.vehicle == null &&
                    ledgerVm.state.value.draft == null &&
                    compose.onAllNodesWithTag("homeScreen").fetchSemanticsNodes().isNotEmpty() &&
                    runBlocking { ledgerRepo.observeHistoryForVehicle(vehicle.id).first().size == 2 }
            }
            verifyHomeTotal()

            openReminders()
            openCreateForm(dueCount = 0)
            enterReminderField("reminderTitle", futureTitle)
            enterReminderField("reminderDate", "۱۴۰۵/۰۲/۰۱")
            saveReminder()
            awaitState("future reminder saved") {
                reminderVm.state.value.list?.rows?.singleOrNull()?.title == futureTitle
            }
            compose.runOnIdle { assertTrue(reminderVm.state.value.list?.due.orEmpty().isEmpty()) }

            openCreateForm(dueCount = 0)
            enterReminderField("reminderTitle", dueTitle)
            compose.onNodeWithTag("reminderMileageType").performScrollTo()
            compose.onNodeWithTag("reminderMileageType").performClick()
            enterReminderField("reminderMileage", "۵۶۰۰۰")
            saveReminder()
            awaitState("mileage reminder due at equality") {
                val list = reminderVm.state.value.list
                list?.mileage == 56_000L && list.due.singleOrNull()?.title == dueTitle
            }
            val dueReminder = checkNotNull(reminderVm.state.value.list).due.single()
            assertEquals(56_000L, dueReminder.dueKilometers)
            val dueTag = "reminder:${dueReminder.id}"
            scrollToReminderTag("reminderDueSection")
            compose.onNodeWithTag("reminderDueSection").assertIsDisplayed()
            scrollToReminderTag(dueTag)
            compose.onNodeWithText(dueTitle).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.reminder_status_due)).assertIsDisplayed()
            openCreateForm(dueCount = 1)

            // A second due fixture exercises the shortcut with a longer due section.
            runBlocking { reminderRepo.create(vehicle.id, extraId, ReminderInput("یادآور آزمایشی", dueOn = "2026-03-21")) }
            openCreateForm(dueCount = 2)
            runBlocking { reminderRepo.cancel(vehicle.id, extraId) }
            awaitState("only the mileage reminder is due") { reminderVm.state.value.list?.due?.singleOrNull()?.id == dueReminder.id }

            compose.activity.runOnUiThread { reminderVm.back() }
            awaitTag("homeDue:${dueReminder.id}")
            openReminders()
            val completeTag = "reminderComplete:${dueReminder.id}"
            scrollToReminderTag(completeTag)
            compose.onNodeWithTag(completeTag).assertIsDisplayed().assertTextContains("انجام شد")
            compose.onNodeWithTag(completeTag).performClick()
            awaitState("mileage reminder completed") {
                val list = reminderVm.state.value.list
                list?.due?.isEmpty() == true && list.rows.any { it.id == dueReminder.id && it.state == "completed" }
            }
            compose.onNodeWithTag("reminderDueSection").assertDoesNotExist()
            compose.onNodeWithTag("remindersScreen").performScrollToNode(hasTestTag("remindersClosedToggle"))
            compose.onNodeWithTag("remindersClosedToggle").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("remindersScreen").performScrollToNode(hasText(context.getString(R.string.reminder_status_completed)))
            compose.onNodeWithText(context.getString(R.string.reminder_status_completed)).assertIsDisplayed()
            compose.activity.runOnUiThread { reminderVm.back() }
            verifyHomeTotal()
            compose.onNodeWithTag("homeDue:${dueReminder.id}").assertDoesNotExist()

            stopHost()
            database.close()
            database = openDb()
            mount("run2", database)
            verifyHomeTotal()
            compose.onNodeWithTag("homeDue:${dueReminder.id}").assertDoesNotExist()
            compose.onNodeWithTag("homeOpenDashboard").performScrollTo().performClick()
            awaitTag("dashboardTotal")
            compose.onNodeWithTag("dashboardTotal").assertTextContains(total)
            compose.activity.runOnUiThread {
                ledgerVm.back()
                ledgerVm.back()
            }
            openReminders()
            awaitState("all reminder states reloaded") { reminderVm.state.value.list?.rows?.size == 3 }
            val list = checkNotNull(reminderVm.state.value.list)
            assertTrue(list.due.isEmpty())
            assertEquals("completed", list.rows.single { it.id == dueReminder.id }.state)
            val future = list.rows.single { it.title == futureTitle }
            assertEquals("active", future.state)
            assertEquals("2026-04-21", future.dueOn)
            scrollToReminderTag("reminder:${future.id}")
            compose.onNodeWithText(futureTitle).assertIsDisplayed()
        } finally {
            stopHost()
            if (::database.isInitialized) database.close()
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun navigateToToolsTabOpenTripCalculatorAndReturn() {
        mountHost()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:tools").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:tools").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("toolsHubScreen").assertIsDisplayed()
        compose.onNodeWithTag("toolsCard:tripCalculator").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("tripCalculatorScreen").assertIsDisplayed()
        compose.onNodeWithTag("tripBackButton").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("toolsHubScreen").assertIsDisplayed()
        compose.onNodeWithTag("tripCalculatorScreen").assertDoesNotExist()

        compose.onNodeWithTag("dockTab:home").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }

    @Test
    fun homeTrendsSparklineOpensDashboardChartsAndBackReturnsToHome() {
        mountHost { ledger, _ ->
            ledger.create(
                UUID.randomUUID(), 1_000L,
                EntryInput(vehicle.id, "fuel", "2026-03-17", 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 10_000L,
            )
            ledger.create(
                UUID.randomUUID(), 2_000L,
                EntryInput(vehicle.id, "fuel", "2026-03-19", 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 10_500L,
            )
            ledger.create(
                UUID.randomUUID(), 3_000L,
                EntryInput(vehicle.id, "fuel", "2026-03-21", 900_000L, "30", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 11_000L,
            )
        }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("homeTrendsSparklineCard").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("homeTrendsSparklineCard").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithTag("dashboardConsumptionChart").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("monthlyDashboard").assertIsDisplayed()
        compose.onNodeWithTag("dashboardConsumptionChart").assertIsDisplayed()

        compose.onNodeWithContentDescription(context.getString(R.string.dashboard_back)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }

    @Test
    fun toolsHubOpensTripCalculatorPrefilledWithVehicleConsumptionAndLatestPrice() {
        mountHost { ledger, _ ->
            ledger.create(
                UUID.randomUUID(), 1_000L,
                EntryInput(vehicle.id, "fuel", "2026-03-19", 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 20_000L,
            )
            ledger.create(
                UUID.randomUUID(), 2_000L,
                EntryInput(vehicle.id, "fuel", "2026-03-21", 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 20_500L,
            )
        }
        compose.waitUntil(5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.onAllNodesWithText("۳٬۰۰۰", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:tools").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("toolsCard:tripCalculator").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("tripCalculatorScreen").assertIsDisplayed()
        compose.onNodeWithTag("tripConsumptionInput").performScrollTo().assertTextContains("۸", substring = true)
        compose.onNodeWithTag("tripRateInput").performScrollTo().assertTextContains("۳۰۰۰", substring = true)
        compose.onNodeWithTag("tripDistanceInput").performScrollTo().performTextReplacement("250")
        compose.waitForIdle()
        compose.onNodeWithTag("tripTotalFuel").performScrollTo().assertTextContains("۲۰", substring = true)
        compose.onNodeWithTag("tripTotalCost").performScrollTo().assertTextContains("۶۰٬۰۰۰", substring = true)

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("toolsHubScreen").assertIsDisplayed()
    }

    @Test
    fun toolsHubOpensReportsExportScreenAndBackReturnsToToolsHub() {
        mountHost()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("dockTab:tools").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dockTab:tools").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("toolsCard:reportsExport").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("reportsExportScreen").assertIsDisplayed()
        compose.onNodeWithTag("exportSellerPdfButton").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportAnnualPdfButton").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exportFullCsvButton").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("exportBackButton").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("toolsHubScreen").assertIsDisplayed()

        compose.onNodeWithTag("toolsCard:reportsExport").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("reportsExportScreen").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("toolsHubScreen").assertIsDisplayed()

        compose.onNodeWithTag("dockTab:home").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("homeScreen").assertIsDisplayed()
    }
}
