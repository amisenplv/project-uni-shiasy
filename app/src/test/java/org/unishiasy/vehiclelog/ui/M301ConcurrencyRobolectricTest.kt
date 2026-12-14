package org.unishiasy.vehiclelog.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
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
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.ledger.EntryField
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class M301ConcurrencyRobolectricTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
    private val vehicleA = VehicleEntity("m301-v-a", "car", "دنا پلاس", productionYear = 1401, productionYearCalendar = "solar_hijri")
    private val vehicleB = VehicleEntity("m301-v-b", "car", "پژو ۲۰۷", productionYear = 1402, productionYearCalendar = "solar_hijri")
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

    @Test
    fun delayedOdometerSaveOnVehicleADoesNotDiscardVehicleBDraftOrEmitWrongVehicleFeedback() = runBlocking {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)

        val writeStarted = CompletableDeferred<Unit>()
        val writeGate = CompletableDeferred<Unit>()
        val writeCount = AtomicInteger(0)
        val ledgerRepo = LedgerRepository(
            database = database,
            gateWrite = {
                writeCount.incrementAndGet()
                writeStarted.complete(Unit)
                writeGate.await()
            },
        )
        val homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(database.vehicleDao()),
            ledgerRepository = ledgerRepo,
            initialSelectedVehicleId = vehicleA.id,
            clock = clock,
        )

        withTimeout(5_000) {
            homeVm.state.first { it.selectedVehicle?.id == vehicleA.id && it.vehicles?.size == 2 }
        }

        // Start a standalone odometer save on vehicle A and pause it in-flight.
        homeVm.openOdometerSheet()
        homeVm.changeOdometerKilometers("۱۲۰۰۰")
        homeVm.saveStandaloneOdometer()
        withTimeout(5_000) { writeStarted.await() }
        assertTrue(homeVm.state.value.odometerDraft?.saving == true)

        // Switch to vehicle B and open B's active odometer draft before A's write finishes.
        homeVm.selectVehicle(vehicleB.id)
        assertEquals(vehicleB.id, homeVm.state.value.selectedVehicle?.id)
        assertNull(homeVm.state.value.odometerDraft)

        homeVm.openOdometerSheet()
        homeVm.changeOdometerKilometers("۴۵۰۰۰")
        val draftBId = checkNotNull(homeVm.state.value.odometerDraft).id

        // Let vehicle A's write complete.
        writeGate.complete(Unit)
        val readingsA = withTimeout(5_000) {
            ledgerRepo.observeStandaloneReadings(vehicleA.id).first { it.isNotEmpty() }
        }

        val stateAfter = homeVm.state.value
        assertEquals(1, writeCount.get())
        assertEquals(1, readingsA.size)
        assertEquals(12_000L, readingsA.single().kilometers)
        assertEquals(vehicleB.id, stateAfter.selectedVehicle?.id)
        assertNull(stateAfter.odometerFeedbackRes)
        val draftB = checkNotNull(stateAfter.odometerDraft)
        assertEquals(draftBId, draftB.id)
        assertEquals(vehicleB.id, draftB.vehicleId)
        assertEquals("۴۵۰۰۰", draftB.kilometers)
        assertFalse(draftB.saving)
        assertNull(draftB.kmError)
        assertNull(draftB.error)
    }

    @Test
    fun delayedOdometerConflictOnVehicleADoesNotMutateVehicleBDraft() = runBlocking {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)

        val seedRepo = LedgerRepository(database)
        assertEquals(
            EntrySaveResult.Saved,
            seedRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleA.id, "2026-03-20", 50_000L)),
        )

        val writeStarted = CompletableDeferred<Unit>()
        val writeGate = CompletableDeferred<Unit>()
        val ledgerRepo = LedgerRepository(
            database = database,
            gateWrite = {
                writeStarted.complete(Unit)
                writeGate.await()
            },
        )
        val homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(database.vehicleDao()),
            ledgerRepository = ledgerRepo,
            initialSelectedVehicleId = vehicleA.id,
            clock = clock,
        )

        withTimeout(5_000) {
            homeVm.state.first { it.selectedVehicle?.id == vehicleA.id && it.vehicles?.size == 2 }
        }

        // Save a conflicting lower mileage (10,000 < 50,000) on vehicle A.
        homeVm.openOdometerSheet()
        homeVm.changeOdometerKilometers("۱۰۰۰۰")
        homeVm.saveStandaloneOdometer()
        withTimeout(5_000) { writeStarted.await() }

        // Switch to vehicle B and open B's draft.
        homeVm.selectVehicle(vehicleB.id)
        homeVm.openOdometerSheet()
        homeVm.changeOdometerKilometers("۴۵۰۰۰")
        val draftBId = checkNotNull(homeVm.state.value.odometerDraft).id

        // Release A's failing/conflicting write and allow completion to propagate.
        writeGate.complete(Unit)
        withTimeout(5_000) {
            homeVm.state.first { it.selectedVehicle?.id == vehicleB.id && it.odometerDraft?.id == draftBId }
        }
        // Yield briefly on Main via another state read/dispatch to ensure A's coroutine resumed.
        kotlinx.coroutines.yield()

        val draftB = checkNotNull(homeVm.state.value.odometerDraft)
        assertEquals(draftBId, draftB.id)
        assertEquals(vehicleB.id, draftB.vehicleId)
        assertEquals("۴۵۰۰۰", draftB.kilometers)
        assertFalse(draftB.saving)
        assertNull(draftB.kmError)
        assertNull(draftB.dateError)
        assertNull(draftB.error)
        assertNull(homeVm.state.value.odometerFeedbackRes)
    }

    @Test
    fun delayedOdometerDeleteOnVehicleADoesNotMutateVehicleBDraftOrEmitWrongVehicleFeedback() = runBlocking {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)

        val readingId = UUID.randomUUID()
        val seedRepo = LedgerRepository(database)
        assertEquals(
            EntrySaveResult.Saved,
            seedRepo.createStandaloneReading(readingId, OdometerInput(vehicleA.id, "2026-03-21", 25_000L)),
        )
        val readingA = checkNotNull(seedRepo.findReadingById(readingId))

        val deleteStarted = CompletableDeferred<Unit>()
        val deleteGate = CompletableDeferred<Unit>()
        val ledgerRepo = LedgerRepository(
            database = database,
            gateWrite = {
                deleteStarted.complete(Unit)
                deleteGate.await()
            },
        )
        val homeVm = HomeViewModel(
            vehicleRepository = VehicleRepository(database.vehicleDao()),
            ledgerRepository = ledgerRepo,
            initialSelectedVehicleId = vehicleA.id,
            clock = clock,
        )

        withTimeout(5_000) {
            homeVm.state.first { it.selectedVehicle?.id == vehicleA.id && it.vehicles?.size == 2 }
        }

        homeVm.editStandaloneReading(readingA)
        homeVm.requestDeleteStandaloneReading(readingA.id)
        homeVm.confirmDeleteStandaloneReading()
        withTimeout(5_000) { deleteStarted.await() }

        // Switch to vehicle B and open B's draft before A's delete completes.
        homeVm.selectVehicle(vehicleB.id)
        homeVm.openOdometerSheet()
        homeVm.changeOdometerKilometers("۳۰۰۰۰")
        val draftBId = checkNotNull(homeVm.state.value.odometerDraft).id

        deleteGate.complete(Unit)
        withTimeout(5_000) {
            ledgerRepo.observeStandaloneReadings(vehicleA.id).first { it.isEmpty() }
        }

        val stateAfter = homeVm.state.value
        assertNull(stateAfter.odometerFeedbackRes)
        val draftB = checkNotNull(stateAfter.odometerDraft)
        assertEquals(draftBId, draftB.id)
        assertEquals(vehicleB.id, draftB.vehicleId)
        assertEquals("۳۰۰۰۰", draftB.kilometers)
        assertFalse(draftB.saving)
        assertNull(draftB.error)
    }

    @Test
    fun supportedLedgerNavigationBlocksCompetingEditorsAndSavesOnSameEntry() = runBlocking {
        database.vehicleDao().insert(vehicleA)
        val entryId = UUID.randomUUID()
        val seedRepo = LedgerRepository(database)
        assertEquals(
            EntrySaveResult.Saved,
            seedRepo.create(entryId, 1_774_087_200_000L, EntryInput(vehicleA.id, "repair", "2026-03-21", 1_000_000L)),
        )

        val updateStarted = CompletableDeferred<Unit>()
        val updateGate = CompletableDeferred<Unit>()
        val updateCount = AtomicInteger(0)
        val gatedRepo = LedgerRepository(
            database = database,
            gateWrite = {
                updateCount.incrementAndGet()
                updateStarted.complete(Unit)
                updateGate.await()
            },
        )

        val ledgerVm = LedgerViewModel(gatedRepo, clock, SavedStateHandle())
        ledgerVm.openVehicle(vehicleA)
        withTimeout(5_000) { ledgerVm.state.first { !it.entries.isNullOrEmpty() } }

        // Supported navigation: History -> EntryDetailSheet -> Edit -> EntryFormScreen.
        ledgerVm.inspectEntry(entryId.toString())
        assertEquals(entryId.toString(), ledgerVm.state.value.inspectingEntryId)
        ledgerVm.editFromDetail(entryId.toString())
        val openedDraft = withTimeout(5_000) { ledgerVm.state.first { it.draft != null } }.draft!!
        assertEquals(entryId, openedDraft.id)
        assertTrue(openedDraft.editing)

        // Edit amount and start saving (250,000 toman = 2,500,000 rials).
        ledgerVm.changeField(EntryField.Amount, "۲۵۰۰۰۰")
        ledgerVm.save()
        withTimeout(5_000) { updateStarted.await() }
        assertTrue(ledgerVm.state.value.saving)

        // Attempt competing editor / navigation / save / delete actions while save is in flight.
        ledgerVm.save()
        ledgerVm.editEntry(entryId.toString())
        ledgerVm.newEntry()
        ledgerVm.openQuickAdd(vehicleA)
        ledgerVm.inspectEntry(entryId.toString())
        ledgerVm.requestDelete(entryId.toString())
        ledgerVm.back()

        // All competing actions must be ignored while saving is in flight.
        val duringSave = ledgerVm.state.value
        assertEquals(1, updateCount.get())
        assertTrue(duringSave.saving)
        assertFalse(duringSave.openingEntry)
        assertNull(duringSave.inspectingEntryId)
        assertNull(duringSave.entryPendingDeletion)
        assertEquals(openedDraft.id, duringSave.draft?.id)
        assertEquals("۲۵۰۰۰۰", duringSave.draft?.amount)

        // Complete the single in-flight update and verify the persisted entry on reopen.
        updateGate.complete(Unit)
        withTimeout(5_000) { ledgerVm.state.first { !it.saving && it.draft == null } }

        assertEquals(EntrySaveResult.Saved, ledgerVm.state.value.result)
        assertEquals(1, updateCount.get())
        val persisted = checkNotNull(seedRepo.findById(entryId))
        assertEquals(2_500_000L, persisted.amountRials)

        // Reopen edited record via supported navigation.
        ledgerVm.editEntry(entryId.toString())
        val reopened = withTimeout(5_000) { ledgerVm.state.first { it.draft != null } }.draft!!
        assertEquals(entryId, reopened.id)
        assertEquals(Money.formatTomanInput(2_500_000L), reopened.amount)
    }
}
