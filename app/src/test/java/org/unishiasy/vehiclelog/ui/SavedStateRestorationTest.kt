package org.unishiasy.vehiclelog.ui

import android.content.Context
import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.EntryInput
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.ledger.DashboardTab
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.ui.ledger.EntryField
import org.unishiasy.vehiclelog.ui.ledger.FuelPrice
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold
import org.unishiasy.vehiclelog.ui.reminders.RemindersViewModel
import org.unishiasy.vehiclelog.ui.settings.BackupAction
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.settings.CloudSettingsViewModel
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavedStateRestorationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
    private val vehicle = VehicleEntity("restored-v-1", "car", "دنا پلاس", productionYear = 1401, productionYearCalendar = "solar_hijri")
    private lateinit var database: VehicleDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun SavedStateHandle.recreateViaBundle(): SavedStateHandle {
        val bundle: Bundle = savedStateProvider().saveState()
        return SavedStateHandle.createHandle(bundle, null)
    }

    @Test
    fun vehicleViewModelRestoresManagementAndUnsavedDraft() {
        val repo = VehicleRepository(database.vehicleDao())
        val originalHandle = SavedStateHandle()
        val firstVm = VehicleViewModel(repo, savedStateHandle = originalHandle)

        firstVm.openManagement()
        firstVm.addVehicle()
        firstVm.changeInput {
            it.copy(
                displayLabel = "پژو ۲۰۷",
                catalogKey = "peugeot_207",
                productionYear = "۱۴۰۲",
                productionYearCalendar = "solar_hijri",
            )
        }

        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = VehicleViewModel(repo, savedStateHandle = restoredHandle)
        val restored = restoredVm.state.value

        assertTrue(restored.managingList)
        assertNotNull(restored.draft)
        assertNull(restored.draft?.id)
        assertEquals("پژو ۲۰۷", restored.draft?.input?.displayLabel)
        assertEquals("peugeot_207", restored.draft?.input?.catalogKey)
        assertEquals("۱۴۰۲", restored.draft?.input?.productionYear)
        assertEquals("solar_hijri", restored.draft?.input?.productionYearCalendar)
    }

    @Test
    fun ledgerViewModelRestoresVehicleDraftAndResumesRoomObservation() = runBlocking {
        val ledgerRepo = LedgerRepository(database)
        database.vehicleDao().insert(vehicle)
        val existingId = UUID.randomUUID()
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(existingId, 1_774_087_200_000L, EntryInput(vehicle.id, "fuel", "2026-03-21", 2_500_000L, "40")),
        )

        val originalHandle = SavedStateHandle()
        val firstVm = LedgerViewModel(ledgerRepo, clock, originalHandle)
        firstVm.openQuickAdd(vehicle, EntryCategory.OilChange)
        firstVm.changeField(EntryField.Amount, "۷۵۰۰۰۰")
        firstVm.changeField(EntryField.Date, "۱۴۰۵/۰۱/۰۱")
        firstVm.changeField(EntryField.Mileage, "۳۴۰۰۰")
        firstVm.changeField(EntryField.Notes, "فیلتر هوا هم عوض شد")

        val expectedDraftId = firstVm.state.value.draft?.id
        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = LedgerViewModel(ledgerRepo, clock, restoredHandle)

        val entries = withTimeout(5_000) { restoredVm.state.first { !it.entries.isNullOrEmpty() } }.entries
        assertEquals(vehicle, restoredVm.state.value.vehicle)
        assertEquals(expectedDraftId, restoredVm.state.value.draft?.id)
        assertEquals(EntryCategory.OilChange, restoredVm.state.value.draft?.category)
        assertEquals("۷۵۰۰۰۰", restoredVm.state.value.draft?.amount)
        assertEquals("۱۴۰۵/۰۱/۰۱", restoredVm.state.value.draft?.date)
        assertEquals("۳۴۰۰۰", restoredVm.state.value.draft?.mileage)
        assertEquals("فیلتر هوا هم عوض شد", restoredVm.state.value.draft?.notes)
        assertEquals(listOf(existingId.toString()), entries?.map { it.id })
    }

    @Test
    fun ledgerViewModelRestoresAnExpenseWithNoCategorySelected() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicle)
        val repo = LedgerRepository(database)
        val handle = SavedStateHandle()
        val first = LedgerViewModel(repo, clock, handle)
        first.openQuickAdd(vehicle, initialCategory = null)
        first.changeField(EntryField.Amount, "۸۵۰۰۰۰")

        val restored = checkNotNull(LedgerViewModel(repo, clock, handle.recreateViaBundle()).state.value.draft)
        assertEquals(null, restored.category)
        assertEquals("۸۵۰۰۰۰", restored.amount)
    }

    @Test
    fun ledgerViewModelRestoresCustomFuelPriceAndCalculatedTotal() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicle)
        val repo = LedgerRepository(database)
        val handle = SavedStateHandle()
        val first = LedgerViewModel(repo, clock, handle)
        first.openQuickAdd(vehicle, EntryCategory.Fuel)
        first.changeField(EntryField.Volume, "۲٫۵")
        first.selectFuelPrice(FuelPrice.Custom)
        first.changeField(EntryField.UnitPrice, "۶٬۰۰۰")

        val restored = LedgerViewModel(repo, clock, handle.recreateViaBundle()).state.value.draft
        assertEquals(FuelPrice.Custom, restored?.fuelPrice)
        assertEquals("۶٬۰۰۰", restored?.customFuelPrice)
        assertEquals(150_000L, restored?.fuelAmountRials())
    }

    @Test
    fun ledgerViewModelRestoresDashboardSelectedMonthAndReport() = runBlocking {
        val ledgerRepo = LedgerRepository(database)
        database.vehicleDao().insert(vehicle)
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(UUID.randomUUID(), 1_774_087_200_000L, EntryInput(vehicle.id, "repair", "2026-03-20", 1_000_000L)),
        )

        val originalHandle = SavedStateHandle()
        val firstVm = LedgerViewModel(ledgerRepo, clock, originalHandle)
        firstVm.openDashboardForVehicle(vehicle)
        withTimeout(5_000) { firstVm.state.first { it.dashboard?.report != null } }
        val targetMonth = JalaliMonth(1404, 12)
        firstVm.selectDashboardMonth(targetMonth)

        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = LedgerViewModel(ledgerRepo, clock, restoredHandle)
        val restoredState = withTimeout(5_000) { restoredVm.state.first { it.dashboard?.report != null } }

        assertEquals(vehicle, restoredState.vehicle)
        assertEquals(targetMonth, restoredState.dashboard?.selectedMonth)
        assertNotNull(restoredState.dashboard?.report)
    }

    @Test
    fun ledgerViewModelRestoresDashboardTabTimeframeAndReportsExportOpen() = runBlocking {
        val ledgerRepo = LedgerRepository(database)
        database.vehicleDao().insert(vehicle)

        val originalHandle = SavedStateHandle()
        val firstVm = LedgerViewModel(ledgerRepo, clock, originalHandle)
        firstVm.openDashboardForVehicle(vehicle, initialTab = DashboardTab.CHARTS)
        firstVm.selectDashboardTimeframe(StatisticsTimeframe.THIS_YEAR)
        withTimeout(5_000) { firstVm.state.first { it.dashboard?.statistics != null } }

        val restoredDashVm = LedgerViewModel(ledgerRepo, clock, originalHandle.recreateViaBundle())
        val restoredDash = withTimeout(5_000) { restoredDashVm.state.first { it.dashboard?.statistics != null } }
        assertEquals(DashboardTab.CHARTS, restoredDash.dashboard?.selectedTab)
        assertEquals(StatisticsTimeframe.THIS_YEAR, restoredDash.dashboard?.selectedTimeframe)
        assertTrue(restoredDash.returnToHome)

        val exportHandle = SavedStateHandle()
        val exportVm = LedgerViewModel(ledgerRepo, clock, exportHandle)
        exportVm.openReportsExport()
        val restoredExportVm = LedgerViewModel(ledgerRepo, clock, exportHandle.recreateViaBundle())
        assertTrue(restoredExportVm.state.value.toolsOpen)
        assertTrue(restoredExportVm.state.value.reportsExportOpen)
        assertFalse(restoredExportVm.state.value.tripCalculatorOpen)
    }

    @Test
    fun ledgerViewModelRestoresInspectingEntryAndPendingDeletion() {
        val ledgerRepo = LedgerRepository(database)
        val originalHandle = SavedStateHandle()
        val firstVm = LedgerViewModel(ledgerRepo, clock, originalHandle)
        val targetId = UUID.randomUUID().toString()

        firstVm.openVehicle(vehicle)
        firstVm.inspectEntry(targetId)
        firstVm.requestDelete(targetId)

        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = LedgerViewModel(ledgerRepo, clock, restoredHandle)

        assertEquals(vehicle, restoredVm.state.value.vehicle)
        assertEquals(targetId, restoredVm.state.value.inspectingEntryId)
        assertEquals(targetId, restoredVm.state.value.entryPendingDeletion)
    }

    @Test
    fun remindersViewModelRestoresVehicleDraftAndValidation() {
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val originalHandle = SavedStateHandle()
        val firstVm = RemindersViewModel(reminderRepo, ledgerRepo, clock, originalHandle)

        firstVm.open(vehicle)
        firstVm.edit {
            it.copy(
                title = "تمدید بیمه شخص ثالث",
                threshold = ReminderThreshold.Mileage,
                mileage = "۴۰۰۰۰",
            )
        }
        val expectedDraftId = firstVm.state.value.draft.id

        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = RemindersViewModel(reminderRepo, ledgerRepo, clock, restoredHandle)
        val restored = restoredVm.state.value

        assertEquals(vehicle, restored.vehicle)
        assertEquals(expectedDraftId, restored.draft.id)
        assertEquals("تمدید بیمه شخص ثالث", restored.draft.title)
        assertEquals(ReminderThreshold.Mileage, restored.draft.threshold)
        assertEquals("۴۰۰۰۰", restored.draft.mileage)
        assertFalse(restored.showValidation)
    }

    @Test
    fun backupSettingsViewModelRestoresOpenAndPendingPickerAction() {
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val notifications = ReminderNotifications(context, reminderRepo::activeDateReminders, clock)
        val backupRepo = BackupRepository(database, notifications, {})
        val originalHandle = SavedStateHandle()
        val firstVm = BackupSettingsViewModel(backupRepo, context.contentResolver, originalHandle)

        firstVm.open()
        assertTrue(firstVm.startPicker(BackupAction.Export))

        val restoredHandle = originalHandle.recreateViaBundle()
        val restoredVm = BackupSettingsViewModel(backupRepo, context.contentResolver, restoredHandle)

        assertTrue(restoredVm.state.value.open)
        assertEquals(BackupAction.Export, restoredVm.state.value.action)
    }

    @Test
    fun backupSettingsViewModelRecoversFromProcessDeathDuringIo() {
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val notifications = ReminderNotifications(context, reminderRepo::activeDateReminders, clock)
        val backupRepo = BackupRepository(database, notifications, {})
        val handle = SavedStateHandle(
            mapOf(
                "backup_vm_open" to true,
                "backup_vm_action" to BackupAction.Export.name,
                "backup_vm_working" to true,
            ),
        )

        val restoredHandle = handle.recreateViaBundle()
        val restoredVm = BackupSettingsViewModel(backupRepo, context.contentResolver, restoredHandle)

        assertTrue(restoredVm.state.value.open)
        assertNull(restoredVm.state.value.action)
        assertFalse(restoredVm.state.value.working)
        assertEquals(org.unishiasy.vehiclelog.data.backup.BackupOutcome.StorageFailure, restoredVm.state.value.outcome)
    }

    @Test
    fun backupSettingsViewModelGeneratesDatedCollisionResistantFilename() {
        val ledgerRepo = LedgerRepository(database)
        val reminderRepo = ReminderRepository(database, ledgerRepo, clock)
        val notifications = ReminderNotifications(context, reminderRepo::activeDateReminders, clock)
        val backupRepo = BackupRepository(database, notifications, {})
        val vm = BackupSettingsViewModel(backupRepo, context.contentResolver)

        val instant = java.time.Instant.parse("2026-12-06T10:30:00Z")
        val first = vm.suggestedExportFilename(now = instant, suffix = "a1b2")
        val second = vm.suggestedExportFilename(now = instant, suffix = "c3d4")
        assertEquals("farmoon-backup-20261206-140000-a1b2.json", first)
        assertEquals("farmoon-backup-20261206-140000-c3d4.json", second)
    }

    @Test
    fun cloudSettingsViewModelRemainsExcludedFromSavedStateHandle() {
        val constructors = CloudSettingsViewModel::class.java.declaredConstructors
        assertTrue(
            constructors.none { ctor -> ctor.parameterTypes.any { it == SavedStateHandle::class.java } }
        )
    }

    @Test
    fun ledgerViewModelRestoresServiceReminderDraftOptions() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicle)
        val repo = LedgerRepository(database)
        val handle = SavedStateHandle()
        val first = LedgerViewModel(repo, clock, handle)
        first.openQuickAdd(vehicle, EntryCategory.OilChange)
        first.changeServiceReminder(true)
        first.changeServiceReminderThreshold(ReminderThreshold.Date)
        first.changeServiceReminderIntervalKm(10_000L)
        first.changeServiceReminderIntervalMonths(12)

        val restored = checkNotNull(LedgerViewModel(repo, clock, handle.recreateViaBundle()).state.value.draft)
        assertTrue(restored.createServiceReminder)
        assertEquals(ReminderThreshold.Date, restored.serviceReminderThreshold)
        assertEquals(10_000L, restored.serviceReminderIntervalKm)
        assertEquals(12, restored.serviceReminderIntervalMonths)
    }
}
