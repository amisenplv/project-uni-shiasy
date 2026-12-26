package org.unishiasy.vehiclelog

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ContentResolver
import android.graphics.Bitmap
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.ResourceFont
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehiclePhotoStorage
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.backup.BackupRescue
import org.unishiasy.vehiclelog.data.backup.BackupResult
import org.unishiasy.vehiclelog.data.export.VehiclePdfReportRenderer
import org.unishiasy.vehiclelog.data.export.VehicleReportBuilder
import org.unishiasy.vehiclelog.data.local.ActiveReminderContext
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.openWithTruncateFallback
import org.unishiasy.vehiclelog.reminders.NotificationChannels
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.home.HomeScreen
import org.unishiasy.vehiclelog.ui.home.HomeSectionState
import org.unishiasy.vehiclelog.ui.home.HomeUiState
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.BackupAction
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsScreen
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsState
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.theme.EstedadFontFamily
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.tools.ReportsExportScreen
import org.unishiasy.vehiclelog.ui.tools.ReportsExportUiState
import org.unishiasy.vehiclelog.data.export.ReportExportType
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreReleaseRemediationRobolectricTest {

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
    }

    @Test
    fun corruptGzipRescueBackupMapsToInvalidDataNotFileUnavailable() = runBlocking {
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() })
        val repo = BackupRepository(db, notifications, reconcileSchedule = {})

        fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { it.write(bytes) }
            out.toByteArray()
        }

        // Malformed JSON inside valid GZIP
        val malformedJsonGz = gzip("{not valid json".toByteArray(Charsets.UTF_8))
        assertEquals(BackupOutcome.InvalidData, repo.restore { ByteArrayInputStream(malformedJsonGz) })

        // Invalid UTF-8 bytes inside valid GZIP
        val invalidUtf8Gz = gzip(byteArrayOf('{'.code.toByte(), 0xFF.toByte(), 0xFE.toByte(), '}'.code.toByte()))
        assertEquals(BackupOutcome.InvalidData, repo.restore { ByteArrayInputStream(invalidUtf8Gz) })
        assertTrue(BackupRescue.decodeStream(ByteArrayInputStream(invalidUtf8Gz)) is BackupResult.Failure)
    }

    @Test
    fun safOpenTruncatedOutputStreamFallsBackToWriteMode() {
        val sink = ByteArrayOutputStream()
        val modesAttempted = mutableListOf<String>()
        val stream = openWithTruncateFallback { mode ->
            modesAttempted += mode
            if (mode == "wt") throw IllegalArgumentException("Mode wt not supported")
            sink
        }
        assertNotNull(stream)
        stream!!.write("ok".toByteArray())
        assertEquals(listOf("wt", "w"), modesAttempted)
        assertEquals("ok", sink.toString("UTF-8"))

        val modesUnsupported = mutableListOf<String>()
        val stream2 = openWithTruncateFallback { mode ->
            modesUnsupported += mode
            if (mode == "wt") throw UnsupportedOperationException("Mode wt not supported")
            sink
        }
        assertNotNull(stream2)
        assertEquals(listOf("wt", "w"), modesUnsupported)
    }

    @Test
    fun exifOrientationMatrixRotatesDimensionsAndPhotoCleanupDeletesOrphans() = runBlocking {
        // Verify EXIF 90-degree rotation swaps width/height
        val wide = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        val rotated = VehiclePhotoStorage.applyExifMatrix(
            wide,
            VehiclePhotoStorage.orientationMatrix(ExifInterface.ORIENTATION_ROTATE_90),
        )
        assertEquals(20, rotated.width)
        assertEquals(40, rotated.height)
        rotated.recycle()

        // Verify importPhoto saves into filesDir/vehicle-photos and ViewModel cancel cleans up orphan
        val sourceUri = Uri.parse("content://photo-test/source")
        val pngBytes = ByteArrayOutputStream().use { out ->
            val bmp = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888)
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            out.toByteArray()
        }
        shadowOf(context.contentResolver).registerInputStreamSupplier(sourceUri) {
            ByteArrayInputStream(pngBytes)
        }
        val importedUri = VehiclePhotoStorage.importPhoto(context, sourceUri)
        assertNotNull(importedUri)
        assertTrue(VehiclePhotoStorage.isManagedPhotoUri(importedUri))
        val file = VehiclePhotoStorage.resolvePhotoFile(context, importedUri!!)!!
        assertTrue(file.isFile)

        val vehicleRepo = VehicleRepository(db.vehicleDao())
        val vm = VehicleViewModel(
            repository = vehicleRepo,
            deleteManagedPhoto = { VehiclePhotoStorage.deleteManagedPhoto(context, it) },
        )
        vm.addVehicle()
        vm.setDraftPhoto(importedUri)
        vm.cancel()
        assertFalse("Orphan draft photo should be deleted on cancel", file.exists())
    }

    @Test
    fun managedPhotoLifecycleHandlesEditCancelSaveFailureRemoveAndRepeatedPicks() = runBlocking {
        suspend fun seedManagedPhoto(): Pair<String, java.io.File> {
            val uri = Uri.parse("content://photo-lifecycle/${UUID.randomUUID()}")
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

        val vehicleRepo = VehicleRepository(
            dao = db.vehicleDao(),
            onManagedPhotoObsolete = { VehiclePhotoStorage.deleteManagedPhoto(context, it) },
        )
        val vm = VehicleViewModel(
            repository = vehicleRepo,
            deleteManagedPhoto = { VehiclePhotoStorage.deleteManagedPhoto(context, it) },
        )

        // Seed initial saved vehicle with savedPhoto
        val (savedPhotoUri, savedPhotoFile) = seedManagedPhoto()
        val initialVehicle = VehicleEntity("v-photo", "car", "پژو ۲۰۶", null, 1402, "solar_hijri", null, savedPhotoUri)
        db.vehicleDao().insert(initialVehicle)
        assertTrue(savedPhotoFile.exists())

        // 1. Edit -> Pick new photo -> Cancel/Discard: ONLY staged photo deleted, saved photo intact
        val (stagedCancelUri, stagedCancelFile) = seedManagedPhoto()
        vm.editVehicle(initialVehicle)
        vm.setDraftPhoto(stagedCancelUri)
        vm.cancel()
        assertFalse("Staged photo must be deleted on cancel", stagedCancelFile.exists())
        assertTrue("Previously saved photo must remain intact on cancel", savedPhotoFile.exists())

        // 2. Edit -> Remove photo -> Cancel/Discard: saved photo NOT deleted
        vm.editVehicle(initialVehicle)
        vm.setDraftPhoto(null)
        vm.cancel()
        assertTrue("Saved photo must NOT be deleted when remove is canceled", savedPhotoFile.exists())

        // 3. Repeated picks before saving (Pick A -> Pick B): Photo A deleted immediately
        val (photoAUri, photoAFile) = seedManagedPhoto()
        val (photoBUri, photoBFile) = seedManagedPhoto()
        vm.editVehicle(initialVehicle)
        vm.setDraftPhoto(photoAUri)
        assertTrue(photoAFile.exists())
        vm.setDraftPhoto(photoBUri)
        assertFalse("Replaced staged Photo A must be cleaned up immediately", photoAFile.exists())
        assertTrue("Current staged Photo B must remain", photoBFile.exists())
        assertTrue("Saved photo still intact before save", savedPhotoFile.exists())

        // 4a. Edit -> Pick new photo -> Save FAILS (invalid blank label): old saved photo NOT deleted
        vm.changeInput { it.copy(displayLabel = "   ") }
        vm.save()
        var deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.saving && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertTrue("Old saved photo must NOT be deleted when save fails", savedPhotoFile.exists())
        assertTrue("Staged Photo B must remain so user can fix input and retry", photoBFile.exists())

        // 4b. Fix label -> Save SUCCEEDS: old saved photo deleted, Photo B kept
        vm.changeInput { it.copy(displayLabel = "پژو ۲۰۶") }
        vm.save()
        deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.draft != null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertFalse("Old saved photo must be deleted after DB update succeeds", savedPhotoFile.exists())
        assertTrue("Newly saved Photo B must remain on disk", photoBFile.exists())
        assertEquals(photoBUri, db.vehicleDao().findById("v-photo")?.photoUri)

        // 5. Edit -> Remove photo -> Save SUCCEEDS: Photo B deleted after DB update
        val updatedVehicle = db.vehicleDao().findById("v-photo")!!
        vm.editVehicle(updatedVehicle)
        vm.setDraftPhoto(null)
        vm.save()
        deadline = System.currentTimeMillis() + 3_000L
        while (vm.state.value.draft != null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertFalse("Removed photo must be deleted after DB update succeeds", photoBFile.exists())
        assertEquals(null, db.vehicleDao().findById("v-photo")?.photoUri)
    }

    @Test
    fun disablingDueChannelStillDeliversApproachingChannelNotifications() = runBlocking {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = NotificationChannels(context, tagPrefix = "test-gating:")
        channels.ensureChannels()
        // Disable only DATE_CHANNEL
        manager.getNotificationChannel(NotificationChannels.DATE_CHANNEL).importance =
            NotificationManager.IMPORTANCE_NONE

        val today = LocalDate.of(2026, 3, 21)
        val clock = Clock.fixed(Instant.parse("2026-03-21T10:00:00Z"), ZoneOffset.UTC)
        val rem1 = ReminderEntity(UUID.randomUUID().toString(), "v1", "Oil", today.plusDays(3).toString(), null, "active")
        val rem2 = ReminderEntity(UUID.randomUUID().toString(), "v1", "Filter", today.plusDays(4).toString(), null, "active")
        val notifications = ReminderNotifications(
            context = context,
            activeDateReminders = { listOf(rem1, rem2) },
            clock = clock,
            preferencesName = "test_channel_gating_prefs",
            channels = channels,
            activeRemindersWithContext = {
                listOf(
                    ActiveReminderContext(rem1, "Samand", null),
                    ActiveReminderContext(rem2, "Samand", null),
                )
            },
        )
        notifications.setOptedIn(true)
        notifications.reconcile(respectQuietHours = false)

        val activeIds = channels.activeReminderIds()
        assertTrue(rem1.id in activeIds)
        assertTrue(rem2.id in activeIds)
        // Refresh group summary after canceling one should not throw and should cancel summary (<2 remaining)
        channels.cancel(rem1.id)
        notifications.refreshGroupSummary()
        assertEquals(setOf(rem2.id), channels.activeReminderIds())
    }

    @Test
    fun reportsExportSwallowsSystemBackWhileExporting() {
        var backCalls = 0
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    ReportsExportScreen(
                        state = ReportsExportUiState(
                            isLoading = false,
                            activeExportType = ReportExportType.SELLER_MAINTENANCE_PDF,
                        ),
                        onSelectAnnualYear = {},
                        onRequestSellerPdf = {},
                        onRequestAnnualPdf = {},
                        onRequestFullCsv = {},
                        onDismissStatus = {},
                        onBack = { backCalls++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
        assertEquals(0, backCalls)
    }

    @Test
    fun backupSettingsShowsExportingForRescueExport() {
        val notifications = ReminderNotifications(context, activeDateReminders = { emptyList() })
        val backupRepo = BackupRepository(db, notifications, reconcileSchedule = {})
        val vm = BackupSettingsViewModel(backupRepo, context.contentResolver)
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme {
                    BackupSettingsScreen(
                        state = BackupSettingsState(
                            open = true,
                            action = BackupAction.RescueExport,
                            working = true,
                        ),
                        viewModel = vm,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.backup_exporting)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeScreenRendersRemindersErrorAndGregorianRecentEntryDate() {
        val vehicleRepo = VehicleRepository(db.vehicleDao())
        val ledgerRepo = LedgerRepository(db)
        val homeVm = HomeViewModel(vehicleRepo, ledgerRepo)
        val vehicle = VehicleEntity("v1", "car", "Samand", null, 2024, "gregorian", null, null)
        val entry = HistoryEntry(
            id = UUID.randomUUID().toString(),
            vehicleId = "v1",
            category = "fuel",
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 1_700_000_000_000L,
            notes = null,
            amountRials = 500_000L,
            fuelVolumeMl = 10_000L,
            linkedOdometerKm = 10_000L,
        )
        var retried = false
        compose.runOnUiThread {
            compose.activity.setContent {
                VehicleLogTheme(appLanguage = AppLanguage.ENGLISH, calendarSystem = CalendarSystem.GREGORIAN) {
                    CompositionLocalProvider(
                        LocalAppLanguage provides AppLanguage.ENGLISH,
                        LocalCalendarSystem provides CalendarSystem.GREGORIAN,
                    ) {
                        HomeScreen(
                            viewModel = homeVm,
                            state = HomeUiState(
                                vehicles = listOf(vehicle),
                                selectedVehicleId = vehicle.id,
                                mileageLoaded = true,
                                mileageState = HomeSectionState.Loaded(10_000L),
                                recentHistory = listOf(entry),
                                allHistory = listOf(entry),
                                historyState = HomeSectionState.Loaded(listOf(entry)),
                            ),
                            onOpenHistory = {},
                            onOpenDashboard = { _, _ -> },
                            onAddVehicle = {},
                            onEditVehicle = {},
                            remindersFailed = true,
                            onRetryReminders = { retried = true },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("homeRemindersError").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("homeRetryReminders").performScrollTo().performClick()
        assertTrue(retried)
        // Verify Gregorian date rendered (not Jalali 1405)
        val expectedGregorianDate = org.unishiasy.vehiclelog.domain.AppCalendar.formatDate(
            "2026-03-21",
            CalendarSystem.GREGORIAN,
            AppLanguage.ENGLISH,
        )!!
        compose.onNodeWithTag("homeRecent:${entry.id}")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(expectedGregorianDate, substring = true)
    }

    @Test
    fun homeViewModelClearsAllReadingsOnVehicleSwitch() = runBlocking {
        val v1 = VehicleEntity("v1", "car", "Car 1", null, null, null, null, null)
        val v2 = VehicleEntity("v2", "car", "Car 2", null, null, null, null, null)
        db.vehicleDao().insert(v1)
        db.vehicleDao().insert(v2)
        db.odometerDao().insert(
            OdometerReadingEntity(UUID.randomUUID().toString(), "v1", "2026-03-20", 50_000L, null),
        )
        val vm = HomeViewModel(
            vehicleRepository = VehicleRepository(db.vehicleDao()),
            ledgerRepository = LedgerRepository(db),
            initialSelectedVehicleId = "v1",
        )
        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.state.value.allReadings.isEmpty() && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        assertEquals(1, vm.state.value.allReadings.size)
        vm.selectVehicle("v2")
        assertTrue(vm.state.value.allReadings.isEmpty())
    }

    @Test
    fun sellerPdfUsesGregorianHeaderInPersianMode() {
        val vehicle = VehicleEntity("v1", "car", "پژو ۲۰۶", null, 1402, "solar_hijri", null, null)
        val entry = HistoryEntry(
            id = UUID.randomUUID().toString(),
            vehicleId = "v1",
            category = "oil_change",
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 1_700_000_000_000L,
            notes = null,
            amountRials = 1_000_000L,
            fuelVolumeMl = null,
            linkedOdometerKm = 20_000L,
        )
        val report = VehicleReportBuilder.buildSellerHistoryReport(
            vehicle = vehicle,
            entries = listOf(entry),
            readings = emptyList(),
            today = LocalDate.of(2026, 3, 21),
            calendarSystem = CalendarSystem.GREGORIAN,
            language = AppLanguage.PERSIAN,
        )
        val renderer = VehiclePdfReportRenderer(context)
        val pages = renderer.buildSellerPages(report, AppLanguage.PERSIAN, CalendarSystem.GREGORIAN)
        val allText = pages.flatMap { it.plainTextLines }.joinToString("\n")
        assertTrue("Expected Gregorian header in Persian PDF", allText.contains("تاریخ میلادی"))
        assertFalse("Should not contain Jalali header when Gregorian is active", allText.contains("تاریخ شمسی"))
    }

    @Test
    fun estedadFontFamilyMapsDistinctStaticWeightsAndPdfRendersCleanly() {
        val fonts = (EstedadFontFamily as FontListFontFamily).fonts
        assertEquals(4, fonts.size)
        val expected = listOf(
            androidx.compose.ui.text.font.FontWeight.Normal to R.font.estedad_regular,
            androidx.compose.ui.text.font.FontWeight.Medium to R.font.estedad_medium,
            androidx.compose.ui.text.font.FontWeight.SemiBold to R.font.estedad_semibold,
            androidx.compose.ui.text.font.FontWeight.Bold to R.font.estedad_bold,
        )
        for ((index, pair) in expected.withIndex()) {
            val resFont = fonts[index] as ResourceFont
            assertEquals(pair.first, resFont.weight)
            assertEquals(pair.second, resFont.resId)
            assertTrue(
                "Expected static TTF without wght variation axis for ${resFont.weight}",
                resFont.variationSettings.settings.isEmpty(),
            )
        }
        val renderer = VehiclePdfReportRenderer(context)
        val regular = context.resources.getFont(R.font.estedad_regular)
        val bold = context.resources.getFont(R.font.estedad_bold)
        assertTrue("Expected distinct Regular and Bold Estedad typefaces", regular != bold)
        val vehicle = VehicleEntity("v1", "car", "پژو ۲۰۶ تیپ ۵", null, 1398, "solar_hijri", null, null)
        val report = VehicleReportBuilder.buildSellerHistoryReport(
            vehicle = vehicle,
            entries = emptyList(),
            readings = emptyList(),
            today = LocalDate.of(2026, 4, 20),
            calendarSystem = CalendarSystem.JALALI,
            language = AppLanguage.PERSIAN,
        )
        val pages = renderer.buildSellerPages(report, AppLanguage.PERSIAN, CalendarSystem.JALALI)
        assertTrue("Expected rendered PDF pages with Estedad", pages.isNotEmpty())
    }
}
