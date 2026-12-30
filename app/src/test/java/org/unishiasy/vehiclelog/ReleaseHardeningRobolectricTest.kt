package org.unishiasy.vehiclelog

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.unishiasy.vehiclelog.data.EntryWithReading
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.EntryTemplateEntity
import org.unishiasy.vehiclelog.data.local.MIGRATION_1_2
import org.unishiasy.vehiclelog.data.local.MIGRATION_2_3
import org.unishiasy.vehiclelog.data.local.MIGRATION_3_4
import org.unishiasy.vehiclelog.data.local.MIGRATION_4_5
import org.unishiasy.vehiclelog.data.local.MIGRATION_5_6
import org.unishiasy.vehiclelog.data.local.MIGRATION_6_7
import org.unishiasy.vehiclelog.data.local.MIGRATION_7_8
import org.unishiasy.vehiclelog.data.local.MIGRATION_8_9
import org.unishiasy.vehiclelog.data.local.MIGRATION_9_10
import org.unishiasy.vehiclelog.data.local.MIGRATION_10_11
import org.unishiasy.vehiclelog.data.local.MIGRATION_11_12
import org.unishiasy.vehiclelog.data.local.MIGRATION_12_13
import org.unishiasy.vehiclelog.data.local.MIGRATION_13_14
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.data.local.installReminderConstraints
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.reminders.NotificationChannels
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.ui.ledger.DraftValidation
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.ui.ledger.EntryDraft
import org.unishiasy.vehiclelog.ui.ledger.EntryField
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold
import org.unishiasy.vehiclelog.ui.settings.AboutScreen
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.BAZAAR_PACKAGE
import org.unishiasy.vehiclelog.ui.settings.BackupPreferences
import org.unishiasy.vehiclelog.ui.settings.BackupReminderCadence
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.settings.DetectedStore
import org.unishiasy.vehiclelog.ui.settings.MYKET_PACKAGE
import org.unishiasy.vehiclelog.ui.settings.PRIVACY_POLICY_URL
import org.unishiasy.vehiclelog.ui.settings.PrivacyScreen
import org.unishiasy.vehiclelog.ui.settings.STORE_RATING_URL
import org.unishiasy.vehiclelog.ui.settings.SUPPORT_EMAIL
import org.unishiasy.vehiclelog.ui.settings.StoreRatingDialog
import org.unishiasy.vehiclelog.ui.settings.StoreRatingPreferences
import org.unishiasy.vehiclelog.ui.settings.buildProblemReportShareIntent
import org.unishiasy.vehiclelog.ui.settings.detectInstallerStore
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.tools.TripLogScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseHardeningRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val app: Application = RuntimeEnvironment.getApplication()
    private val fixedClock: Clock = Clock.fixed(Instant.parse("2026-04-20T10:00:00Z"), ZoneOffset.UTC)

    private fun inMemoryDb(): VehicleDatabase = Room.inMemoryDatabaseBuilder(app, VehicleDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(reminderConstraints)
        .build()

    @Test
    fun backupWipeRestoreCyclePreservesAllV2DataAndV1StillRestores() = runBlocking<Unit> {
        val db = inMemoryDb()
        val dir = File(app.noBackupFilesDir, "bwr-test-${UUID.randomUUID()}")
        val prefName = "bwr-pref-${UUID.randomUUID()}"
        try {
            val notifications = ReminderNotifications(
                context = app,
                activeDateReminders = db.reminderDao()::activeDateReminders,
                clock = fixedClock,
                preferencesName = prefName,
                deliveryDirectory = dir,
            )
            val backupRepo = BackupRepository(db, notifications, reconcileSchedule = {}, clock = fixedClock)

            val vId = "11111111-1111-1111-1111-111111111111"
            val fuelId = "22222222-2222-2222-2222-222222222222"
            val incomeId = "33333333-3333-3333-3333-333333333333"
            val readingId = "44444444-4444-4444-4444-444444444444"
            val reminderId = "55555555-5555-5555-5555-555555555555"
            val tripId = "66666666-6666-6666-6666-666666666666"
            val templateId = "77777777-7777-7777-7777-777777777777"

            val vehicle = VehicleEntity(
                id = vId, kind = "car", displayLabel = "پژو ۴۰۵ دوگانه‌سوز",
                catalogKey = "peugeot_405", productionYear = 1399, productionYearCalendar = "solar_hijri",
                tankCapacityMl = 60_000L, isBiFuel = true,
            )
            val fuelEntry = EntryEntity(
                id = fuelId, vehicleId = vId, category = "fuel", occurredOn = "2026-04-18",
                createdAtEpochMillis = 1_700_000_000_000L, notes = "پمپ گاز", amountRials = 500_000L,
                fuelVolumeMl = 25_000L, stationName = "جایگاه آزادی", isFullTank = true,
                occurredAtMinute = 540, fuelUnitPriceRialsPerLiter = 20_000L, tags = "کاری",
                fuelType = "cng", missedPreviousFillUp = true,
            )
            val incomeEntry = EntryEntity(
                id = incomeId, vehicleId = vId, category = "income", occurredOn = "2026-04-19",
                createdAtEpochMillis = 1_700_000_100_000L, notes = "شیفت صبح", amountRials = 10_000_000L,
                fuelVolumeMl = null, incomeSource = "snapp", workMinutes = 300, tripCount = 12,
                commissionRials = 1_500_000L,
            )
            val reading = OdometerReadingEntity(
                id = readingId, vehicleId = vId, occurredOn = "2026-04-18", kilometers = 85_000L, entryId = fuelId,
            )
            val reminder = ReminderEntity(
                id = reminderId, vehicleId = vId, title = "تعویض روغن", dueOn = "2026-10-18",
                dueKilometers = 90_000L, state = "active", repeatIntervalMonths = 6, repeatIntervalKm = 5_000L,
            )
            val trip = TripEntity(
                id = tripId, vehicleId = vId, occurredOn = "2026-04-20", origin = "تهران",
                destination = "قم", distanceKm = 135L, purpose = "intercity",
                estimatedFuelCostRials = 350_000L, notes = "سفر کاری", createdAtEpochMillis = 1_700_000_200_000L,
            )
            val template = EntryTemplateEntity(
                id = templateId, title = "کارواش روشویی", category = "wash",
                amountRials = 1_500_000L, notes = "روشویی", tags = "نظافت",
                createdAtEpochMillis = 1_700_000_300_000L,
            )

            db.vehicleDao().insert(vehicle)
            db.ledgerDao().insert(fuelEntry)
            db.ledgerDao().insert(incomeEntry)
            db.odometerDao().insert(reading)
            db.reminderDao().insert(reminder)
            db.tripDao().upsert(trip)
            db.entryTemplateDao().insert(template)

            // 1. Export v2 backup
            val out = ByteArrayOutputStream()
            assertEquals(BackupOutcome.Exported, backupRepo.export { out })
            val exportedBytes = out.toByteArray()
            assertTrue(String(exportedBytes, Charsets.UTF_8).contains("\"formatVersion\":2"))

            // 2. Wipe all local data (including trips and templates)
            assertEquals(BackupOutcome.Wiped, backupRepo.wipeAllLocalData())
            assertTrue(backupRepo.isEmpty())
            assertTrue(db.tripDao().observeForVehicle(vId).first().isEmpty())
            assertTrue(db.entryTemplateDao().observeAll().first().isEmpty())

            // 3. Restore from v2 backup -> data identical
            assertEquals(BackupOutcome.Restored, backupRepo.restore { ByteArrayInputStream(exportedBytes) })
            assertEquals(listOf(vehicle), db.vehicleDao().observeAll().first())
            assertEquals(fuelEntry, db.ledgerDao().findById(fuelId))
            assertEquals(incomeEntry, db.ledgerDao().findById(incomeId))
            assertEquals(reading, db.odometerDao().findById(readingId))
            assertEquals(listOf(reminder), db.reminderDao().observeForVehicle(vId).first())
            assertEquals(listOf(trip), db.tripDao().observeForVehicle(vId).first())
            assertEquals(listOf(template), db.entryTemplateDao().observeAll().first())

            // 4. Wipe again and verify v1 backup JSON still restores cleanly
            assertEquals(BackupOutcome.Wiped, backupRepo.wipeAllLocalData())
            val v1Json = """
                {
                  "formatVersion": 1,
                  "exportedAt": "2026-01-01T00:00:00Z",
                  "currencyUnit": "legacy_irr",
                  "vehicles": [
                    {
                      "id": "$vId",
                      "kind": "car",
                      "displayLabel": "پراید ۱۳۱",
                      "catalogKey": null,
                      "productionYear": 1395,
                      "productionYearCalendar": "solar_hijri",
                      "tankCapacityMl": null
                    }
                  ],
                  "entries": [],
                  "readings": [],
                  "reminders": []
                }
            """.trimIndent().toByteArray(Charsets.UTF_8)
            assertEquals(BackupOutcome.Restored, backupRepo.restore { ByteArrayInputStream(v1Json) })
            assertEquals("پراید ۱۳۱", db.vehicleDao().observeAll().first().single().displayLabel)
        } finally {
            db.close()
            dir.deleteRecursively()
            app.deleteSharedPreferences(prefName)
        }
    }

    @Test
    fun entryDraftSurvivesProcessDeathWithAllExtendedFields() {
        val db = inMemoryDb()
        val store1 = ViewModelStore()
        val store2 = ViewModelStore()
        try {
            val repo = LedgerRepository(db)
            val handle = SavedStateHandle()
            val vehicle = VehicleEntity("v-draft-1", "car", "سمند سورن", isBiFuel = true)

            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = LedgerViewModel(
                    repository = repo,
                    clock = fixedClock,
                    savedStateHandle = handle,
                    computeDispatcher = Dispatchers.Unconfined,
                    appLanguage = MutableStateFlow(AppLanguage.PERSIAN),
                    calendarSystem = MutableStateFlow(CalendarSystem.JALALI),
                ) as T
            }
            val vm1 = ViewModelProvider(store1, factory)[LedgerViewModel::class.java]
            vm1.openQuickAdd(vehicle, EntryCategory.Income)
            vm1.selectIncomeSource("snapp")
            vm1.selectIncomeCommissionPercent(15)
            vm1.changeField(EntryField.IncomeWorkHours, "6.5")
            vm1.changeField(EntryField.IncomeTripCount, "18")
            vm1.toggleDraftTag("کاری")
            vm1.setDraftReceiptPhoto("file:///receipts/r1.jpg")
            vm1.changeSaveAsTemplate(true)
            vm1.changeTemplateName("شیفت روزانه")
            vm1.selectFuelType("cng")
            vm1.changeMissedPreviousFillUp(true)
            vm1.changeMileageTripMode(true)
            vm1.changeField(EntryField.IncomeCommission, "250000")

            val beforeDeath = vm1.state.value.draft
            assertNotNull(beforeDeath)
            store1.clear()

            // Recreate ViewModel with the same SavedStateHandle (simulating process death)
            val vm2 = ViewModelProvider(store2, factory)[LedgerViewModel::class.java]
            val afterDeath = vm2.state.value.draft
            assertEquals(beforeDeath, afterDeath)
            assertEquals("snapp", afterDeath?.incomeSource)
            assertEquals("250000", afterDeath?.incomeCommissionAmount)
            assertEquals("6.5", afterDeath?.incomeWorkHours)
            assertEquals("18", afterDeath?.incomeTripCount)
            assertEquals(listOf("کاری"), afterDeath?.tags)
            assertEquals("file:///receipts/r1.jpg", afterDeath?.receiptPhotoUri)
            assertEquals(true, afterDeath?.saveAsTemplate)
            assertEquals("شیفت روزانه", afterDeath?.templateName)
            assertEquals("cng", afterDeath?.fuelType)
            assertEquals(true, afterDeath?.missedPreviousFillUp)
            assertEquals(true, afterDeath?.mileageTripMode)
        } finally {
            store1.clear()
            store2.clear()
            db.close()
        }
    }

    @Test
    fun tripLogEditorDoesNotLeakFieldsBetweenTripsAndAddMode() {
        val vehicle = VehicleEntity("v-trip", "car", "تیبا ۲")
        val tripA = TripEntity(
            id = "trip-a", vehicleId = vehicle.id, occurredOn = "2026-04-10",
            origin = "تهران", destination = "اصفهان", distanceKm = 450L,
            purpose = "intercity", estimatedFuelCostRials = 900_000L, notes = "سفر اول",
            createdAtEpochMillis = 1L,
        )
        val tripB = TripEntity(
            id = "trip-b", vehicleId = vehicle.id, occurredOn = "2026-04-15",
            origin = "شیراز", destination = "یزد", distanceKm = 440L,
            purpose = "personal", estimatedFuelCostRials = 880_000L, notes = "سفر دوم",
            createdAtEpochMillis = 2L,
        )

        composeRule.activity.setContent {
            VehicleLogTheme {
                TripLogScreen(
                    vehicle = vehicle,
                    trips = listOf(tripA, tripB),
                    averageConsumptionL100Km = 8.0,
                    latestUnitPriceRialsPerLiter = 30_000L,
                    onSaveTrip = { true },
                    onDeleteTrip = { true },
                    onBack = {},
                )
            }
        }

        // Open trip A -> verify origin is Tehran
        composeRule.onNodeWithTag("tripLogItem:trip-a").performClick()
        composeRule.onNodeWithTag("tripOriginInput").assertTextContains("تهران")

        // Save/close trip A, then open trip B -> must show Shiraz, not Tehran
        composeRule.onNodeWithTag("tripSaveButton").performClick()
        composeRule.onNodeWithTag("tripLogItem:trip-b").performClick()
        composeRule.onNodeWithTag("tripOriginInput").assertTextContains("شیراز")

        // Close trip B, tap Add FAB -> must be blank, never showing Shiraz or Tehran
        composeRule.onNodeWithTag("tripSaveButton").performClick()
        composeRule.onNodeWithTag("tripLogAddFab").performClick()
        composeRule.onNodeWithTag("tripOriginInput").assertTextContains("")
    }

    @Test
    fun dueReminderRepostsAfterRebootOptInToggleAndPermissionRevokeRegrant() = runBlocking<Unit> {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val db = inMemoryDb()
        val dir = File(app.noBackupFilesDir, "repost-test-${UUID.randomUUID()}")
        val prefName = "repost-pref-${UUID.randomUUID()}"
        val manager = app.getSystemService(NotificationManager::class.java)
        try {
            val vehicle = VehicleEntity("v-repost", "car", "دنا")
            db.vehicleDao().insert(vehicle)
            val notifications = ReminderNotifications(
                context = app,
                activeDateReminders = db.reminderDao()::activeDateReminders,
                clock = fixedClock,
                preferencesName = prefName,
                deliveryDirectory = dir,
                activeRemindersWithContext = db.reminderDao()::activeRemindersWithContext,
            )
            val repo = ReminderRepository(db, LedgerRepository(db), clock = fixedClock)
            assertTrue(notifications.setOptedIn(true))

            val id = UUID.randomUUID()
            assertEquals(ReminderWriteResult.Saved, repo.create(vehicle.id, id, ReminderInput("تمدید بیمه", dueOn = "2026-04-20")))
            Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 10)

            // Initial post
            notifications.reconcile(respectQuietHours = false)
            assertTrue(id.toString() in NotificationChannels(app).activeReminderIds())

            // 1. Reboot: Android clears notifications and increments BOOT_COUNT -> must re-post
            NotificationChannels(app).cancelAll()
            Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, 11)
            notifications.reconcile(respectQuietHours = false)
            assertTrue(id.toString() in NotificationChannels(app).activeReminderIds())

            // 2. Opt-in toggle off -> on -> must re-post
            assertTrue(notifications.setOptedIn(false))
            assertFalse(id.toString() in NotificationChannels(app).activeReminderIds())
            assertTrue(notifications.setOptedIn(true))
            notifications.reconcile(respectQuietHours = false)
            assertTrue(id.toString() in NotificationChannels(app).activeReminderIds())

            // 3. Permission revoke -> re-grant -> must re-post
            Shadows.shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            notifications.reconcile(respectQuietHours = false)
            assertFalse(id.toString() in NotificationChannels(app).activeReminderIds())
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            notifications.reconcile(respectQuietHours = false)
            assertTrue(id.toString() in NotificationChannels(app).activeReminderIds())

            // 4. Single-channel disable -> re-enable -> must re-post
            manager.getNotificationChannel(NotificationChannels.DATE_CHANNEL).importance = NotificationManager.IMPORTANCE_NONE
            notifications.reconcile(respectQuietHours = false)
            assertFalse(id.toString() in NotificationChannels(app).activeReminderIds())
            manager.getNotificationChannel(NotificationChannels.DATE_CHANNEL).importance = NotificationManager.IMPORTANCE_DEFAULT
            notifications.reconcile(respectQuietHours = false)
            assertTrue(id.toString() in NotificationChannels(app).activeReminderIds())
        } finally {
            db.close()
            dir.deleteRecursively()
            app.deleteSharedPreferences(prefName)
        }
    }

    @Test
    fun inlineReminderCriterionStaysPinnedWhenMileageTypedOrCleared() {
        val db = inMemoryDb()
        try {
            val vm = LedgerViewModel(
                repository = LedgerRepository(db),
                clock = fixedClock,
                computeDispatcher = Dispatchers.Unconfined,
                appLanguage = MutableStateFlow(AppLanguage.ENGLISH),
                calendarSystem = MutableStateFlow(CalendarSystem.GREGORIAN),
            )
            vm.openQuickAdd(VehicleEntity("v-inline", "car", "206"), EntryCategory.OilChange)
            // Enable service reminder with no mileage -> pins to Date
            vm.changeServiceReminder(true)
            vm.changeServiceReminderCustomDate("2026-10-20")
            assertEquals(ReminderThreshold.Date, vm.state.value.draft?.serviceReminderThreshold)

            // Type mileage -> must NOT flip Date to Mileage or discard chosen date
            vm.changeField(EntryField.Mileage, "55000")
            assertEquals(ReminderThreshold.Date, vm.state.value.draft?.serviceReminderThreshold)
            assertEquals("2026-10-20", vm.state.value.draft?.serviceReminderCustomDate)

            // Clear mileage -> still Date with chosen date intact
            vm.changeField(EntryField.Mileage, "")
            assertEquals(ReminderThreshold.Date, vm.state.value.draft?.serviceReminderThreshold)
            assertEquals("2026-10-20", vm.state.value.draft?.serviceReminderCustomDate)
        } finally {
            db.close()
        }
    }

    @Test
    fun editingInsuranceWithBlankExpiryAndEnablingReminderPopulatesExpiryAndValidates() {
        val db = inMemoryDb()
        val store = ViewModelStore()
        try {
            val repo = LedgerRepository(db)
            val entry = EntryEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = "v-ins",
                category = "insurance",
                occurredOn = "2026-04-20",
                createdAtEpochMillis = 1_700_000_000_000L,
                notes = null,
                amountRials = 50_000_000L,
                fuelVolumeMl = null,
                policyType = "third_party",
                policyExpiresOn = null,
                policyReminder = false,
            )
            val draft = EntryDraft.edit(
                EntryWithReading(entry, null),
                calendar = CalendarSystem.GREGORIAN,
                language = AppLanguage.ENGLISH,
            )!!
            // Blank expiry must remain blank initially (no fake auto expiry)
            assertEquals("", draft.policyExpiry)

            val vehicle = VehicleEntity("v-ins", "car", "پژو")
            runBlocking {
                db.vehicleDao().insert(vehicle)
                db.ledgerDao().insert(entry)
            }
            val handle = SavedStateHandle()
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = LedgerViewModel(
                    repository = repo,
                    clock = fixedClock,
                    savedStateHandle = handle,
                    computeDispatcher = Dispatchers.Unconfined,
                    appLanguage = MutableStateFlow(AppLanguage.ENGLISH),
                    calendarSystem = MutableStateFlow(CalendarSystem.GREGORIAN),
                ) as T
            }
            val vm = ViewModelProvider(store, factory)[LedgerViewModel::class.java]
            vm.openVehicle(vehicle)
            vm.editEntry(entry.id)
            val deadline = System.currentTimeMillis() + 5_000L
            while (vm.state.value.draft == null && System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                Thread.sleep(20)
            }
            assertNotNull("Expected edit draft to load", vm.state.value.draft)
            assertEquals("", vm.state.value.draft?.policyExpiry)

            // Enabling reminder populates expiry so validation succeeds cleanly
            vm.changePolicyReminder(true)
            val updated = vm.state.value.draft!!
            assertTrue(updated.policyReminder)
            assertEquals("2027-04-20", updated.policyExpiry)
            val validation = updated.validate(calendar = CalendarSystem.GREGORIAN, language = AppLanguage.ENGLISH)
            assertTrue("Expected Valid but got $validation", validation is DraftValidation.Valid)
        } finally {
            store.clear()
            db.close()
        }
    }

    @Test
    fun roomMigratesPopulatedV1DatabaseAllTheWayToV14() = runBlocking<Unit> {
        val dbName = "migration-v1-to-v14-${UUID.randomUUID()}.db"
        try {
            val schemaFile = File("schemas/${VehicleDatabase::class.java.name}/1.json")
            assertTrue("Schema 1.json must exist at ${schemaFile.absolutePath}", schemaFile.isFile)
            val schema = JSONObject(schemaFile.readText()).getJSONObject("database")
            assertEquals(1, schema.getInt("version"))

            val openHelper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(app)
                    .name(dbName)
                    .callback(
                        object : SupportSQLiteOpenHelper.Callback(1) {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                val tables = schema.getJSONArray("entities")
                                for (i in 0 until tables.length()) {
                                    val t = tables.getJSONObject(i)
                                    val tableName = t.getString("tableName")
                                    db.execSQL(t.getString("createSql").replace("\${TABLE_NAME}", tableName))
                                    val indices = t.optJSONArray("indices") ?: continue
                                    for (j in 0 until indices.length()) {
                                        db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                                    }
                                }
                                val setupQueries = schema.getJSONArray("setupQueries")
                                for (i in 0 until setupQueries.length()) {
                                    db.execSQL(setupQueries.getString(i))
                                }
                            }
                            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                        },
                    )
                    .build(),
            )
            openHelper.use { helper ->
                helper.writableDatabase.execSQL(
                    "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>("v1-mig", "car", "پژو ۲۰۶", null, 1398, "solar_hijri"),
                )
            }

            val migrated = Room.databaseBuilder(app, VehicleDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                    MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13,
                    MIGRATION_13_14,
                )
                .addCallback(reminderConstraints)
                .build()
            try {
                val vehicles = migrated.vehicleDao().observeAll().first()
                assertEquals(1, vehicles.size)
                assertEquals("پژو ۲۰۶", vehicles.single().displayLabel)
                assertEquals(false, vehicles.single().isBiFuel)

                // Verify v14 tables (trips, entry_templates) and columns work after migration
                migrated.tripDao().upsert(
                    TripEntity(
                        id = "t-mig", vehicleId = "v1-mig", occurredOn = "2026-04-20",
                        origin = "تهران", destination = "کرج", distanceKm = 45L,
                        purpose = "work", estimatedFuelCostRials = 100_000L, notes = null,
                        createdAtEpochMillis = 1L,
                    ),
                )
                migrated.entryTemplateDao().insert(
                    EntryTemplateEntity(
                        id = "tpl-mig", title = "سوخت ثابت", category = "fuel",
                        amountRials = 500_000L, notes = null, tags = null, createdAtEpochMillis = 1L,
                    ),
                )
                assertEquals(1, migrated.tripDao().observeForVehicle("v1-mig").first().size)
                assertEquals(1, migrated.entryTemplateDao().observeAll().first().size)
            } finally {
                migrated.close()
            }
        } finally {
            app.deleteDatabase(dbName)
        }
    }

    @Test
    fun backupBannerDismissalPersistsAcrossInstancesAndResetsOnExport() {
        val prefs1 = BackupPreferences(app)
        prefs1.clearExportRecord()
        prefs1.setReminderCadence(BackupReminderCadence.WEEKLY)
        val now = 1_700_000_000_000L
        assertFalse(prefs1.isBannerDismissed(now))

        prefs1.dismissReminderBanner(now)
        assertTrue(prefs1.isBannerDismissed(now + 86_400_000L)) // 1 day later: still dismissed

        // Fresh instance simulates app restart -> still dismissed (not nagging)
        val prefs2 = BackupPreferences(app)
        assertTrue(prefs2.isBannerDismissed(now + 6 * 86_400_000L))
        // After 7 days (cadence elapsed) -> banner can show again
        assertFalse(prefs2.isBannerDismissed(now + 8 * 86_400_000L))

        // Recording an export clears dismissal
        prefs2.recordExport(now)
        assertFalse(prefs2.isBannerDismissed(now))
    }

    @Test
    fun reportProblemShareIntentContainsVersionDeviceAndDescription() {
        val intent = buildProblemReportShareIntent(app, "مشکل در ذخیره یادآور")
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/plain", intent.type)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(text.contains(BuildConfig.VERSION_NAME))
        assertTrue(text.contains(BuildConfig.VERSION_CODE.toString()))
        assertTrue(text.contains(Build.VERSION.SDK_INT.toString()))
        assertTrue(text.contains(Build.MODEL))
        assertTrue(text.contains("مشکل در ذخیره یادآور"))
    }

    @Test
    fun privacyAndAboutScreensDisplayRequiredDisclosuresAndConstants() {
        assertTrue(PRIVACY_POLICY_URL.startsWith("https://"))
        assertTrue(STORE_RATING_URL.startsWith("https://"))
        assertTrue(SUPPORT_EMAIL.contains("@"))

        composeRule.activity.setContent {
            VehicleLogTheme {
                PrivacyScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag("privacyScreen").assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPointOffline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPointNoAccount").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPointLocalOnly").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPointBackups").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPointPhotos").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacyPolicyUrlButton").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aboutScreenDisplaysVersionAndActions() {
        composeRule.activity.setContent {
            VehicleLogTheme {
                AboutScreen(
                    currentLanguage = AppLanguage.PERSIAN,
                    onOpenPrivacy = {},
                    onOpenReportProblem = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("aboutScreen").assertIsDisplayed()
        composeRule.onNodeWithTag("aboutVersionText").assertIsDisplayed()
        composeRule.onNodeWithTag("aboutPrivacyButton").assertIsDisplayed()
        composeRule.onNodeWithTag("aboutReportProblemButton").assertIsDisplayed()
        composeRule.onNodeWithTag("aboutStoreRatingButton").assertIsDisplayed()
        composeRule.onNodeWithTag("aboutSupportEmailButton").assertIsDisplayed()
    }

    @Test
    fun storeRatingPromptDetectsBazaarMyketAndShowsOnceAfterThreeEntries() {
        assertEquals(DetectedStore.BAZAAR, detectInstallerStore(BAZAAR_PACKAGE))
        assertEquals(DetectedStore.MYKET, detectInstallerStore(MYKET_PACKAGE))
        assertEquals(DetectedStore.UNKNOWN, detectInstallerStore("com.android.vending"))
        assertEquals(DetectedStore.UNKNOWN, detectInstallerStore(null as String?))

        val prefs = StoreRatingPreferences(app)
        assertFalse(prefs.shouldShowPrompt(0))
        assertFalse(prefs.shouldShowPrompt(2))
        assertTrue(prefs.shouldShowPrompt(3))
        prefs.markPromptShown()
        assertFalse(prefs.shouldShowPrompt(10))

        composeRule.activity.setContent {
            VehicleLogTheme {
                StoreRatingDialog(detectedStore = DetectedStore.UNKNOWN, onDismiss = {})
            }
        }
        composeRule.onNodeWithTag("storeRatingDialog").assertIsDisplayed()
        composeRule.onNodeWithTag("storeRatingBazaarButton").assertIsDisplayed()
        composeRule.onNodeWithTag("storeRatingMyketButton").assertIsDisplayed()
        composeRule.onNodeWithTag("storeRatingDismissButton").assertIsDisplayed()
    }
}
