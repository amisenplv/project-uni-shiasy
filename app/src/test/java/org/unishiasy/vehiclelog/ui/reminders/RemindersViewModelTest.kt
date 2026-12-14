package org.unishiasy.vehiclelog.ui.reminders

import android.content.Context
import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.ReminderUrgency
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.domain.JalaliDates

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemindersViewModelTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val fixedInstant: Instant = Instant.parse("2026-04-10T08:00:00Z")
    private val fixedClock: Clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val todayTehran = JalaliDates.captureDefaultDate(fixedClock)
    private val vehicle = VehicleEntity("rem-vm-v1", "car", "پژو ۲۰۷")

    private lateinit var database: VehicleDatabase
    private lateinit var ledgerRepo: LedgerRepository
    private lateinit var reminderRepo: ReminderRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        database = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        ledgerRepo = LedgerRepository(database)
        reminderRepo = ReminderRepository(database, ledgerRepo, fixedClock)
        runBlocking {
            database.vehicleDao().insert(vehicle)
        }
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun observeReactsLiveToThresholdUpdatesAndPrecomputesProgressById() = runBlocking<Unit> {
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 50_000L))
        val kmId = UUID.randomUUID()
        val dateId = UUID.randomUUID()
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicle.id, kmId, ReminderInput("تعویض روغن", dueKilometers = 50_800L)),
        )
        assertEquals(
            ReminderWriteResult.Saved,
            reminderRepo.create(vehicle.id, dateId, ReminderInput("معاینه فنی", dueOn = todayTehran.plusDays(20).toString())),
        )

        val thresholdsFlow = MutableStateFlow(ReminderThresholds(earlyWarningDays = 14, earlyWarningKm = 500L))
        val vm = RemindersViewModel(reminderRepo, ledgerRepo, fixedClock, reminderThresholds = thresholdsFlow)
        vm.open(vehicle)

        val observeJob = launch { vm.observe(vehicle.id) }
        try {
            val initial = withTimeout(5_000) {
                vm.state.first { it.list?.progressById?.size == 2 }
            }
            val initialList = checkNotNull(initial.list)
            assertEquals(ReminderThresholds(14, 500L), initial.thresholds)
            assertEquals(todayTehran, initialList.today)
            assertEquals(ReminderUrgency.NORMAL, initialList.progressById[kmId.toString()]?.urgency)
            assertEquals(ReminderUrgency.NORMAL, initialList.progressById[dateId.toString()]?.urgency)

            thresholdsFlow.value = ReminderThresholds(earlyWarningDays = 30, earlyWarningKm = 1_000L)
            val updated = withTimeout(5_000) {
                vm.state.first { state ->
                    val progress = state.list?.progressById
                    progress?.get(kmId.toString())?.urgency == ReminderUrgency.APPROACHING &&
                        progress[dateId.toString()]?.urgency == ReminderUrgency.APPROACHING
                }
            }
            assertEquals(ReminderThresholds(30, 1_000L), updated.thresholds)
            assertEquals(ReminderThresholds(30, 1_000L), updated.list?.thresholds)
        } finally {
            observeJob.cancel()
        }
    }

    @Test
    fun thresholdsUpdateEvenWhileIdleAndZeroThresholdsStayNormal() = runBlocking<Unit> {
        ledgerRepo.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, todayTehran.toString(), 50_000L))
        val kmId = UUID.randomUUID()
        reminderRepo.create(vehicle.id, kmId, ReminderInput("فیلتر بنزین", dueKilometers = 50_001L))

        val thresholdsFlow = MutableStateFlow(ReminderThresholds(14, 500L))
        val vm = RemindersViewModel(reminderRepo, ledgerRepo, fixedClock, reminderThresholds = thresholdsFlow)
        assertEquals(ReminderThresholds(14, 500L), vm.state.value.thresholds)

        // Update while observe() is NOT running
        thresholdsFlow.value = ReminderThresholds(0, 0L)
        val idleUpdated = withTimeout(5_000) {
            vm.state.first { it.thresholds == ReminderThresholds(0, 0L) }
        }
        assertEquals(ReminderThresholds(0, 0L), idleUpdated.thresholds)

        vm.open(vehicle)
        val observeJob = launch { vm.observe(vehicle.id) }
        try {
            val loaded = withTimeout(5_000) {
                vm.state.first { it.list?.progressById?.containsKey(kmId.toString()) == true }
            }
            val progress = checkNotNull(loaded.list?.progressById?.get(kmId.toString()))
            assertEquals(ReminderUrgency.NORMAL, progress.urgency)
            assertEquals(0f, progress.fraction, 0.0001f)
            assertEquals(0, progress.percent)
        } finally {
            observeJob.cancel()
        }
    }

    @Test
    fun missingMileageAndInactiveRemindersOmitProgressAndCompleteSetsRecurringPrompt() = runBlocking<Unit> {
        val kmId = UUID.randomUUID()
        val dateId = UUID.randomUUID()
        reminderRepo.create(vehicle.id, kmId, ReminderInput("روغن بدون کارکرد", dueKilometers = 50_000L))
        reminderRepo.create(vehicle.id, dateId, ReminderInput("بیمه", dueOn = todayTehran.plusDays(10).toString()))

        val vm = RemindersViewModel(reminderRepo, ledgerRepo, fixedClock)
        vm.open(vehicle)
        val observeJob = launch { vm.observe(vehicle.id) }
        try {
            val loaded = withTimeout(5_000) {
                vm.state.first { it.list?.rows?.size == 2 }
            }
            val progressMap = checkNotNull(loaded.list?.progressById)
            assertFalse(progressMap.containsKey(kmId.toString()))
            assertNotNull(progressMap[dateId.toString()])

            vm.finish(dateId, complete = true)
            val completedState = withTimeout(5_000) {
                vm.state.first {
                    it.lastCompletedForRecurring?.id == dateId.toString() &&
                        it.list?.progressById?.get(dateId.toString()) == null
                }
            }
            assertEquals(dateId.toString(), completedState.lastCompletedForRecurring?.id)
            assertNull(completedState.list?.progressById?.get(dateId.toString()))
        } finally {
            observeJob.cancel()
        }
    }
}
