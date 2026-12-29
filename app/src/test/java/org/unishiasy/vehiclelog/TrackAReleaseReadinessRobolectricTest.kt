package org.unishiasy.vehiclelog

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.VehicleDeletionData
import org.unishiasy.vehiclelog.data.VehiclePhotoStorage
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.backup.BackupSnapshot
import org.unishiasy.vehiclelog.data.export.ShareExportHelper
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.EntryTemplateEntity
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.reminders.ReminderDeliveryStore
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.home.SelectedVehiclePreferences
import org.unishiasy.vehiclelog.ui.settings.BackupPreferences
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsScreen
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsState
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackAReleaseReadinessRobolectricTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Application
    private lateinit var db: VehicleDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        VehiclePhotoStorage.deleteAllManagedPhotos(context)
        ShareExportHelper.deleteAllTempFiles(context)
    }

    private suspend fun seedManagedPhoto(): Pair<String, File> {
        val uri = Uri.parse("content://track-a/${UUID.randomUUID()}")
        val bytes = ByteArrayOutputStream().use { out ->
            val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            out.toByteArray()
        }
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(bytes) }
        val managed = VehiclePhotoStorage.importPhoto(context, uri)!!
        return managed to VehiclePhotoStorage.resolvePhotoFile(context, managed)!!
    }

    @Test
    fun deleteVehicleCascadesAtomicallyCleansRemindersAndDeletesPhotoAfterCommit() = runBlocking {
        val (photoUri, photoFile) = seedManagedPhoto()
        val vehicleId = "veh-del-1"
        val reminderId = UUID.randomUUID()
        val entryId = UUID.randomUUID().toString()

        db.vehicleDao().insert(VehicleEntity(vehicleId, "car", "دنا پلاس", null, 1403, "solar_hijri", 60_000L, photoUri))
        db.ledgerDao().insert(EntryEntity(entryId, vehicleId, "fuel", "2026-03-21", 1000L, null, 500_000L, 20_000L))
        db.odometerDao().insert(OdometerReadingEntity(UUID.randomUUID().toString(), vehicleId, "2026-03-21", 10_000L, entryId))
        db.odometerDao().insert(OdometerReadingEntity(UUID.randomUUID().toString(), vehicleId, "2026-03-20", 9_500L, null))
        db.reminderDao().insert(ReminderEntity(reminderId.toString(), vehicleId, "تعویض روغن", "2026-04-01", null, "active"))

        val deliveryDir = File(context.cacheDir, "delivery-track-a-del")
        val delivery = ReminderDeliveryStore(deliveryDir)
        delivery.markDelivered(reminderId, "occ-1")
        assertTrue(delivery.wasDelivered(reminderId, "occ-1"))

        val notifications = ReminderNotifications(
            context = context,
            activeDateReminders = { emptyList() },
            deliveryDirectory = deliveryDir,
        )

        var reconciled = 0
        val repo = VehicleRepository(
            dao = db.vehicleDao(),
            onManagedPhotoObsolete = { VehiclePhotoStorage.deleteManagedPhoto(context, it) },
            deleteTransaction = { id ->
                db.withTransaction {
                    val existing = db.vehicleDao().findById(id)
                        ?: return@withTransaction VehicleDeletionData(deleted = false)
                    val remIds = db.reminderDao().idsForVehicle(id)
                    db.odometerDao().deleteAllForVehicle(id)
                    db.reminderDao().deleteAllForVehicle(id)
                    db.ledgerDao().deleteAllForVehicle(id)
                    val rows = db.vehicleDao().deleteById(id)
                    VehicleDeletionData(deleted = rows > 0, photoUri = existing.photoUri, reminderIds = remIds)
                }
            },
            onVehicleRemindersDeleted = { ids ->
                notifications.clearForReminders(ids)
                reconciled++
            },
        )

        val result = repo.delete(vehicleId)
        assertEquals(VehicleSaveResult.Deleted(vehicleId), result)
        assertNull(db.vehicleDao().findById(vehicleId))
        assertTrue(db.backupDao().isEmpty())
        assertFalse("Managed photo must be deleted after commit", photoFile.exists())
        assertFalse("Delivery marker must be cleared", delivery.wasDelivered(reminderId, "occ-1"))
        assertEquals(1, reconciled)

        // Deleting a missing vehicle returns NotFound
        assertEquals(VehicleSaveResult.NotFound, repo.delete("non-existent"))
    }

    @Test
    fun wipeAllLocalDataEmptiesTablesPhotosTempSharesAndPreferencesAndAllowsRestore() = runBlocking {
        val (photoUri, photoFile) = seedManagedPhoto()
        val tempShare = ShareExportHelper.createTempFile(context, "old-share.pdf")!!
        tempShare.writeText("temp")
        assertTrue(photoFile.exists())
        assertTrue(tempShare.exists())

        val selectedPrefs = SelectedVehiclePreferences(context)
        selectedPrefs.setSelectedVehicleId("veh-wipe-1")
        val backupPrefs = BackupPreferences(context)
        backupPrefs.recordExport(1_700_000_000_000L)

        db.vehicleDao().insert(VehicleEntity("veh-wipe-1", "car", "تیبا", null, 1399, "solar_hijri", null, photoUri))
        db.ledgerDao().insert(EntryEntity(UUID.randomUUID().toString(), "veh-wipe-1", "wash", "2026-03-21", 10L, null, 200_000L, null))
        db.odometerDao().insert(OdometerReadingEntity(UUID.randomUUID().toString(), "veh-wipe-1", "2026-03-21", 40_000L, null))
        db.reminderDao().insert(ReminderEntity(UUID.randomUUID().toString(), "veh-wipe-1", "بیمه", "2026-12-01", null, "active"))
        // Regression: trips (FK RESTRICT to vehicles) used to make wipe fail
        // outright, and entry_templates survived a "full" wipe.
        db.tripDao().upsert(TripEntity(UUID.randomUUID().toString(), "veh-wipe-1", "2026-03-21", "اصفهان", "تهران", 450L, "work", null, null, 1_700_000_000_000L))
        db.entryTemplateDao().insert(EntryTemplateEntity(UUID.randomUUID().toString(), "بنزین", "fuel", 500_000L, null, null, 1_700_000_000_000L))
        assertFalse(db.backupDao().isEmpty())

        val deliveryDir = File(context.cacheDir, "delivery-track-a-wipe")
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() }, deliveryDirectory = deliveryDir)
        var reconciled = 0
        val backupRepo = BackupRepository(db, notifications, reconcileSchedule = { reconciled++ })

        val wipeOutcome = backupRepo.wipeAllLocalData(
            onAfterDbWipe = {
                VehiclePhotoStorage.deleteAllManagedPhotos(context)
                ShareExportHelper.deleteAllTempFiles(context)
                selectedPrefs.clearSelectedVehicleId()
                backupPrefs.clearExportRecord()
            },
        )
        assertEquals(BackupOutcome.Wiped, wipeOutcome)
        assertTrue(db.backupDao().isEmpty())
        assertTrue(db.tripDao().observeForVehicle("veh-wipe-1").first().isEmpty())
        assertTrue(db.entryTemplateDao().observeAll().first().isEmpty())
        assertFalse(photoFile.exists())
        assertFalse(tempShare.exists())
        assertNull(selectedPrefs.getSelectedVehicleId())
        assertNull(backupPrefs.lastExportEpochMillis.value)
        assertEquals(1, reconciled)

        // Immediately restoring a backup succeeds because the DB is now empty
        val restoredId = UUID.randomUUID().toString()
        val exported = ByteArrayOutputStream().also { out ->
            val snapshot = BackupSnapshot(
                exportedAt = Instant.parse("2026-03-21T10:00:00Z"),
                vehicles = listOf(VehicleEntity(restoredId, "car", "شاهین", null, 1402, "solar_hijri")),
            )
            org.unishiasy.vehiclelog.data.backup.BackupCodec.encode(snapshot).let { encoded ->
                assertTrue(encoded is org.unishiasy.vehiclelog.data.backup.BackupResult.Success)
                out.write((encoded as org.unishiasy.vehiclelog.data.backup.BackupResult.Success).value)
            }
        }.toByteArray()
        assertEquals(BackupOutcome.Restored, backupRepo.restore { ByteArrayInputStream(exported) })
        assertNotNull(db.vehicleDao().findById(restoredId))
    }

    @Test
    fun shareExportHelperSanitizesPrunesAndBuildsActionSendIntent() = runBlocking {
        val dir = ShareExportHelper.sharedExportsDir(context)
        dir.mkdirs()
        val stale = File(dir, "stale.pdf").apply {
            writeText("old")
            setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000L)
        }
        val fresh = ShareExportHelper.createTempFile(context, "bad/name:report.pdf")!!
        fresh.writeText("pdf-data")

        assertFalse("Stale temp file should be pruned", stale.exists())
        assertTrue(fresh.name.startsWith("bad-name-report"))
        assertTrue(fresh.isFile)

        val chooser = ShareExportHelper.buildShareIntent(context, fresh, "application/pdf", "Share")
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertTrue((chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        @Suppress("DEPRECATION")
        val target = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, target.action)
        assertEquals("application/pdf", target.type)
        assertNotNull(target.clipData)
        assertTrue((target.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test
    fun shareBackupDoesNotRecordLastExportTimestamp() = runBlocking {
        db.vehicleDao().insert(VehicleEntity(UUID.randomUUID().toString(), "car", "سمند", null, 1400, "solar_hijri"))
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() })
        val backupRepo = BackupRepository(db, notifications, reconcileSchedule = {})
        var recorded = 0
        val vm = BackupSettingsViewModel(
            repository = backupRepo,
            resolver = context.contentResolver,
            onExportRecorded = { recorded++ },
        )
        vm.open()
        var sharedFile: File? = null
        var sharedMime: String? = null
        vm.shareBackup(context, rescue = false) { file, mime ->
            sharedFile = file
            sharedMime = mime
            true
        }
        val deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.working && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertNotNull(sharedFile)
        assertTrue(sharedFile!!.exists())
        assertEquals("application/json", sharedMime)
        assertEquals("Sharing must NOT update last export date", 0, recorded)
    }

    @Test
    fun aboutCardProvidesCopySupportEmailAndGithubButtons() {
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() })
        val backupRepo = BackupRepository(db, notifications, reconcileSchedule = {})
        val vm = BackupSettingsViewModel(backupRepo, context.contentResolver)
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    BackupSettingsScreen(
                        state = BackupSettingsState(open = true),
                        viewModel = vm,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settingsSupportEmail").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settingsCopySupportEmail").performScrollTo().performClick()
        compose.onNodeWithTag("settingsContactFeedback").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settingsDeveloperGithub").performScrollTo().assertIsDisplayed()
    }
}
