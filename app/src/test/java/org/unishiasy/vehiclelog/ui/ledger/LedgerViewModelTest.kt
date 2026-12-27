package org.unishiasy.vehiclelog.ui.ledger

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.InvalidationTracker
import androidx.room.Room
import java.math.BigInteger
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.local.BackupDao
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.LedgerDao
import org.unishiasy.vehiclelog.data.local.OdometerDao
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderDao
import org.unishiasy.vehiclelog.data.local.VehicleDao
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerViewModelTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val fixedInstant: Instant = Instant.parse("2026-04-10T08:00:00Z")
    private val fixedClock: Clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val todayTehran: LocalDate = JalaliDates.captureDefaultDate(fixedClock)

    private lateinit var database: VehicleDatabase
    private lateinit var ledgerRepo: LedgerRepository
    private val viewModelStore = ViewModelStore()
    private val dispatchCounter = AtomicInteger(0)
    private val workerCounter = AtomicInteger(0)
    private val executedThreads = CopyOnWriteArrayList<String>()
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "ledger-stats-worker-${workerCounter.incrementAndGet()}")
    }
    private val baseWorkerDispatcher = executor.asCoroutineDispatcher()
    private lateinit var computeDispatcher: CoroutineDispatcher

    private val vehicleA = VehicleEntity(id = "veh-a", kind = "car", displayLabel = "پژو ۲۰۷")
    private val vehicleB = VehicleEntity(id = "veh-b", kind = "car", displayLabel = "سمند سورن")

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        ledgerRepo = LedgerRepository(database)
        computeDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatchCounter.incrementAndGet()
                baseWorkerDispatcher.dispatch(context) {
                    executedThreads.add(Thread.currentThread().name)
                    block.run()
                }
            }
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        executor.shutdownNow()
        if (::database.isInitialized) {
            database.close()
        }
        Dispatchers.resetMain()
    }

    private fun createVm(
        key: String = "vm-${UUID.randomUUID()}",
        repo: LedgerRepository = ledgerRepo,
        clock: Clock = fixedClock,
        savedStateHandle: SavedStateHandle? = null,
        dispatcher: CoroutineDispatcher = computeDispatcher,
    ): LedgerViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LedgerViewModel(
                    repository = repo,
                    clock = clock,
                    savedStateHandle = savedStateHandle,
                    computeDispatcher = dispatcher,
                ) as T
        }
        return ViewModelProvider(viewModelStore, factory)[key, LedgerViewModel::class.java]
    }

    @Test
    fun dashboardStatisticsDispatchOffMainThreadAndComputeAllTabs() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        val d1 = todayTehran.minusDays(5).toString()
        val d2 = todayTehran.minusDays(2).toString()
        val d3 = todayTehran.toString()

        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                EntryInput(vehicleA.id, "fuel", d1, 1_200_000L, "40", isFullTank = true, fuelUnitPriceRialsPerLiter = 30_000L),
                kilometers = 10_000L,
            ),
        )
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                2_000L,
                EntryInput(vehicleA.id, "fuel", d2, 1_500_000L, "30", isFullTank = true, fuelUnitPriceRialsPerLiter = 50_000L),
                kilometers = 10_500L,
            ),
        )
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleA.id, d3, 11_000L)),
        )

        val mainThreadName = Thread.currentThread().name
        val vm = createVm()
        vm.openDashboardForVehicle(vehicleA)

        val loaded = withTimeout(5_000) {
            vm.state.first { it.dashboard?.statistics != null && it.dashboard.report != null }
        }
        val stats = checkNotNull(loaded.dashboard?.statistics)
        assertTrue("Expected dispatch on computeDispatcher", dispatchCounter.get() >= 1)
        assertTrue(
            "Expected execution on ledger-stats-worker thread, got $executedThreads",
            executedThreads.any { it.startsWith("ledger-stats-worker-") && it != mainThreadName },
        )
        assertNotEquals(mainThreadName, executedThreads.last())

        // Verify Fill-ups, Costs (Toman/km), Distance, and Charts
        assertEquals(2, stats.fillUpStats.allTime.count)
        assertEquals(70.0, stats.fillUpStats.allTime.totalLiters, 0.01)
        assertEquals(6.0, stats.fillUpStats.averageConsumptionL100Km ?: -1.0, 0.01)
        assertEquals(30_000L, stats.fillUpStats.minUnitPriceRialsPerLiter)
        assertEquals(50_000L, stats.fillUpStats.maxUnitPriceRialsPerLiter)

        assertEquals(BigInteger.valueOf(2_700_000L), stats.costStats.totalRials)
        assertEquals(270.0, stats.costStats.averageCostPerKmToman ?: -1.0, 0.01)

        assertEquals(1_000L, stats.distanceStats.totalTrackedDistanceKm)
        assertEquals(11_000L, stats.distanceStats.latestOdometerKm)
        assertEquals(1, stats.chartData(StatisticsTimeframe.ALL_TIME).consumptionPoints.size)
        assertEquals(2, stats.chartData(StatisticsTimeframe.ALL_TIME).fuelPricePoints.size)
    }

    @Test
    fun emptyLedgerAndSingleEntryEmitNonNullZeroStatisticsWithoutHanging() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        val vm = createVm()
        vm.openDashboardForVehicle(vehicleA)

        val emptyState = withTimeout(5_000) {
            vm.state.first { it.dashboard?.statistics != null && it.dashboard.report != null }
        }
        val emptyStats = checkNotNull(emptyState.dashboard?.statistics)
        assertEquals(0, emptyStats.fillUpStats.allTime.count)
        assertEquals(BigInteger.ZERO, emptyStats.costStats.totalRials)
        assertNull(emptyStats.costStats.averageCostPerKmToman)
        assertNull(emptyStats.distanceStats.totalTrackedDistanceKm)
        assertNull(emptyStats.distanceStats.latestOdometerKm)
        assertTrue(emptyStats.chartData(StatisticsTimeframe.ALL_TIME).consumptionPoints.isEmpty())

        // Add single unpriced repair entry -> still valid non-null statistics
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(UUID.randomUUID(), 1_000L, EntryInput(vehicleA.id, "repair", todayTehran.toString(), null), kilometers = 15_000L),
        )
        val singleState = withTimeout(5_000) {
            vm.state.first {
                val stats = it.dashboard?.statistics
                stats?.distanceStats?.latestOdometerKm == 15_000L && stats.costStats.unpricedEntryCount == 1
            }
        }
        val singleStats = checkNotNull(singleState.dashboard?.statistics)
        assertNull(singleStats.distanceStats.totalTrackedDistanceKm)
        assertNull(singleStats.costStats.averageCostPerKmToman)
        assertEquals(1, singleStats.costStats.unpricedEntryCount)
    }

    @Test
    fun timeframeAndTabSwitchingIsO1WithoutReRunningComputeDispatcher() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", todayTehran.minusDays(2).toString(), 1_200_000L, "40", isFullTank = true),
            kilometers = 10_000L,
        )
        val vm = createVm()
        vm.openDashboardForVehicle(vehicleA, initialTab = DashboardTab.CHARTS)

        withTimeout(5_000) { vm.state.first { it.dashboard?.statistics != null } }
        assertEquals(DashboardTab.CHARTS, vm.state.value.dashboard?.selectedTab)
        val dispatchesBefore = dispatchCounter.get()

        vm.selectDashboardTimeframe(StatisticsTimeframe.THIS_YEAR)
        vm.selectDashboardTab(DashboardTab.COSTS)
        vm.selectDashboardTimeframe(StatisticsTimeframe.LAST_6_MONTHS)
        vm.selectDashboardTab(DashboardTab.CHARTS)
        delay(80)

        assertEquals(dispatchesBefore, dispatchCounter.get())
        assertEquals(StatisticsTimeframe.LAST_6_MONTHS, vm.state.value.dashboard?.selectedTimeframe)
        assertEquals(StatisticsTimeframe.LAST_6_MONTHS, vm.state.value.dashboard?.activeCharts?.timeframe)
        assertTrue(vm.state.value.returnToHome)
    }

    @Test
    fun openDashboardFromHistoryPreservesReturnToHomeFalseAndInitialTab() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        val vm = createVm()
        vm.openVehicle(vehicleA)
        vm.openDashboard(initialTab = DashboardTab.DISTANCE)

        val opened = withTimeout(5_000) { vm.state.first { it.dashboard?.statistics != null } }
        assertFalse(opened.returnToHome)
        assertEquals(DashboardTab.DISTANCE, opened.dashboard?.selectedTab)

        vm.back()
        assertNull(vm.state.value.dashboard)
        assertEquals(vehicleA.id, vm.state.value.vehicle?.id)
    }

    @Test
    fun closingDashboardCancelsOrDiscardsStaleInFlightCalculation() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", todayTehran.toString(), 1_500_000L, "30"),
        )

        val calcStarted = CountDownLatch(1)
        val releaseCalc = CountDownLatch(1)
        val gatedDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                baseWorkerDispatcher.dispatch(context) {
                    calcStarted.countDown()
                    releaseCalc.await(5, TimeUnit.SECONDS)
                    block.run()
                }
            }
        }

        val vm = createVm(dispatcher = gatedDispatcher)
        vm.openDashboardForVehicle(vehicleA)
        assertTrue("Dashboard calculation did not start", calcStarted.await(5, TimeUnit.SECONDS))

        // Close dashboard while calculation is blocked
        vm.back()
        assertNull(vm.state.value.vehicle)
        assertNull(vm.state.value.dashboard)

        releaseCalc.countDown()
        delay(100)

        assertNull(vm.state.value.vehicle)
        assertNull(vm.state.value.dashboard)
    }

    @Test
    fun readingsFailureIsIsolatedWhileHistoryFailureSetsFailedAndRecoversOnRetry() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", todayTehran.toString(), 1_500_000L, "30", fuelUnitPriceRialsPerLiter = 50_000L),
            kilometers = 10_000L,
        )

        val failReadings = AtomicBoolean(true)
        val failHistory = AtomicBoolean(false)
        val faultyDb = object : VehicleDatabase() {
            private val wrappedLedger = object : LedgerDao by database.ledgerDao() {
                override fun observeHistoryForVehicle(vehicleId: String): Flow<List<HistoryEntry>> =
                    if (failHistory.get()) {
                        flow { throw SQLiteException("Simulated history read error") }
                    } else {
                        database.ledgerDao().observeHistoryForVehicle(vehicleId)
                    }
            }
            private val wrappedOdometer = object : OdometerDao by database.odometerDao() {
                override fun observeAllForVehicle(vehicleId: String): Flow<List<OdometerReadingEntity>> =
                    if (failReadings.get()) {
                        flow { throw SQLiteException("Simulated readings read error") }
                    } else {
                        database.odometerDao().observeAllForVehicle(vehicleId)
                    }
            }

            override fun vehicleDao(): VehicleDao = database.vehicleDao()
            override fun ledgerDao(): LedgerDao = wrappedLedger
            override fun odometerDao(): OdometerDao = wrappedOdometer
            override fun reminderDao(): ReminderDao = database.reminderDao()
            override fun backupDao(): BackupDao = database.backupDao()
            override fun entryTemplateDao(): org.unishiasy.vehiclelog.data.local.EntryTemplateDao = database.entryTemplateDao()
            override fun tripDao(): org.unishiasy.vehiclelog.data.local.TripDao = database.tripDao()
            override fun clearAllTables() = database.clearAllTables()
            override fun createInvalidationTracker(): InvalidationTracker =
                InvalidationTracker(this, emptyMap(), emptyMap(), "vehicles", "entries", "odometer_readings", "reminders")
        }

        val vm = createVm(repo = LedgerRepository(faultyDb))
        vm.openDashboardForVehicle(vehicleA)

        // Readings failure must still allow Fill-ups & Costs stats to load
        val partialState = withTimeout(5_000) {
            vm.state.first { it.dashboard?.statistics != null && it.dashboard.report != null }
        }
        assertFalse(partialState.dashboard?.failed == true)
        assertEquals(1, partialState.dashboard?.statistics?.fillUpStats?.allTime?.count)
        assertNull(partialState.dashboard?.statistics?.distanceStats?.latestOdometerKm)

        // Now fail history -> dashboard clears stale data & marks failed = true
        failHistory.set(true)
        vm.back()
        vm.openDashboardForVehicle(vehicleA)
        val failedState = withTimeout(5_000) {
            vm.state.first { it.dashboard?.failed == true }
        }
        assertNull(failedState.dashboard?.report)
        assertNull(failedState.dashboard?.statistics)

        // Recover both streams -> retryDashboard recovers cleanly
        failReadings.set(false)
        failHistory.set(false)
        vm.retryDashboard()
        val recovered = withTimeout(5_000) {
            vm.state.first { it.dashboard?.statistics?.distanceStats?.latestOdometerKm == 10_000L }
        }
        assertFalse(recovered.dashboard?.failed == true)
        assertEquals(10_000L, recovered.dashboard?.statistics?.distanceStats?.latestOdometerKm)
    }

    @Test
    fun saveHonorsReturnToHomeOptionAWhilePreservingHistoryAndConflictBehavior() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleA.id, todayTehran.minusDays(3).toString(), 50_000L))

        // 1. Home Quick-Add (returnToHome = true) with MileageConflict stays on draft & keeps returnToHome = true
        val quickVm = createVm(key = "quick")
        quickVm.openQuickAdd(vehicleA, EntryCategory.Fuel)
        assertTrue(quickVm.state.value.returnToHome)
        quickVm.changeField(EntryField.Date, JalaliDates.formatJalaliInput(todayTehran.toString())!!)
        quickVm.changeField(EntryField.Volume, "30")
        quickVm.selectFuelPrice(FuelPrice.Custom)
        quickVm.changeField(EntryField.UnitPrice, "3000")
        quickVm.changeField(EntryField.Mileage, "49000") // lower than 50,000 -> MileageConflict
        quickVm.save()

        val conflictState = withTimeout(5_000) {
            quickVm.state.first { it.result == EntrySaveResult.MileageConflict }
        }
        assertNotNull(conflictState.draft)
        assertTrue(conflictState.returnToHome)

        // Fix mileage -> save returns directly to Home (LedgerUiState())
        quickVm.changeField(EntryField.Mileage, "51000")
        quickVm.save()
        val afterQuickSave = withTimeout(5_000) {
            quickVm.state.first { it.vehicle == null && it.draft == null }
        }
        assertEquals(LedgerUiState(), afterQuickSave)
        assertEquals(1, ledgerRepo.observeHistoryForVehicle(vehicleA.id).first().size)

        // 2. History Add (returnToHome = false) stays on HistoryView with EntrySaveResult.Saved
        val historyVm = createVm(key = "history")
        historyVm.openVehicle(vehicleA)
        historyVm.newEntry()
        assertFalse(historyVm.state.value.returnToHome)
        historyVm.changeCategory(EntryCategory.Wash)
        historyVm.changeField(EntryField.Amount, "100000")
        historyVm.changeField(EntryField.Date, JalaliDates.formatJalaliInput(todayTehran.toString())!!)
        historyVm.save()

        val afterHistorySave = withTimeout(5_000) {
            historyVm.state.first { !it.saving && it.draft == null && it.result == EntrySaveResult.Saved }
        }
        assertEquals(vehicleA.id, afterHistorySave.vehicle?.id)
        assertFalse(afterHistorySave.returnToHome)
        assertEquals(EntrySaveResult.Saved, afterHistorySave.result)
    }

    @Test
    fun toolsNavigationOpenAndBackManageReportsExportAndTripCalculator() {
        val vm = createVm()
        vm.openTools()
        assertTrue(vm.state.value.toolsOpen)
        assertFalse(vm.state.value.reportsExportOpen)
        assertFalse(vm.state.value.tripCalculatorOpen)

        vm.openReportsExport()
        assertTrue(vm.state.value.toolsOpen)
        assertTrue(vm.state.value.reportsExportOpen)
        assertFalse(vm.state.value.tripCalculatorOpen)

        vm.back()
        assertTrue(vm.state.value.toolsOpen)
        assertFalse(vm.state.value.reportsExportOpen)

        vm.openTripCalculator()
        assertTrue(vm.state.value.tripCalculatorOpen)
        vm.back()
        assertFalse(vm.state.value.tripCalculatorOpen)
        assertTrue(vm.state.value.toolsOpen)

        vm.back()
        assertFalse(vm.state.value.toolsOpen)
    }

    @Test
    fun quickAddServiceReminderCreatesStrictXorReminderAtomicallyAndHandlesFallbackAndRollback() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        val callbackCount = AtomicInteger(0)
        val callbackRepo = LedgerRepository(database, onPolicyReminderChanged = { callbackCount.incrementAndGet() })

        // 1. Oil change with mileage + toggle ON + returnToHome = true -> atomic mileage reminder + Home reset
        val quickVm = createVm(key = "svc-km", repo = callbackRepo)
        quickVm.openQuickAdd(vehicleA, EntryCategory.OilChange)
        quickVm.changeField(EntryField.Date, JalaliDates.formatJalaliInput(todayTehran.minusDays(1).toString())!!)
        quickVm.changeField(EntryField.Amount, "850000")
        quickVm.changeField(EntryField.Mileage, "41000")
        quickVm.changeServiceReminder(true)
        quickVm.save()
        val afterKmSave = withTimeout(5_000) { quickVm.state.first { it.vehicle == null && it.draft == null } }
        assertEquals(LedgerUiState(), afterKmSave)

        val remindersAfterKm = database.reminderDao().observeForVehicle(vehicleA.id).first()
        assertEquals(1, remindersAfterKm.size)
        assertNull(remindersAfterKm.single().dueOn)
        assertEquals(46_000L, remindersAfterKm.single().dueKilometers)
        assertEquals(1, callbackCount.get())

        // 2. Repair without mileage + toggle ON -> date fallback + schedules notification reconciliation
        val repairVm = createVm(key = "svc-date", repo = callbackRepo)
        repairVm.openQuickAdd(vehicleA, EntryCategory.Repair)
        repairVm.changeField(EntryField.Amount, "500000")
        repairVm.toggleMileageRemoval()
        repairVm.changeServiceReminder(true)
        repairVm.save()
        withTimeout(5_000) { repairVm.state.first { it.vehicle == null && it.draft == null } }
        val remindersAfterDate = database.reminderDao().observeForVehicle(vehicleA.id).first()
        assertEquals(2, remindersAfterDate.size)
        val dateReminder = remindersAfterDate.single { it.dueOn != null }
        assertNull(dateReminder.dueKilometers)
        assertEquals(2, callbackCount.get())

        // 3. Toggle ON then switch category to fuel -> creates zero reminders
        val fuelVm = createVm(key = "svc-fuel", repo = callbackRepo)
        fuelVm.openQuickAdd(vehicleA, EntryCategory.Parts)
        fuelVm.changeServiceReminder(true)
        fuelVm.changeCategory(EntryCategory.Fuel)
        fuelVm.changeField(EntryField.Amount, "200000")
        fuelVm.save()
        withTimeout(5_000) { fuelVm.state.first { it.vehicle == null && it.draft == null } }
        assertEquals(2, database.reminderDao().observeForVehicle(vehicleA.id).first().size)

        // 4. MileageConflict keeps toggle ON and saveWithoutMileage() succeeds with date fallback
        val conflictVm = createVm(key = "svc-conflict", repo = callbackRepo)
        conflictVm.openQuickAdd(vehicleA, EntryCategory.OilChange)
        conflictVm.changeField(EntryField.Date, JalaliDates.formatJalaliInput(todayTehran.toString())!!)
        conflictVm.changeField(EntryField.Amount, "900000")
        conflictVm.changeField(EntryField.Mileage, "40000") // lower than 41,000 -> MileageConflict
        conflictVm.changeServiceReminder(true)
        conflictVm.changeServiceReminderThreshold(ReminderThreshold.Mileage)
        conflictVm.save()
        val conflictState = withTimeout(5_000) { conflictVm.state.first { it.result == EntrySaveResult.MileageConflict } }
        assertTrue(conflictState.draft?.createServiceReminder == true)

        conflictVm.saveWithoutMileage()
        withTimeout(5_000) { conflictVm.state.first { it.vehicle == null && it.draft == null } }
        assertEquals(3, database.reminderDao().observeForVehicle(vehicleA.id).first().size)

        // 5. Idempotent retry of LedgerRepository.create does not duplicate reminders
        val entryId = UUID.randomUUID()
        val serviceId = UUID.randomUUID()
        val svcInput = EntryInput(vehicleA.id, "parts", todayTehran.toString(), 300_000L)
        val remInput = ReminderInput("بازبینی قطعات بعدی", dueOn = todayTehran.plusMonths(6).toString())
        assertEquals(EntrySaveResult.Saved, callbackRepo.create(entryId, 5_000L, svcInput, serviceReminder = remInput, serviceReminderId = serviceId))
        assertEquals(EntrySaveResult.Saved, callbackRepo.create(entryId, 5_000L, svcInput, serviceReminder = remInput, serviceReminderId = serviceId))
        assertEquals(4, database.reminderDao().observeForVehicle(vehicleA.id).first().size)

        // 6. Constraint failure on invalid reminder (neither dueOn nor dueKilometers) does not orphan entry
        val badId = UUID.randomUUID()
        val entriesBeforeFail = ledgerRepo.observeHistoryForVehicle(vehicleA.id).first().size
        val badResult = callbackRepo.create(
            badId,
            6_000L,
            EntryInput(vehicleA.id, "repair", todayTehran.toString(), 400_000L),
            kilometers = 42_000L,
            serviceReminder = ReminderInput("نامعتبر", dueOn = null, dueKilometers = null),
        )
        assertEquals(EntrySaveResult.ConstraintViolation, badResult)
        assertEquals(entriesBeforeFail, ledgerRepo.observeHistoryForVehicle(vehicleA.id).first().size)
    }
}
