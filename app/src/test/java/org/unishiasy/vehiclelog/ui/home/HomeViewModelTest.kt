package org.unishiasy.vehiclelog.ui.home

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.InvalidationTracker
import androidx.room.Room
import java.math.BigInteger
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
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
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.local.BackupDao
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.LedgerDao
import org.unishiasy.vehiclelog.data.local.OdometerDao
import org.unishiasy.vehiclelog.data.local.ReminderDao
import org.unishiasy.vehiclelog.data.local.VehicleDao
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeViewModelTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val tehranZone: ZoneId = ZoneId.of("Asia/Tehran")
    private val fixedInstant: Instant = Instant.parse("2026-04-10T08:00:00Z")
    private val fixedClock: Clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val todayTehran: LocalDate = JalaliDates.captureDefaultDate(fixedClock)

    private lateinit var database: VehicleDatabase
    private lateinit var vehicleRepo: VehicleRepository
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var vmScope: CoroutineScope
    private val dispatchCounter = AtomicInteger(0)
    private val workerCounter = AtomicInteger(0)
    private val executedThreads = CopyOnWriteArrayList<String>()
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "home-stats-worker-${workerCounter.incrementAndGet()}")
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
            .build()
        vehicleRepo = VehicleRepository(database.vehicleDao())
        ledgerRepo = LedgerRepository(database)
        reminderRepo = ReminderRepository(database, ledgerRepo, clock = fixedClock)
        vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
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
        vmScope.cancel()
        executor.shutdownNow()
        if (::database.isInitialized) {
            database.close()
        }
        Dispatchers.resetMain()
    }

    private fun buildVm(
        clock: Clock = fixedClock,
        ledger: LedgerRepository = ledgerRepo,
        reminders: ReminderRepository? = reminderRepo,
        dispatcher: CoroutineDispatcher = computeDispatcher,
        initialVehicleId: String? = null,
        reminderThresholds: StateFlow<ReminderThresholds> = MutableStateFlow(ReminderThresholds()),
    ): HomeViewModel = HomeViewModel(
        vehicleRepository = vehicleRepo,
        ledgerRepository = ledger,
        coroutineScope = vmScope,
        initialSelectedVehicleId = initialVehicleId,
        clock = clock,
        reminderRepository = reminders,
        computeDispatcher = dispatcher,
        reminderThresholds = reminderThresholds,
    )

    @Test
    fun recentHistoryExpandsToFiveEntriesAndPreservesAllHistory() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        repeat(7) { index ->
            assertEquals(
                EntrySaveResult.Saved,
                ledgerRepo.create(
                    UUID.randomUUID(),
                    1_000L + index,
                    EntryInput(
                        vehicleId = vehicleA.id,
                        category = "wash",
                        occurredOn = todayTehran.minusDays((6 - index).toLong()).toString(),
                        amountRials = 100_000L * (index + 1),
                    ),
                ),
            )
        }

        val vm = buildVm()
        val loaded = withTimeout(5_000) {
            vm.state.first { it.allHistory?.size == 7 }
        }
        assertEquals(5, loaded.recentHistory?.size)
        assertEquals(7, loaded.allHistory?.size)
        assertEquals(loaded.allHistory?.take(5), loaded.recentHistory)
    }

    @Test
    fun statisticsCalculationDispatchesOffMainThreadOnComputeDispatcher() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        assertEquals(
            EntrySaveResult.Saved,
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L,
                EntryInput(
                    vehicleId = vehicleA.id,
                    category = "fuel",
                    occurredOn = todayTehran.minusDays(2).toString(),
                    amountRials = 1_200_000L,
                    fuelVolumeLiters = "40",
                    isFullTank = true,
                ),
                kilometers = 10_000L,
            ),
        )
        val mainThreadName = Thread.currentThread().name
        val vm = buildVm()
        withTimeout(5_000) {
            vm.state.first { it.fuelSummary != null && it.historyState is HomeSectionState.Loaded }
        }

        assertTrue("Expected >= 1 dispatch on computeDispatcher", dispatchCounter.get() >= 1)
        assertTrue(
            "Expected execution on home-stats-worker thread, got $executedThreads",
            executedThreads.any { it.startsWith("home-stats-worker-") && it != mainThreadName },
        )
        assertNotEquals(mainThreadName, executedThreads.last())
    }

    @Test
    fun fuelSummaryComputesAverageLatestComparisonUnitPriceAndRelativeDate() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        val d1 = todayTehran.minusDays(5).toString()
        val d2 = todayTehran.minusDays(3).toString()
        val d3 = todayTehran.minusDays(1).toString()

        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", d1, amountRials = 1_200_000L, fuelVolumeLiters = "40", isFullTank = true),
            kilometers = 20_000L,
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            2_000L,
            EntryInput(vehicleA.id, "fuel", d2, amountRials = 1_200_000L, fuelVolumeLiters = "40", isFullTank = true),
            kilometers = 20_500L,
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            3_000L,
            EntryInput(
                vehicleA.id,
                "fuel",
                d3,
                amountRials = 1_500_000L,
                fuelVolumeLiters = "30",
                isFullTank = true,
                fuelUnitPriceRialsPerLiter = 50_000L,
            ),
            kilometers = 21_000L,
        )

        val vm = buildVm()
        val s1 = withTimeout(5_000) {
            vm.state.first { it.allHistory?.size == 3 && it.fuelSummary != null }
        }
        val summary1 = checkNotNull(s1.fuelSummary)
        assertEquals(7.0, summary1.averageConsumptionL100Km ?: -1.0, 0.01)
        assertEquals(6.0, summary1.latestConsumptionL100Km ?: -1.0, 0.01)
        assertEquals(-1.0, summary1.deltaFromAverageL100Km ?: 0.0, 0.01)
        assertEquals(50_000L, summary1.latestUnitPriceRialsPerLiter)
        assertEquals("دیروز", s1.latestFuelPriceRelativeDate)

        // Add today's fuel entry -> relative date updates to "امروز"
        ledgerRepo.create(
            UUID.randomUUID(),
            4_000L,
            EntryInput(
                vehicleA.id,
                "fuel",
                todayTehran.toString(),
                amountRials = 3_000_000L,
                fuelVolumeLiters = "30",
                isFullTank = true,
                fuelUnitPriceRialsPerLiter = 100_000L,
            ),
            kilometers = 21_500L,
        )
        val s2 = withTimeout(5_000) {
            vm.state.first { it.allHistory?.size == 4 && it.latestFuelPriceRelativeDate == "امروز" }
        }
        assertEquals(100_000L, s2.fuelSummary?.latestUnitPriceRialsPerLiter)
        assertEquals("امروز", s2.latestFuelPriceRelativeDate)
    }

    @Test
    fun monthlyComparisonSplitsCurrentAndPreviousJalaliMonthFuelVsOtherCosts() = runBlocking<Unit> {
        // Choose Farvardin 1405 (2026-03-25) so previous Jalali month is Esfand 1404 (year boundary!).
        val farvardinInstant = Instant.parse("2026-03-25T08:00:00Z")
        val farvardinClock = Clock.fixed(farvardinInstant, ZoneOffset.UTC)
        val farvardinDate = JalaliDates.captureDefaultDate(farvardinClock)
        val curMonth = checkNotNull(JalaliDates.monthOf(farvardinDate))
        val prevMonth = checkNotNull(JalaliDates.previousMonth(curMonth))
        assertEquals(JalaliMonth(1405, 1), curMonth)
        assertEquals(JalaliMonth(1404, 12), prevMonth)

        val curRange = checkNotNull(JalaliDates.monthRange(curMonth))
        val prevRange = checkNotNull(JalaliDates.monthRange(prevMonth))

        database.vehicleDao().insert(vehicleA)
        // Current month (1405/01): 150,000 Toman fuel + 350,000 Toman oil_change + 1 unpriced repair
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", curRange.startInclusive.toString(), amountRials = 1_500_000L, fuelVolumeLiters = "50"),
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            2_000L,
            EntryInput(vehicleA.id, "oil_change", curRange.startInclusive.plusDays(1).toString(), amountRials = 3_500_000L),
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            3_000L,
            EntryInput(vehicleA.id, "repair", curRange.startInclusive.plusDays(2).toString(), amountRials = null),
        )

        // Previous month (1404/12): 90,000 Toman fuel + 210,000 Toman wash
        ledgerRepo.create(
            UUID.randomUUID(),
            4_000L,
            EntryInput(vehicleA.id, "fuel", prevRange.startInclusive.plusDays(10).toString(), amountRials = 900_000L, fuelVolumeLiters = "30"),
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            5_000L,
            EntryInput(vehicleA.id, "wash", prevRange.startInclusive.plusDays(12).toString(), amountRials = 2_100_000L),
        )

        val vm = buildVm(clock = farvardinClock)
        val state = withTimeout(5_000) {
            vm.state.first { it.allHistory?.size == 5 && it.monthlyComparison != null }
        }
        val comparison = checkNotNull(state.monthlyComparison)
        val cur = checkNotNull(comparison.currentMonth)
        val prev = checkNotNull(comparison.previousMonth)

        assertEquals(curMonth, cur.month)
        assertEquals(BigInteger.valueOf(1_500_000L), cur.fuelRials)
        assertEquals(BigInteger.valueOf(3_500_000L), cur.otherRials)
        assertEquals(BigInteger.valueOf(5_000_000L), cur.totalRials)
        assertEquals(3, cur.entryCount)
        assertEquals(1, cur.unpricedEntryCount)

        assertEquals(prevMonth, prev.month)
        assertEquals(BigInteger.valueOf(900_000L), prev.fuelRials)
        assertEquals(BigInteger.valueOf(2_100_000L), prev.otherRials)
        assertEquals(BigInteger.valueOf(3_000_000L), prev.totalRials)
    }

    @Test
    fun sparklineStateTracksUpToTwelveIntervalsBaselineAndDeltaPercent() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        // 15 full-tank entries -> 14 intervals; sparkline must cap at last 12
        var km = 10_000L
        repeat(15) { i ->
            val liters = if (i == 14) "25" else "40"
            ledgerRepo.create(
                UUID.randomUUID(),
                1_000L + i,
                EntryInput(
                    vehicleId = vehicleA.id,
                    category = "fuel",
                    occurredOn = todayTehran.minusDays((20 - i).toLong()).toString(),
                    amountRials = 1_200_000L,
                    fuelVolumeLiters = liters,
                    isFullTank = true,
                ),
                kilometers = km,
            )
            km += 500L
        }

        val vm = buildVm()
        val state = withTimeout(5_000) {
            vm.state.first { it.allHistory?.size == 15 && it.sparklineState != null }
        }
        val spark = checkNotNull(state.sparklineState)
        assertEquals(12, spark.points.size)
        assertEquals(spark.average, spark.baseline)
        assertNotNull(spark.deltaPercent)
        // Last interval dropped from 8.0 to 5.0 L/100km -> -37.5%
        assertEquals(-37.5, spark.deltaPercent ?: 0.0, 0.1)
    }

    @Test
    fun dueRemindersCountReflectsActiveDueRemindersForSelectedVehicleAndResetsOnSwitch() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleA.id, todayTehran.toString(), 50_000L))
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleB.id, todayTehran.toString(), 20_000L))

        val dueA1 = UUID.randomUUID()
        val dueA2 = UUID.randomUUID()
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleA.id, dueA1, ReminderInput("بیمه", dueOn = todayTehran.toString(), dueKilometers = null)),
        )
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleA.id, dueA2, ReminderInput("روغن", dueOn = null, dueKilometers = 49_500L)),
        )
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleA.id, UUID.randomUUID(), ReminderInput("آینده", dueOn = null, dueKilometers = 65_000L)),
        )
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleB.id, UUID.randomUUID(), ReminderInput("تسمه", dueOn = todayTehran.minusDays(1).toString(), dueKilometers = null)),
        )

        val vm = buildVm(initialVehicleId = vehicleA.id)
        withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleA.id && it.dueRemindersCount == 2 }
        }

        vm.selectVehicle(vehicleB.id)
        withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleB.id && it.dueRemindersCount == 1 }
        }

        // Switch back to A and complete both due reminders -> count drops to 0
        vm.selectVehicle(vehicleA.id)
        withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleA.id && it.dueRemindersCount == 2 }
        }
        assertEquals(ReminderWriteResult.Saved, reminderRepo.complete(vehicleA.id, dueA1))
        assertEquals(ReminderWriteResult.Saved, reminderRepo.complete(vehicleA.id, dueA2))
        withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleA.id && it.dueRemindersCount == 0 }
        }
    }

    @Test
    fun switchingVehicleDuringInFlightStatisticsCalculationDiscardsStaleVehicleAResult() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(vehicleA.id, "fuel", todayTehran.minusDays(2).toString(), amountRials = 5_000_000L, fuelVolumeLiters = "50", fuelUnitPriceRialsPerLiter = 100_000L),
            kilometers = 10_000L,
        )
        ledgerRepo.create(
            UUID.randomUUID(),
            2_000L,
            EntryInput(vehicleB.id, "fuel", todayTehran.minusDays(1).toString(), amountRials = 900_000L, fuelVolumeLiters = "30", fuelUnitPriceRialsPerLiter = 30_000L),
            kilometers = 20_000L,
        )

        val aCalcStarted = CountDownLatch(1)
        val releaseACalc = CountDownLatch(1)
        val gateFirstDispatch = AtomicBoolean(true)
        val gatedDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                val shouldGate = gateFirstDispatch.compareAndSet(true, false)
                baseWorkerDispatcher.dispatch(context) {
                    if (shouldGate) {
                        aCalcStarted.countDown()
                        releaseACalc.await(5, TimeUnit.SECONDS)
                    }
                    block.run()
                }
            }
        }

        val vm = buildVm(dispatcher = gatedDispatcher, initialVehicleId = vehicleA.id)
        assertTrue("Vehicle A statistics calculation did not start in time", aCalcStarted.await(5, TimeUnit.SECONDS))

        // Switch to vehicle B while vehicle A's statistics calculation is still paused
        vm.selectVehicle(vehicleB.id)
        val stateB = withTimeout(5_000) {
            vm.state.first {
                it.selectedVehicle?.id == vehicleB.id &&
                    it.fuelSummary != null &&
                    it.historyState is HomeSectionState.Loaded
            }
        }
        assertEquals(30_000L, stateB.fuelSummary?.latestUnitPriceRialsPerLiter)

        // Release vehicle A's calculation and verify B's state remains uncorrupted
        releaseACalc.countDown()
        kotlinx.coroutines.delay(150)

        val finalState = vm.state.value
        assertEquals(vehicleB.id, finalState.selectedVehicle?.id)
        assertEquals(30_000L, finalState.fuelSummary?.latestUnitPriceRialsPerLiter)
        assertEquals(1, finalState.allHistory?.size)
        assertEquals(vehicleB.id, finalState.allHistory?.single()?.vehicleId)
    }

    @Test
    fun refreshTodayUpdatesRelativeDateAndComparisonOnClockRollover() = runBlocking<Unit> {
        val currentInstant = AtomicReference(fixedInstant)
        val mutableClock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = currentInstant.get()
        }
        val dayOneDate = JalaliDates.captureDefaultDate(mutableClock)
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(
                vehicleA.id,
                "fuel",
                dayOneDate.toString(),
                amountRials = 1_500_000L,
                fuelVolumeLiters = "30",
                fuelUnitPriceRialsPerLiter = 50_000L,
            ),
        )

        val vm = buildVm(clock = mutableClock)
        withTimeout(5_000) {
            vm.state.first { it.latestFuelPriceRelativeDate == "امروز" }
        }

        // Advance clock by 1 full day and trigger refreshToday()
        currentInstant.set(fixedInstant.plusSeconds(86_400L))
        vm.refreshToday()

        val updated = withTimeout(5_000) {
            vm.state.first { it.latestFuelPriceRelativeDate == "دیروز" }
        }
        assertEquals("دیروز", updated.latestFuelPriceRelativeDate)
    }

    @Test
    fun historyFailureClearsAnalyticsAndRetryRecovers() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        ledgerRepo.create(
            UUID.randomUUID(),
            1_000L,
            EntryInput(
                vehicleA.id,
                "fuel",
                todayTehran.toString(),
                amountRials = 1_500_000L,
                fuelVolumeLiters = "30",
                fuelUnitPriceRialsPerLiter = 50_000L,
            ),
        )

        val failHistory = AtomicBoolean(true)
        val faultyDb = object : VehicleDatabase() {
            private val wrappedLedger = object : LedgerDao by database.ledgerDao() {
                override fun observeHistoryForVehicle(vehicleId: String): Flow<List<HistoryEntry>> =
                    if (failHistory.get()) {
                        flow { throw SQLiteException("Simulated history read error") }
                    } else {
                        database.ledgerDao().observeHistoryForVehicle(vehicleId)
                    }
            }

            override fun vehicleDao(): VehicleDao = database.vehicleDao()
            override fun ledgerDao(): LedgerDao = wrappedLedger
            override fun odometerDao(): OdometerDao = database.odometerDao()
            override fun reminderDao(): ReminderDao = database.reminderDao()
            override fun backupDao(): BackupDao = database.backupDao()
            override fun entryTemplateDao(): org.unishiasy.vehiclelog.data.local.EntryTemplateDao = database.entryTemplateDao()
            override fun tripDao(): org.unishiasy.vehiclelog.data.local.TripDao = database.tripDao()
            override fun clearAllTables() = database.clearAllTables()
            override fun createInvalidationTracker(): InvalidationTracker =
                InvalidationTracker(this, emptyMap(), emptyMap(), "vehicles", "entries", "odometer_readings", "reminders")
        }

        val vm = buildVm(ledger = LedgerRepository(faultyDb))
        val failedState = withTimeout(5_000) {
            vm.state.first { it.historyState is HomeSectionState.Unavailable }
        }
        assertNull(failedState.fuelSummary)
        assertNull(failedState.monthlyComparison)
        assertNull(failedState.sparklineState)
        assertNull(failedState.latestFuelPriceRelativeDate)

        // Clear fault and retry -> analytics recover
        failHistory.set(false)
        vm.retryHistory()

        val recovered = withTimeout(5_000) {
            vm.state.first { it.historyState is HomeSectionState.Loaded && it.fuelSummary != null }
        }
        assertEquals(50_000L, recovered.fuelSummary?.latestUnitPriceRialsPerLiter)
        assertEquals("امروز", recovered.latestFuelPriceRelativeDate)
        assertNotNull(recovered.monthlyComparison)
        assertNotNull(recovered.sparklineState)
    }

    @Test
    fun reminderThresholdsReactivelyUpdateApproachingCountWithoutAffectingDueBadgeCount() = runBlocking<Unit> {
        database.vehicleDao().insert(vehicleA)
        database.vehicleDao().insert(vehicleB)
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleA.id, todayTehran.toString(), 50_000L))
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleA.id, UUID.randomUUID(), ReminderInput("روغن ۸۰۰", dueKilometers = 50_800L)),
        )
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicleA.id, UUID.randomUUID(), ReminderInput("بیمه ۱۸ روز", dueOn = todayTehran.plusDays(18).toString())),
        )

        val thresholdsFlow = MutableStateFlow(ReminderThresholds(earlyWarningDays = 14, earlyWarningKm = 500L))
        val vm = buildVm(initialVehicleId = vehicleA.id, reminderThresholds = thresholdsFlow)

        val initial = withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleA.id && it.selectedVehicleMileage == 50_000L }
        }
        assertEquals(0, initial.dueRemindersCount)
        assertEquals(0, initial.approachingRemindersCount)
        assertEquals(ReminderThresholds(14, 500L), initial.reminderThresholds)

        thresholdsFlow.value = ReminderThresholds(earlyWarningDays = 20, earlyWarningKm = 1_000L)
        val approachingState = withTimeout(5_000) {
            vm.state.first { it.approachingRemindersCount == 2 }
        }
        assertEquals(0, approachingState.dueRemindersCount)
        assertEquals(ReminderThresholds(20, 1_000L), approachingState.reminderThresholds)

        vm.selectVehicle(vehicleB.id)
        val switchedState = withTimeout(5_000) {
            vm.state.first { it.selectedVehicle?.id == vehicleB.id && it.approachingRemindersCount == 0 }
        }
        assertEquals(0, switchedState.dueRemindersCount)
    }
}
