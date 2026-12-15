package org.unishiasy.vehiclelog.reminders

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.room.Room
import androidx.work.ListenableWorker
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.reminderConstraints

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderNotificationsRobolectricTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val manager: NotificationManager = app.getSystemService(NotificationManager::class.java)
    private val vehicle = VehicleEntity("rem-notif-v1", "car", "دنا پلاس")
    private lateinit var database: VehicleDatabase
    private lateinit var directory: File
    private lateinit var preferenceName: String
    private var now: Instant = Instant.parse("2026-03-21T10:00:00Z")
    private val mutableClock = object : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
    }

    @Before
    fun setUp() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        preferenceName = "reminder-notif-test-${UUID.randomUUID()}"
        directory = File(app.noBackupFilesDir, preferenceName)
        database = Room.inMemoryDatabaseBuilder(app, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(reminderConstraints)
            .build()
        runBlocking {
            database.vehicleDao().insert(vehicle)
        }
    }

    @After
    fun tearDown() {
        database.close()
        directory.setWritable(true)
        directory.deleteRecursively()
        app.deleteSharedPreferences(preferenceName)
    }

    private fun newNotifications(): ReminderNotifications = ReminderNotifications(
        context = app,
        activeDateReminders = database.reminderDao()::activeDateReminders,
        clock = mutableClock,
        preferencesName = preferenceName,
        deliveryDirectory = directory,
    )

    private fun newRepository(notifications: ReminderNotifications): Pair<LedgerRepository, ReminderRepository> {
        val ledger = LedgerRepository(database)
        val reminders = ReminderRepository(
            database = database,
            ledgerRepository = ledger,
            clock = mutableClock,
            finishWithCleanup = { id, finish -> notifications.finishAndCancel(id, finish) },
            updateWithCleanup = { id, update -> notifications.updateAndResetDelivery(id, update) },
        )
        return ledger to reminders
    }

    private fun activeTags(): Set<String> = NotificationChannels(app).activeReminderIds()

    @Test
    fun unchangedDismissedReminderStaysQuietAcrossRestartAndChangedOccurrenceRedelivers() = runBlocking<Unit> {
        val notifications = newNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val id = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("بیمه شخص ثالث", dueOn = "2026-03-21")))
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(id.toString() in activeTags())

        // Dismiss notification and restart service -> unchanged occurrence stays quiet.
        NotificationChannels(app).cancel(id.toString())
        assertFalse(id.toString() in activeTags())
        val restarted = newNotifications()
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(restarted))
        assertFalse(id.toString() in activeTags())

        // Edit title -> changed occurrence redelivers.
        assertEquals(ReminderWriteResult.Saved, repo.update(vehicle.id, id, ReminderInput("بیمه بدنه", dueOn = "2026-03-21")))
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(restarted))
        assertTrue(id.toString() in activeTags())

        // Dismiss again -> unchanged edited occurrence stays quiet.
        NotificationChannels(app).cancel(id.toString())
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(newNotifications()))
        assertFalse(id.toString() in activeTags())
    }

    @Test
    fun forcedClearFailureAfterCommitDoesNotSuppressChangedDueOccurrenceAcrossRestart() = runBlocking<Unit> {
        val notifications = newNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val id = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("معاینه فنی", dueOn = "2026-03-21")))
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(id.toString() in activeTags())
        assertTrue(ReminderDeliveryStore(directory).wasDelivered(id))

        // Force delivery.clear(id) to fail with IOException during updateAndResetDelivery.
        assertTrue(directory.setWritable(false))
        try {
            assertEquals(
                ReminderWriteResult.Saved,
                repo.update(vehicle.id, id, ReminderInput("معاینه فنی فوری", dueOn = "2026-03-20")),
            )
            // Old marker file is still on disk because clear(id) failed.
            assertTrue(ReminderDeliveryStore(directory).wasDelivered(id))
            assertFalse(id.toString() in activeTags())
        } finally {
            assertTrue(directory.setWritable(true))
        }

        // Simulate app restart and reconcile -> new occurrence fingerprint must still post.
        val restarted = newNotifications()
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(restarted))
        assertTrue(id.toString() in activeTags())

        // Once delivered and dismissed, the new occurrence stays quiet across another restart.
        NotificationChannels(app).cancel(id.toString())
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(newNotifications()))
        assertFalse(id.toString() in activeTags())
    }

    @Test
    fun canceledAndCompletedRemindersAreCanceledAndStayQuiet() = runBlocking<Unit> {
        val notifications = newNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val completedId = UUID.randomUUID()
        val canceledId = UUID.randomUUID()
        val directFinishId = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, completedId, ReminderInput("سرویس اول", dueOn = "2026-03-21")))
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, canceledId, ReminderInput("سرویس دوم", dueOn = "2026-03-21")))
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, directFinishId, ReminderInput("سرویس سوم", dueOn = "2026-03-21")))

        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(completedId.toString() in activeTags())
        assertTrue(canceledId.toString() in activeTags())
        assertTrue(directFinishId.toString() in activeTags())

        assertEquals(ReminderWriteResult.Saved, repo.complete(vehicle.id, completedId))
        assertEquals(ReminderWriteResult.Saved, repo.cancel(vehicle.id, canceledId))
        assertFalse(completedId.toString() in activeTags())
        assertFalse(canceledId.toString() in activeTags())

        // Even if finished directly in DAO without finishAndCancel, reconcile cancels and skips it.
        assertEquals(1, database.reminderDao().finish(vehicle.id, directFinishId.toString(), "completed"))
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(newNotifications()))
        assertTrue(activeTags().isEmpty())
    }

    @Test
    fun deniedPermissionAndDisabledChannelKeepInAppDueRemindersUsableAndDeliverOnRegrant() = runBlocking<Unit> {
        val notifications = newNotifications()
        val (ledger, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val dateId = UUID.randomUUID()
        val mileageId = UUID.randomUUID()
        assertEquals(EntrySaveResult.Saved, ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, "2026-03-20", 15_000L)))
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, dateId, ReminderInput("تمدید بیمه", dueOn = "2026-03-21")))
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, mileageId, ReminderInput("تعویض روغن", dueKilometers = 14_000L)))

        // Deny POST_NOTIFICATIONS -> notifications suppressed & not marked delivered, in-app due list still works.
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(notifications.systemAllowsNotifications())
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertFalse(dateId.toString() in activeTags())
        assertFalse(ReminderDeliveryStore(directory).wasDelivered(dateId))

        val dueInApp = repo.observeDue(vehicle.id).first().map { it.id }.toSet()
        assertEquals(setOf(dateId.toString(), mileageId.toString()), dueInApp)

        // Regrant permission -> date reminder posts.
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(notifications.systemAllowsNotifications())
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(dateId.toString() in activeTags())

        // Disable channel (IMPORTANCE_NONE) -> active notification is canceled, in-app reminders remain due.
        manager.createNotificationChannel(
            NotificationChannel(NotificationChannels.DATE_CHANNEL, "یادآور", NotificationManager.IMPORTANCE_NONE),
        )
        assertFalse(notifications.systemAllowsNotifications())
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertFalse(dateId.toString() in activeTags())
        assertEquals(setOf(dateId.toString(), mileageId.toString()), repo.observeDue(vehicle.id).first().map { it.id }.toSet())
    }

    @Test
    fun restoreAndResetCleansMarkersAndReportsCleanupFailureWithoutLosingRestore() = runBlocking<Unit> {
        val notifications = newNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val id = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("بازبینی", dueOn = "2026-03-21")))
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(id.toString() in activeTags())
        assertTrue(ReminderDeliveryStore(directory).wasDelivered(id))

        // Restore declined (LedgerPopulated) leaves markers and schedule untouched.
        var scheduled = 0
        assertEquals(
            RestoreNotificationResult.LedgerPopulated,
            notifications.restoreAndReset(reconcileSchedule = { scheduled++ }, restore = { false }),
        )
        assertEquals(0, scheduled)
        assertTrue(ReminderDeliveryStore(directory).wasDelivered(id))

        // Successful restore cancels active notifications, resets markers, and reconciles schedule.
        assertEquals(
            RestoreNotificationResult.Reset,
            notifications.restoreAndReset(reconcileSchedule = { scheduled++ }, restore = { true }),
        )
        assertEquals(1, scheduled)
        assertFalse(id.toString() in activeTags())
        assertFalse(ReminderDeliveryStore(directory).wasDelivered(id))

        // Deliver again, then simulate cleanup failure during restoreAndReset.
        assertEquals(ListenableWorker.Result.success(), reconcileReminders(notifications))
        assertTrue(ReminderDeliveryStore(directory).wasDelivered(id))
        assertTrue(directory.setWritable(false))
        try {
            assertEquals(
                RestoreNotificationResult.CleanupFailed,
                notifications.restoreAndReset(reconcileSchedule = { scheduled++ }, restore = { true }),
            )
            assertEquals(1, scheduled)
        } finally {
            assertTrue(directory.setWritable(true))
        }
    }

    @Test
    fun deliveryStoreSeparatesOccurrenceKeysWhilePreservingIdPresenceCheck() {
        val store = ReminderDeliveryStore(directory)
        val id = UUID.randomUUID()
        assertFalse(store.wasDelivered(id))
        assertFalse(store.wasDelivered(id, "occ-1"))

        store.markDelivered(id, "occ-1")
        assertTrue(store.wasDelivered(id))
        assertTrue(store.wasDelivered(id, "occ-1"))
        assertFalse(store.wasDelivered(id, "occ-2"))

        store.markDelivered(id, "occ-2")
        assertTrue(store.wasDelivered(id, "occ-2"))
        assertFalse(store.wasDelivered(id, "occ-1"))

        store.clear(id)
        assertFalse(store.wasDelivered(id))
        assertFalse(store.wasDelivered(id, "occ-2"))
    }

    private fun newContextNotifications(): ReminderNotifications = ReminderNotifications(
        context = app,
        activeDateReminders = database.reminderDao()::activeDateReminders,
        clock = mutableClock,
        preferencesName = preferenceName,
        deliveryDirectory = directory,
        activeRemindersWithContext = database.reminderDao()::activeRemindersWithContext,
    )

    @Test
    fun contextNotificationsDeliverApproachingAndDueForDateAndMileageWithActionsAndGrouping() = runBlocking<Unit> {
        val notifications = newContextNotifications()
        val (ledger, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        // Record current mileage = 49,600 km (approaching 50,000 km with default 500 km threshold)
        assertEquals(
            EntrySaveResult.Saved,
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, "2026-03-20", 49_600L)),
        )
        val mileageId = UUID.randomUUID()
        val dateId = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, mileageId, ReminderInput("تعویض روغن", dueKilometers = 50_000L)))
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, dateId, ReminderInput("بیمه شخص ثالث", dueOn = "2026-03-25")))

        notifications.reconcile(respectQuietHours = false)
        assertEquals(setOf(mileageId.toString(), dateId.toString()), activeTags())

        val posted = manager.activeNotifications
        val mileageNotif = posted.first { it.tag == "date-reminder:$mileageId" }.notification
        assertEquals(NotificationChannels.APPROACHING_CHANNEL, mileageNotif.channelId)
        assertEquals(vehicle.displayLabel, mileageNotif.extras.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT))
        assertEquals(2, mileageNotif.actions?.size)
        // 2 active reminders -> group summary notification is posted
        assertTrue(posted.any { it.id == 2 && (it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY) != 0 })

        // Advance mileage to 50,200 km -> mileage reminder upgrades from APPROACHING to DUE on DATE_CHANNEL
        assertEquals(
            EntrySaveResult.Saved,
            ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicle.id, "2026-03-21", 50_200L)),
        )
        notifications.reconcile(respectQuietHours = false)
        val dueMileageNotif = manager.activeNotifications.first { it.tag == "date-reminder:$mileageId" }.notification
        assertEquals(NotificationChannels.DATE_CHANNEL, dueMileageNotif.channelId)
    }

    @Test
    fun quietHoursDeferBackgroundReconcileWhileImmediateAndDaytimeDeliver() = runBlocking<Unit> {
        val notifications = newContextNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val id = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("معاینه فنی", dueOn = "2026-03-21")))

        // 2026-03-20T23:30:00Z == 03:00 Tehran on 2026-03-21 -> inside quiet hours
        now = Instant.parse("2026-03-20T23:30:00Z")
        notifications.reconcile(respectQuietHours = true)
        assertFalse(id.toString() in activeTags())

        // Immediate reconcile ignores quiet hours
        notifications.reconcile(respectQuietHours = false)
        assertTrue(id.toString() in activeTags())
    }

    @Test
    fun snoozeUntilTomorrowSuppressesSameDayAndRedeliversNextDay() = runBlocking<Unit> {
        val notifications = newContextNotifications()
        val (_, repo) = newRepository(notifications)
        assertTrue(notifications.setOptedIn(true))

        val id = UUID.randomUUID()
        assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("بیمه بدنه", dueOn = "2026-03-21")))

        now = Instant.parse("2026-03-21T07:00:00Z") // 10:30 Tehran
        notifications.reconcile(respectQuietHours = true)
        assertTrue(id.toString() in activeTags())

        notifications.snoozeUntilTomorrow(id)
        assertFalse(id.toString() in activeTags())

        // Still same day -> stays snoozed
        notifications.reconcile(respectQuietHours = true)
        assertFalse(id.toString() in activeTags())

        // Next day daytime -> redelivers
        now = Instant.parse("2026-03-22T07:00:00Z")
        notifications.reconcile(respectQuietHours = true)
        assertTrue(id.toString() in activeTags())
    }

    @Test
    fun postTestNotificationPostsSampleNotificationWhenAllowed() {
        val notifications = newContextNotifications()
        assertTrue(notifications.postTestNotification())
        assertTrue(manager.activeNotifications.any { it.id == 99 })
    }
}
