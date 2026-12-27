package org.unishiasy.vehiclelog.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.backup.BackupCodec
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.backup.BackupResult
import org.unishiasy.vehiclelog.data.backup.BackupSnapshot
import org.unishiasy.vehiclelog.data.policyReminderId
import org.unishiasy.vehiclelog.domain.FuelConsumptionCalculator
import org.unishiasy.vehiclelog.reminders.ReminderNotifications

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VehicleDatabaseRobolectricTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val vehicles = listOf(
        VehicleEntity("v1-a", "car", "پژو ۲۰۶"),
        VehicleEntity("v1-b", "car", "سمند LX", "samand-lx", 1400, "solar_hijri"),
    )

    @Test
    fun migratesPopulatedV1ThroughV7AndMatchesFreshV7Schema() = runBlocking<Unit> {
        val dbName = "robolectric-migration-${UUID.randomUUID()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        try {
            createFixtureFromSchema(dbName, version = 1)
            val migrated = openLatest(dbName)
            try {
                assertEquals(vehicles, migrated.vehicleDao().observeAll().first())
                freshDatabase().useDatabase { fresh ->
                    assertEquals(
                        tableSchemaSql(fresh.openHelper.readableDatabase),
                        tableSchemaSql(migrated.openHelper.readableDatabase),
                    )
                }
                val ledger = LedgerRepository(migrated)
                val entryId = UUID.randomUUID()
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.create(
                        entryId,
                        1_794_268_800_000L,
                        EntryInput(vehicles[0].id, "fuel", "2026-03-21", 250_000L, "30.5", "بنزین"),
                        kilometers = 12_000L,
                    ),
                )
                assertEquals(12_000L, ledger.observeCurrentMileage(vehicles[0].id).first())
                val reminders = ReminderRepository(migrated, ledger)
                val remId = UUID.randomUUID()
                assertEquals(
                    ReminderWriteResult.Saved,
                    reminders.create(vehicles[0].id, remId, ReminderInput("تعویض روغن", dueKilometers = 12_000L)),
                )
                assertEquals(remId.toString(), reminders.observeDue(vehicles[0].id).first().single().id)
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun reminderTriggersAndBackupRoundTripWorkOnSqlite() = runBlocking<Unit> {
        val exported = ByteArrayOutputStream()
        val canonicalVehicle = VehicleEntity(UUID.randomUUID().toString(), "car", "سمند LX", productionYear = 1400, productionYearCalendar = "solar_hijri")
        freshDatabase().useDatabase { sourceDb ->
            sourceDb.vehicleDao().insert(canonicalVehicle)
            val db = sourceDb.openHelper.writableDatabase
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES ('r-bad', '${canonicalVehicle.id}', 'Bad', NULL, NULL, 'active')")
            }
            // Dual-trigger reminder (both date and km) is valid in v12+
            db.execSQL("INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES ('r-both', '${canonicalVehicle.id}', 'Dual', '2026-03-21', 100, 'active')")
            db.execSQL("DELETE FROM reminders WHERE id = 'r-both'")
            val ledger = LedgerRepository(sourceDb)
            assertEquals(
                EntrySaveResult.Saved,
                ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(canonicalVehicle.id, "2026-03-21", 45_000L)),
            )
            val notifications = ReminderNotifications(context, { emptyList() })
            val backup = BackupRepository(sourceDb, notifications, {})
            assertEquals(BackupOutcome.Exported, backup.export { exported })
        }

        freshDatabase().useDatabase { targetDb ->
            val notifications = ReminderNotifications(context, { emptyList() })
            val backup = BackupRepository(targetDb, notifications, {})
            assertEquals(BackupOutcome.Restored, backup.restore { ByteArrayInputStream(exported.toByteArray()) })
            assertEquals(listOf(canonicalVehicle), targetDb.vehicleDao().observeAll().first())
            assertEquals(45_000L, targetDb.odometerDao().observeCurrentMileage(canonicalVehicle.id).first())
        }
    }

    @Test
    fun fuelAnalyticsRecalculateAfterEditAndDeleteAndPreserveExactExpensesThroughRestore() = runBlocking<Unit> {
        val vehicle = VehicleEntity(UUID.randomUUID().toString(), "car", "پژو ۲۰۶")
        val opening = EntryInput(vehicle.id, "fuel", "2026-04-02", 120_000_001L, "40", isFullTank = true)
        val partial = opening.copy(
            occurredOn = "2026-04-03", amountRials = 30_000_002L, fuelVolumeLiters = "10", isFullTank = false,
        )
        val closing = opening.copy(occurredOn = "2026-04-04", amountRials = 30_000_003L, fuelVolumeLiters = "10")
        val openingId = UUID.randomUUID()
        val partialId = UUID.randomUUID()
        val closingId = UUID.randomUUID()
        val exported = ByteArrayOutputStream()
        val originalHistory = freshDatabase().useDatabase { source ->
            source.vehicleDao().insert(vehicle)
            val ledger = LedgerRepository(source)
            assertEquals(EntrySaveResult.Saved, ledger.create(openingId, 1L, opening, kilometers = 1_000L))
            assertEquals(EntrySaveResult.Saved, ledger.create(partialId, 2L, partial))
            assertEquals(EntrySaveResult.Saved, ledger.create(closingId, 3L, closing, kilometers = 1_200L))

            suspend fun assertHistory(rate: Double, expenses: Map<String, Long?>, totalRials: Long): List<HistoryEntry> {
                val history = ledger.observeHistoryForVehicle(vehicle.id).first()
                assertEquals(rate, FuelConsumptionCalculator.calculateAverageL100Km(history)!!, 0.001)
                assertEquals(rate, FuelConsumptionCalculator.calculateIntervals(history).single().consumptionL100Km, 0.001)
                assertEquals(expenses, history.associate { it.id to it.amountRials })
                val total = ledger.observeMonthlyReport(vehicle.id).first().months.single().totals.totalRials
                assertEquals(BigInteger.valueOf(totalRials), total)
                return history
            }

            val expenses = mapOf(
                openingId.toString() to opening.amountRials,
                partialId.toString() to partial.amountRials,
                closingId.toString() to closing.amountRials,
            )
            val history = assertHistory(10.0, expenses, 180_000_006L)
            val backup = BackupRepository(source, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Exported, backup.export { exported })

            assertEquals(EntrySaveResult.Saved, ledger.update(partialId, partial.copy(fuelVolumeLiters = "15")))
            assertHistory(12.5, expenses, 180_000_006L)
            assertEquals(EntrySaveResult.Saved, ledger.deleteEntry(partialId))
            assertHistory(5.0, expenses - partialId.toString(), 150_000_004L)
            history
        }

        freshDatabase().useDatabase { target ->
            val backup = BackupRepository(target, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Restored, backup.restore { ByteArrayInputStream(exported.toByteArray()) })
            val restoredHistory = LedgerRepository(target).observeHistoryForVehicle(vehicle.id).first()
            assertEquals(originalHistory, restoredHistory)
            assertEquals(10.0, FuelConsumptionCalculator.calculateAverageL100Km(restoredHistory)!!, 0.001)
            assertEquals(10.0, FuelConsumptionCalculator.calculateIntervals(restoredHistory).single().consumptionL100Km, 0.001)
        }
    }

    @Test
    fun version5InsuranceHasNoInferredPolicyOrTime() = runBlocking<Unit> {
        val name = "migration-v5-${UUID.randomUUID()}.db"
        val id = UUID.randomUUID()
        try {
            createFixtureFromSchema(name, version = 5)
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL(
                    "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, amountRials) VALUES (?, ?, 'insurance', '2026-03-21', 1, 700000)",
                    arrayOf(id.toString(), vehicles[0].id),
                )
            }
            openLatest(name).useDatabase { db ->
                val entry = checkNotNull(LedgerRepository(db).findById(id))
                assertEquals(700_000L, entry.amountRials)
                assertEquals(null, entry.occurredAtMinute)
                assertEquals(null, entry.policyType)
                assertEquals(null, entry.policyExpiresOn)
                assertEquals(false, entry.policyReminder)
                assertEquals(null, db.vehicleDao().findById(vehicles[0].id)?.tankCapacityMl)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migratesExistingVersionSixPolicyWithNoInsurer() = runBlocking<Unit> {
        val name = "migration-v6-${UUID.randomUUID()}.db"
        val id = UUID.randomUUID()
        try {
            createFixtureFromSchema(name, version = 6)
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL(
                    "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, amountRials, occurredAtMinute, policyType) VALUES (?, ?, 'insurance', '2026-03-21', 1, 700000, 870, 'body')",
                    arrayOf(id.toString(), vehicles[0].id),
                )
            }
            openLatest(name).useDatabase { db ->
                val entry = checkNotNull(LedgerRepository(db).findById(id))
                assertEquals("body", entry.policyType)
                assertEquals(870, entry.occurredAtMinute)
                assertEquals(700_000L, entry.amountRials)
                assertEquals(null, entry.policyInsurer)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun policyReminderTracksChangesWithoutDuplicateCostsAndRoundTrips() = runBlocking<Unit> {
        val vehicle = VehicleEntity(
            UUID.randomUUID().toString(), "car", "سمند", tankCapacityMl = 52_500,
            photoUri = "content://gallery/photo",
        )
        val id = UUID.randomUUID()
        val policy = EntryInput(
            vehicle.id, "insurance", "2026-03-21", 700_000L, occurredAtMinute = 870,
            policyType = "third_party", policyExpiresOn = "2027-03-21", policyReminder = true,
            policyInsurer = "بیمهٔ نمونه",
        )
        val exported = ByteArrayOutputStream()
        freshDatabase().useDatabase { db ->
            db.vehicleDao().insert(vehicle)
            val ledger = LedgerRepository(db)
            assertEquals(EntrySaveResult.Saved, ledger.create(id, 1, policy))
            assertEquals(EntrySaveResult.Saved, ledger.create(id, 1, policy))
            val original = db.reminderDao().activeDateReminders().single()
            assertEquals(EntrySaveResult.Saved, ledger.update(id, policy.copy(policyExpiresOn = "2027-04-01", policyInsurer = "بیمهٔ دوم")))
            val changed = db.reminderDao().activeDateReminders().single()
            assertEquals(original.id, changed.id)
            assertEquals("2027-04-01", changed.dueOn)
            val activity = ledger.observeHistoryForVehicle(vehicle.id).first().single()
            assertEquals(700_000L, activity.amountRials)
            val totals = ledger.observeMonthlyReport(vehicle.id).first().months.single().totals
            assertEquals(1, totals.entryCount)
            assertEquals(700_000L, totals.totalRialsAsLongOrNull())
            assertEquals(870, activity.occurredAtMinute)
            assertEquals("بیمهٔ دوم", activity.policyInsurer)
            assertEquals(emptyList<HistoryEntry>(), ledger.observeHistoryForVehicle("another-vehicle").first())
            val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Exported, backup.export { exported })
            assertEquals(EntrySaveResult.Saved, ledger.update(id, policy.copy(policyReminder = false)))
            assertEquals(emptyList<ReminderEntity>(), db.reminderDao().activeDateReminders())
            assertEquals(EntrySaveResult.Saved, ledger.update(id, policy))
            assertEquals(EntrySaveResult.Saved, ledger.deleteEntry(vehicle.id, id))
            assertEquals(emptyList<ReminderEntity>(), db.reminderDao().activeDateReminders())
        }
        freshDatabase().useDatabase { db ->
            val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Restored, backup.restore { ByteArrayInputStream(exported.toByteArray()) })
            assertEquals(vehicle.copy(photoUri = null), db.vehicleDao().findById(vehicle.id))
            assertEquals(870, LedgerRepository(db).findById(id)?.occurredAtMinute)
            assertEquals("بیمهٔ دوم", LedgerRepository(db).findById(id)?.policyInsurer)
            assertEquals("2027-04-01", db.reminderDao().activeDateReminders().single().dueOn)
        }
    }

    @Test
    fun policyAndReminderLifecycleRejectsInvalidRestoreWithoutPartialWritesAndPreservesValidStates() = runBlocking<Unit> {
        val carA = VehicleEntity(UUID.randomUUID().toString(), "car", "پژو ۲۰۶")
        val carB = VehicleEntity(UUID.randomUUID().toString(), "car", "سمند سورن")
        val policyId = UUID.randomUUID()
        val missingVehicleId = UUID.randomUUID().toString()
        val policyEntity = EntryEntity(
            id = policyId.toString(),
            vehicleId = carA.id,
            category = "insurance",
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 10L,
            notes = null,
            amountRials = 3_000_001L,
            fuelVolumeMl = null,
            policyType = "third_party",
            policyExpiresOn = "2027-03-21",
            policyReminder = true,
            policyInsurer = "بیمهٔ ایران",
        )
        val policyReminder = ReminderEntity(
            id = policyReminderId(policyId).toString(),
            vehicleId = carA.id,
            title = "انقضای بیمه شخص ثالث",
            dueOn = "2027-03-21",
            dueKilometers = null,
            state = "active",
        )

        fun encodeRawSnapshot(snapshot: BackupSnapshot): ByteArray =
            (BackupCodec.encode(snapshot) as BackupResult.Success).value

        // Encode valid first, then tamper JSON to bypass encode-side validation for invalid restore inputs.
        val validJson = encodeRawSnapshot(
            BackupSnapshot(
                Instant.parse("2026-12-06T00:00:00Z"),
                listOf(carA, carB),
                listOf(policyEntity),
                emptyList(),
                listOf(policyReminder),
            ),
        ).decodeToString()
        val missingReminderJson = validJson.replace(
            Regex("\"reminders\":\\[[^\\]]*\\]"),
            "\"reminders\":[]",
        )
        val wrongVehicleReminderJson = validJson.replace(
            "\"vehicleId\":\"${carA.id}\",\"title\"",
            "\"vehicleId\":\"${carB.id}\",\"title\"",
        )
        val disabledPolicyOrphanReminderJson = validJson.replace(
            "\"policyReminder\":true",
            "\"policyReminder\":false",
        )

        freshDatabase().useDatabase { db ->
            val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
            for (badJson in listOf(missingReminderJson, wrongVehicleReminderJson, disabledPolicyOrphanReminderJson)) {
                assertEquals(BackupOutcome.InvalidData, backup.restore { ByteArrayInputStream(badJson.encodeToByteArray()) })
                assertEquals(0, db.backupDao().vehicles(10).size)
                assertEquals(0, db.backupDao().entries(10).size)
                assertEquals(0, db.backupDao().readings(10).size)
                assertEquals(0, db.backupDao().reminders(10).size)
            }

            // Controlled failure: creating an enabled policy for a nonexistent vehicle rolls back both entries and reminders.
            val ledger = LedgerRepository(db)
            assertEquals(
                EntrySaveResult.ConstraintViolation,
                ledger.create(
                    UUID.randomUUID(),
                    1L,
                    EntryInput(
                        vehicleId = missingVehicleId,
                        category = "insurance",
                        occurredOn = "2026-03-21",
                        amountRials = 1_000_000L,
                        policyType = "body",
                        policyExpiresOn = "2027-03-21",
                        policyReminder = true,
                    ),
                ),
            )
            assertEquals(0, db.backupDao().entries(10).size)
            assertEquals(0, db.backupDao().reminders(10).size)
        }

        // Full multi-vehicle, terminal/edited reminder, policy-without-reminder, exact money, and restart round-trip.
        val dbName = "robolectric-m103-restart-${UUID.randomUUID()}.db"
        val pEditedId = UUID.randomUUID()
        val pCompletedId = UUID.randomUUID()
        val pCanceledId = UUID.randomUUID()
        val pNoReminderId = UUID.randomUUID()
        val exported = ByteArrayOutputStream()
        try {
            openLatest(dbName).useDatabase { db ->
                db.vehicleDao().insert(carA)
                db.vehicleDao().insert(carB)
                val ledger = LedgerRepository(db)
                val reminderRepo = ReminderRepository(db, ledger)
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.create(
                        pEditedId, 1L,
                        EntryInput(carA.id, "insurance", "2026-03-21", 3_000_001L, policyType = "third_party", policyExpiresOn = "2027-03-21", policyReminder = true),
                    ),
                )
                assertEquals(
                    ReminderWriteResult.Saved,
                    reminderRepo.update(carA.id, policyReminderId(pEditedId), ReminderInput("تمدید زودتر", "2027-03-14", null)),
                )
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.create(
                        pCompletedId, 2L,
                        EntryInput(carA.id, "insurance", "2026-03-22", 2_500_000L, policyType = "body", policyExpiresOn = "2027-03-22", policyReminder = true),
                    ),
                )
                assertEquals(ReminderWriteResult.Saved, reminderRepo.complete(carA.id, policyReminderId(pCompletedId)))
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.create(
                        pCanceledId, 3L,
                        EntryInput(carB.id, "insurance", "2026-03-23", 1_500_000L, policyType = "third_party", policyExpiresOn = "2027-03-23", policyReminder = true),
                    ),
                )
                assertEquals(ReminderWriteResult.Saved, reminderRepo.cancel(carB.id, policyReminderId(pCanceledId)))
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.create(
                        pNoReminderId, 4L,
                        EntryInput(carB.id, "insurance", "2026-03-24", 900_000L, policyType = "body", policyExpiresOn = "2027-03-24", policyReminder = false),
                    ),
                )
                // Non-expiry policy edit preserves edited & terminal reminder states.
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.update(
                        pEditedId,
                        EntryInput(carA.id, "insurance", "2026-03-21", 3_000_001L, notes = "ویرایش یادداشت", policyType = "third_party", policyExpiresOn = "2027-03-21", policyReminder = true),
                    ),
                )
                assertEquals(
                    EntrySaveResult.Saved,
                    ledger.update(
                        pCanceledId,
                        EntryInput(carB.id, "insurance", "2026-03-23", 1_500_000L, policyType = "third_party", policyExpiresOn = "2027-03-23", policyReminder = true, policyInsurer = "بیمهٔ آسیا"),
                    ),
                )
                val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
                assertEquals(BackupOutcome.Exported, backup.export { exported })
            }

            // Simulated app restart: reopen persisted database and verify state survived.
            openLatest(dbName).useDatabase { db ->
                val remindersA = db.reminderDao().observeForVehicle(carA.id).first().associateBy { it.id }
                val remindersB = db.reminderDao().observeForVehicle(carB.id).first().associateBy { it.id }
                assertEquals("تمدید زودتر", remindersA[policyReminderId(pEditedId).toString()]?.title)
                assertEquals("2027-03-14", remindersA[policyReminderId(pEditedId).toString()]?.dueOn)
                assertEquals(null, remindersA[policyReminderId(pEditedId).toString()]?.dueKilometers)
                assertEquals("completed", remindersA[policyReminderId(pCompletedId).toString()]?.state)
                assertEquals("canceled", remindersB[policyReminderId(pCanceledId).toString()]?.state)
                assertEquals(1, remindersB.size)
                assertEquals(3_000_001L, LedgerRepository(db).findById(pEditedId)?.amountRials)
            }

            // Restore into a fresh database and verify identical multi-vehicle policies, reminders, and exact money.
            freshDatabase().useDatabase { db ->
                val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
                assertEquals(BackupOutcome.Restored, backup.restore { ByteArrayInputStream(exported.toByteArray()) })
                val remindersA = db.reminderDao().observeForVehicle(carA.id).first().associateBy { it.id }
                val remindersB = db.reminderDao().observeForVehicle(carB.id).first().associateBy { it.id }
                assertEquals(2, remindersA.size)
                assertEquals(1, remindersB.size)
                assertEquals("تمدید زودتر", remindersA[policyReminderId(pEditedId).toString()]?.title)
                assertEquals("completed", remindersA[policyReminderId(pCompletedId).toString()]?.state)
                assertEquals("canceled", remindersB[policyReminderId(pCanceledId).toString()]?.state)
                assertEquals(3_000_001L, LedgerRepository(db).findById(pEditedId)?.amountRials)
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun rescueGzipExportAndRestorePreservesTotalOnlyAndPricedFuel() = runBlocking<Unit> {
        val vehicle = VehicleEntity(UUID.randomUUID().toString(), "car", "پژو ۲۰۶")
        val totalOnlyId = UUID.randomUUID()
        val pricedId = UUID.randomUUID()
        val rescueOut = ByteArrayOutputStream()
        freshDatabase().useDatabase { db ->
            db.vehicleDao().insert(vehicle)
            val ledger = LedgerRepository(db)
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(totalOnlyId, 100L, EntryInput(vehicle.id, "fuel", "2026-03-21", amountRials = 480_000L)),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(
                    pricedId, 200L,
                    EntryInput(vehicle.id, "fuel", "2026-03-22", amountRials = 3_000_001L, fuelVolumeLiters = "20", fuelUnitPriceRialsPerLiter = 15_000L),
                ),
            )
            assertEquals(
                EntrySaveResult.InvalidFuelUnitPrice,
                ledger.create(UUID.randomUUID(), 300L, EntryInput(vehicle.id, "wash", "2026-03-23", amountRials = 500_000L, fuelUnitPriceRialsPerLiter = 15_000L)),
            )
            val backup = BackupRepository(db, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Exported, backup.exportRescue { rescueOut })
        }
        val gzBytes = rescueOut.toByteArray()
        assertEquals(0x1F.toByte(), gzBytes[0])
        assertEquals(0x8B.toByte(), gzBytes[1])

        freshDatabase().useDatabase { restoredDb ->
            val backup = BackupRepository(restoredDb, ReminderNotifications(context, { emptyList() }), {})
            assertEquals(BackupOutcome.Restored, backup.restore { gzBytes.inputStream() })
            val ledger = LedgerRepository(restoredDb)
            val restoredTotalOnly = checkNotNull(ledger.findById(totalOnlyId))
            assertEquals(480_000L, restoredTotalOnly.amountRials)
            assertEquals(null, restoredTotalOnly.fuelVolumeMl)
            assertEquals(null, restoredTotalOnly.fuelUnitPriceRialsPerLiter)

            val restoredPriced = checkNotNull(ledger.findById(pricedId))
            assertEquals(3_000_001L, restoredPriced.amountRials)
            assertEquals(20_000L, restoredPriced.fuelVolumeMl)
            assertEquals(15_000L, restoredPriced.fuelUnitPriceRialsPerLiter)
        }
    }

    @Test
    fun migratesPopulatedHistoricallyGuardedV1ThroughV7ToV8WithFullParity() = runBlocking<Unit> {
        val freshSchema = freshDatabase().useDatabase { fresh ->
            tableSchemaSql(fresh.openHelper.readableDatabase)
        }
        for (originVersion in 1..7) {
            val dbName = "robolectric-m108-v$originVersion-${UUID.randomUUID()}.db"
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()
            try {
                val seeded = createHistoricallyGuardedOrigin(dbName, originVersion)
                openLatest(dbName).useDatabase { migrated ->
                    assertEquals(
                        "Schema and trigger parity failed for origin v$originVersion",
                        freshSchema,
                        tableSchemaSql(migrated.openHelper.readableDatabase),
                    )
                    assertIntegrityAndForeignKeysClean(migrated.openHelper.readableDatabase)

                    val actualVehicles = migrated.vehicleDao().observeAll().first().associateBy { it.id }
                    assertEquals(seeded.vehicles.keys, actualVehicles.keys)
                    for ((id, expected) in seeded.vehicles) {
                        assertEquals("Vehicle mismatch for origin v$originVersion", expected, actualVehicles[id])
                    }

                    val actualEntries = migrated.backupDao().entries(100).associateBy { it.id }
                    assertEquals(seeded.entries.keys, actualEntries.keys)
                    for ((id, expected) in seeded.entries) {
                        val actual = checkNotNull(actualEntries[id])
                        assertEquals("Exact amountRials mismatch for origin v$originVersion", expected.amountRials, actual.amountRials)
                        assertNull("Historical row must have NULL fuelUnitPriceRialsPerLiter (v$originVersion)", actual.fuelUnitPriceRialsPerLiter)
                        assertEquals(expected, actual)
                    }

                    val actualReadings = migrated.backupDao().readings(100).associateBy { it.id }
                    assertEquals(seeded.readings.keys, actualReadings.keys)
                    for ((id, expected) in seeded.readings) {
                        assertEquals("Reading mismatch for origin v$originVersion", expected, actualReadings[id])
                    }

                    val actualReminders = migrated.backupDao().reminders(100).associateBy { it.id }
                    assertEquals(seeded.reminders.keys, actualReminders.keys)
                    for ((id, expected) in seeded.reminders) {
                        assertEquals("Reminder mismatch for origin v$originVersion", expected, actualReminders[id])
                    }

                    assertReminderTriggerParity(migrated.openHelper.writableDatabase, vehicles[0].id)
                }

                // Reopen migrated DB to confirm persisted schema, triggers, and integrity survive restart.
                openLatest(dbName).useDatabase { reopened ->
                    assertIntegrityAndForeignKeysClean(reopened.openHelper.readableDatabase)
                    assertEquals(seeded.vehicles.size, reopened.backupDao().vehicles(100).size)
                    assertEquals(seeded.entries.size, reopened.backupDao().entries(100).size)
                    assertEquals(seeded.readings.size, reopened.backupDao().readings(100).size)
                    assertEquals(seeded.reminders.size, reopened.backupDao().reminders(100).size)
                }
            } finally {
                context.deleteDatabase(dbName)
            }
        }
    }

    @Test
    fun freshV8ReminderTriggersRejectInvalidInsertsAndUpdates() {
        freshDatabase().useDatabase { fresh ->
            fresh.openHelper.writableDatabase.execSQL(
                "INSERT INTO vehicles (id, kind, displayLabel) VALUES (?, 'car', 'پژو ۲۰۶')",
                arrayOf(vehicles[0].id),
            )
            assertReminderTriggerParity(fresh.openHelper.writableDatabase, vehicles[0].id)
        }
    }

    @Test
    fun unguardedExportedV4NegativeControlLacksReminderTriggersAndAcceptsInvalidRows() = runBlocking<Unit> {
        // Exported Room JSON schemas (v4+) omit RoomDatabase.Callback triggers.
        // Without installReminderConstraints(db) at creation time, migrating v4 -> v8 leaves reminders unguarded.
        val dbName = "robolectric-m108-unguarded-v4-${UUID.randomUUID()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        try {
            createFixtureFromSchema(dbName, version = 4)
            val freshSchema = freshDatabase().useDatabase { tableSchemaSql(it.openHelper.readableDatabase) }
            openLatest(dbName).useDatabase { migrated ->
                val migratedSchema = tableSchemaSql(migrated.openHelper.readableDatabase)
                assertNotEquals(freshSchema, migratedSchema)
                assertFalse(migratedSchema.containsKey("reminder_validate_insert"))
                assertFalse(migratedSchema.containsKey("reminder_validate_update"))

                // Negative control: unguarded table accepts an invalid reminder row that guarded v12 rejects.
                migrated.openHelper.writableDatabase.execSQL(
                    "INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES ('r-unguarded', ?, '   ', NULL, NULL, 'invalid_state')",
                    arrayOf(vehicles[0].id),
                )
                assertEquals(1, migrated.backupDao().reminders(10).size)
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun failedMigrationPreservesOriginalRowsOnReopen() = runBlocking<Unit> {
        val dbName = "robolectric-m108-failed-mig-${UUID.randomUUID()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        try {
            val seeded = createHistoricallyGuardedOrigin(dbName, version = 7)
            val failingMigration7To8 = object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("DELETE FROM entries")
                    throw IllegalStateException("Simulated migration 7->8 failure")
                }
            }
            val failingDb = Room.databaseBuilder(context, VehicleDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, failingMigration7To8)
                .addCallback(reminderConstraints)
                .build()
            try {
                assertThrows(IllegalStateException::class.java) {
                    failingDb.openHelper.writableDatabase
                }
            } finally {
                failingDb.close()
            }

            // Reopen with valid migrations: transaction rollback preserved every original v7 row intact.
            openLatest(dbName).useDatabase { recovered ->
                assertIntegrityAndForeignKeysClean(recovered.openHelper.readableDatabase)
                assertEquals(seeded.vehicles, recovered.backupDao().vehicles(100).associateBy { it.id })
                assertEquals(seeded.entries, recovered.backupDao().entries(100).associateBy { it.id })
                assertEquals(seeded.readings, recovered.backupDao().readings(100).associateBy { it.id })
                assertEquals(seeded.reminders, recovered.backupDao().reminders(100).associateBy { it.id })
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun observeAllReadingsCombinesLinkedAndStandaloneInAscendingChronologicalOrder() = runBlocking<Unit> {
        val vehicleA = vehicles[0]
        val vehicleB = vehicles[1]
        freshDatabase().useDatabase { db ->
            db.vehicleDao().insert(vehicleA)
            db.vehicleDao().insert(vehicleB)
            val ledger = LedgerRepository(db)

            val standaloneEarlyId = UUID.fromString("00000000-0000-0000-0000-000000000001")
            val linkedMidId = UUID.fromString("00000000-0000-0000-0000-000000000002")
            val standaloneMidId = UUID.fromString("00000000-0000-0000-0000-000000000003")
            val sameDayIdB = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000001")
            val sameDayEntryIdA = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001")

            assertEquals(
                EntrySaveResult.Saved,
                ledger.createStandaloneReading(standaloneEarlyId, OdometerInput(vehicleA.id, "2026-11-05", 900L)),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(linkedMidId, 10L, EntryInput(vehicleA.id, "fuel", "2026-11-08", 300_000L, "10"), kilometers = 1_200L),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.createStandaloneReading(standaloneMidId, OdometerInput(vehicleA.id, "2026-11-08", 1_000L)),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.createStandaloneReading(sameDayIdB, OdometerInput(vehicleA.id, "2026-11-10", 1_500L)),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(sameDayEntryIdA, 20L, EntryInput(vehicleA.id, "other", "2026-11-10", 100_000L), kilometers = 1_500L),
            )
            assertEquals(
                EntrySaveResult.Saved,
                ledger.createStandaloneReading(UUID.randomUUID(), OdometerInput(vehicleB.id, "2026-11-01", 50_000L)),
            )

            val allA = ledger.observeAllReadings(vehicleA.id).first()
            assertEquals(allA, db.odometerDao().observeAllForVehicle(vehicleA.id).first())
            assertEquals(5, allA.size)
            assertTrue(allA.all { it.vehicleId == vehicleA.id })
            assertEquals(
                listOf("2026-11-05" to 900L, "2026-11-08" to 1_000L, "2026-11-08" to 1_200L, "2026-11-10" to 1_500L, "2026-11-10" to 1_500L),
                allA.map { it.occurredOn to it.kilometers },
            )
            assertTrue(allA.any { it.entryId == null })
            assertTrue(allA.any { it.entryId != null })
            assertTrue(allA[3].id < allA[4].id)
        }
    }

    @Test
    fun observeAllReadingsReactsToEntryAndStandaloneMutations() = runBlocking<Unit> {
        val vehicleA = vehicles[0]
        freshDatabase().useDatabase { db ->
            db.vehicleDao().insert(vehicleA)
            val ledger = LedgerRepository(db)

            val standaloneId = UUID.randomUUID()
            val entryId = UUID.randomUUID()
            val entryInput = EntryInput(vehicleA.id, "fuel", "2026-11-08", 300_000L, "10")

            assertEquals(EntrySaveResult.Saved, ledger.createStandaloneReading(standaloneId, OdometerInput(vehicleA.id, "2026-11-05", 900L)))
            assertEquals(listOf(900L), ledger.observeAllReadings(vehicleA.id).first().map { it.kilometers })

            assertEquals(EntrySaveResult.Saved, ledger.create(entryId, 10L, entryInput, kilometers = 1_200L))
            assertEquals(listOf(900L, 1_200L), ledger.observeAllReadings(vehicleA.id).first().map { it.kilometers })

            assertEquals(
                EntrySaveResult.Saved,
                ledger.update(entryId, entryInput, org.unishiasy.vehiclelog.data.LinkedReadingEdit.Set(1_250L)),
            )
            assertEquals(listOf(900L, 1_250L), ledger.observeAllReadings(vehicleA.id).first().map { it.kilometers })

            assertEquals(
                EntrySaveResult.Saved,
                ledger.update(entryId, entryInput, org.unishiasy.vehiclelog.data.LinkedReadingEdit.Remove),
            )
            assertEquals(listOf(900L), ledger.observeAllReadings(vehicleA.id).first().map { it.kilometers })

            assertEquals(
                EntrySaveResult.Saved,
                ledger.update(entryId, entryInput, org.unishiasy.vehiclelog.data.LinkedReadingEdit.Set(1_300L)),
            )
            assertEquals(EntrySaveResult.Saved, ledger.deleteEntry(entryId))
            assertEquals(listOf(900L), ledger.observeAllReadings(vehicleA.id).first().map { it.kilometers })

            assertEquals(EntrySaveResult.Saved, ledger.deleteStandaloneReading(standaloneId))
            assertTrue(ledger.observeAllReadings(vehicleA.id).first().isEmpty())
        }
    }

    @Test
    fun observeAllReadingsReturnsEmptyListWhenNoReadingsExist() = runBlocking<Unit> {
        val vehicleA = vehicles[0]
        freshDatabase().useDatabase { db ->
            db.vehicleDao().insert(vehicleA)
            val ledger = LedgerRepository(db)
            assertEquals(
                EntrySaveResult.Saved,
                ledger.create(UUID.randomUUID(), 10L, EntryInput(vehicleA.id, "other", "2026-11-05", 100_000L)),
            )
            assertTrue(ledger.observeAllReadings(vehicleA.id).first().isEmpty())
        }
    }

    private data class SeededOrigin(
        val vehicles: Map<String, VehicleEntity>,
        val entries: Map<String, EntryEntity>,
        val readings: Map<String, OdometerReadingEntity>,
        val reminders: Map<String, ReminderEntity>,
    )

    private fun createHistoricallyGuardedOrigin(name: String, version: Int): SeededOrigin {
        val schemaPath = "${VehicleDatabase::class.java.name}/$version.json"
        val file = listOf(File("schemas/$schemaPath"), File("app/schemas/$schemaPath")).first { it.exists() }
        val schema = JSONObject(file.readText()).getJSONObject("database")

        val seededVehicles = if (version >= 6) {
            listOf(
                vehicles[0],
                vehicles[1].copy(tankCapacityMl = 52_500, photoUri = "content://gallery/v6"),
            )
        } else {
            vehicles
        }

        val seededEntries = if (version >= 2) {
            listOf(
                EntryEntity(
                    id = "entry-fuel-v$version",
                    vehicleId = seededVehicles[0].id,
                    category = "fuel",
                    occurredOn = "2026-03-21",
                    createdAtEpochMillis = 1_794_268_800_000L,
                    notes = "بنزین سوپر",
                    amountRials = 9_007_199_254_740_993L,
                    fuelVolumeMl = 32_450L,
                    stationName = if (version >= 5) "جایگاه آزادی" else null,
                    isFullTank = version >= 5,
                    occurredAtMinute = if (version >= 6) 870 else null,
                    fuelUnitPriceRialsPerLiter = null,
                ),
                EntryEntity(
                    id = "entry-ins-v$version",
                    vehicleId = seededVehicles[1].id,
                    category = "insurance",
                    occurredOn = "2026-03-22",
                    createdAtEpochMillis = 1_794_355_200_000L,
                    notes = null,
                    amountRials = 3_000_001L,
                    fuelVolumeMl = null,
                    policyType = if (version >= 6) "third_party" else null,
                    policyExpiresOn = if (version >= 6) "2027-03-21" else null,
                    policyReminder = version >= 6,
                    policyInsurer = if (version >= 7) "بیمهٔ ایران" else null,
                    fuelUnitPriceRialsPerLiter = null,
                ),
            )
        } else {
            emptyList()
        }

        val seededReadings = if (version >= 3) {
            listOf(
                OdometerReadingEntity(
                    id = "reading-linked-v$version",
                    vehicleId = seededVehicles[0].id,
                    occurredOn = "2026-03-21",
                    kilometers = 42_000L,
                    entryId = "entry-fuel-v$version",
                ),
                OdometerReadingEntity(
                    id = "reading-standalone-v$version",
                    vehicleId = seededVehicles[1].id,
                    occurredOn = "2026-03-20",
                    kilometers = 41_500L,
                    entryId = null,
                ),
            )
        } else {
            emptyList()
        }

        val seededReminders = if (version >= 4) {
            listOf(
                ReminderEntity(
                    id = "rem-date-v$version",
                    vehicleId = seededVehicles[0].id,
                    title = "بیمه شخص ثالث",
                    dueOn = "2027-03-21",
                    dueKilometers = null,
                    state = "active",
                ),
                ReminderEntity(
                    id = "rem-km-v$version",
                    vehicleId = seededVehicles[1].id,
                    title = "تعویض روغن",
                    dueOn = null,
                    dueKilometers = 50_000L,
                    state = "completed",
                ),
            )
        } else {
            emptyList()
        }

        val openHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(version) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            val tables = schema.getJSONArray("entities")
                            for (i in 0 until tables.length()) {
                                val table = tables.getJSONObject(i)
                                val tableName = table.getString("tableName")
                                db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", tableName))
                                val indexes = table.optJSONArray("indices") ?: continue
                                for (j in 0 until indexes.length()) {
                                    db.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                                }
                            }
                            val setupQueries = schema.getJSONArray("setupQueries")
                            for (i in 0 until setupQueries.length()) {
                                db.execSQL(setupQueries.getString(i))
                            }
                            // Match production AppContainer: v4+ origins had reminderConstraints installed onCreate.
                            if (version >= 4) {
                                installReminderConstraints(db)
                            }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )
        openHelper.use { helper ->
            val db = helper.writableDatabase
            for (v in seededVehicles) {
                if (version >= 6) {
                    db.execSQL(
                        "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar, tankCapacityMl, photoUri) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(v.id, v.kind, v.displayLabel, v.catalogKey, v.productionYear, v.productionYearCalendar, v.tankCapacityMl, v.photoUri),
                    )
                } else {
                    db.execSQL(
                        "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar) VALUES (?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(v.id, v.kind, v.displayLabel, v.catalogKey, v.productionYear, v.productionYearCalendar),
                    )
                }
            }
            for (e in seededEntries) {
                when (version) {
                    2, 3, 4 -> db.execSQL(
                        "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(e.id, e.vehicleId, e.category, e.occurredOn, e.createdAtEpochMillis, e.notes, e.amountRials, e.fuelVolumeMl),
                    )
                    5 -> db.execSQL(
                        "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl, station_name, is_full_tank) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(e.id, e.vehicleId, e.category, e.occurredOn, e.createdAtEpochMillis, e.notes, e.amountRials, e.fuelVolumeMl, e.stationName, if (e.isFullTank) 1 else 0),
                    )
                    6 -> db.execSQL(
                        "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl, station_name, is_full_tank, occurredAtMinute, policyType, policyExpiresOn, policyReminder) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(e.id, e.vehicleId, e.category, e.occurredOn, e.createdAtEpochMillis, e.notes, e.amountRials, e.fuelVolumeMl, e.stationName, if (e.isFullTank) 1 else 0, e.occurredAtMinute, e.policyType, e.policyExpiresOn, if (e.policyReminder) 1 else 0),
                    )
                    7 -> db.execSQL(
                        "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl, station_name, is_full_tank, occurredAtMinute, policyType, policyExpiresOn, policyReminder, policyInsurer) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(e.id, e.vehicleId, e.category, e.occurredOn, e.createdAtEpochMillis, e.notes, e.amountRials, e.fuelVolumeMl, e.stationName, if (e.isFullTank) 1 else 0, e.occurredAtMinute, e.policyType, e.policyExpiresOn, if (e.policyReminder) 1 else 0, e.policyInsurer),
                    )
                }
            }
            for (r in seededReadings) {
                db.execSQL(
                    "INSERT INTO odometer_readings (id, vehicleId, occurredOn, kilometers, entryId) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any?>(r.id, r.vehicleId, r.occurredOn, r.kilometers, r.entryId),
                )
            }
            for (rem in seededReminders) {
                db.execSQL(
                    "INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(rem.id, rem.vehicleId, rem.title, rem.dueOn, rem.dueKilometers, rem.state),
                )
            }
        }

        return SeededOrigin(
            vehicles = seededVehicles.associateBy { it.id },
            entries = seededEntries.associateBy { it.id },
            readings = seededReadings.associateBy { it.id },
            reminders = seededReminders.associateBy { it.id },
        )
    }

    private fun assertIntegrityAndForeignKeysClean(db: SupportSQLiteDatabase) {
        db.query("PRAGMA integrity_check").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("ok", cursor.getString(0))
        }
        db.query("PRAGMA foreign_key_check").use { cursor ->
            assertEquals("Expected zero foreign key violations", 0, cursor.count)
        }
    }

    private fun assertReminderTriggerParity(db: SupportSQLiteDatabase, vehicleId: String) {
        val validId = "rem-trigger-probe-${UUID.randomUUID()}"
        db.execSQL(
            "INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES (?, ?, 'سرویس دوره‌ای', '2027-05-01', NULL, 'active')",
            arrayOf(validId, vehicleId),
        )

        fun assertInsertRejected(title: String, dueOn: String?, dueKm: Any?, state: String) {
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL(
                    "INSERT INTO reminders (id, vehicleId, title, dueOn, dueKilometers, state) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf(UUID.randomUUID().toString(), vehicleId, title, dueOn, dueKm, state),
                )
            }
        }

        // INSERT rejections (dual threshold is allowed in v12+, neither threshold is still rejected)
        assertInsertRejected("No threshold", null, null, "active")
        assertInsertRejected("Negative km", null, -1L, "active")
        assertInsertRejected("Non-integer km", null, 12.5, "active")
        assertInsertRejected("Invalid leap day", "2026-02-29", null, "active")
        assertInsertRejected("Zero year", "0000-01-01", null, "active")
        assertInsertRejected("Bad date format", "2026/05/01", null, "active")
        assertInsertRejected("", "2027-05-01", null, "active")
        assertInsertRejected("   ", "2027-05-01", null, "active")
        assertInsertRejected("Bad state", "2027-05-01", null, "pending")

        // UPDATE rejections (dual threshold is allowed in v12+, neither threshold is still rejected)
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET dueOn = NULL, dueKilometers = NULL WHERE id = ?", arrayOf(validId))
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET dueOn = NULL, dueKilometers = -5 WHERE id = ?", arrayOf(validId))
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET dueOn = NULL, dueKilometers = 1.5 WHERE id = ?", arrayOf(validId))
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET dueOn = '2026-02-29' WHERE id = ?", arrayOf(validId))
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET title = '   ' WHERE id = ?", arrayOf(validId))
        }
        assertThrows(SQLiteConstraintException::class.java) {
            db.execSQL("UPDATE reminders SET state = 'unknown' WHERE id = ?", arrayOf(validId))
        }

        // Valid UPDATE succeeds, then clean up probe row
        db.execSQL(
            "UPDATE reminders SET title = 'تعویض فیلتر', state = 'completed' WHERE id = ?",
            arrayOf(validId),
        )
        db.execSQL("DELETE FROM reminders WHERE id = ?", arrayOf(validId))
    }

    private fun freshDatabase() = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(reminderConstraints)
        .build()

    private fun openLatest(name: String) = Room.databaseBuilder(context, VehicleDatabase::class.java, name)
        .allowMainThreadQueries()
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
        .addCallback(reminderConstraints)
        .build()

    @Test
    fun migratesPopulatedV10ToV11AndPersistsNormalizedEntryTags() = runBlocking {
        val dbName = "v10-to-v11-${UUID.randomUUID()}.db"
        try {
            createFixtureFromSchema(dbName, version = 10)
            context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null).use { raw ->
                raw.execSQL(
                    "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar, tankCapacityMl, photoUri) " +
                        "VALUES ('v-10', 'car', 'پژو ۲۰۷', NULL, NULL, NULL, NULL, NULL)",
                )
                raw.execSQL(
                    "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl, station_name, is_full_tank, occurredAtMinute, policyType, policyExpiresOn, policyReminder, policyInsurer, fuelUnitPriceRialsPerLiter, policyNumber, policyDiscountPercent, policyCoverageRials, receipt_photo_uri) " +
                        "VALUES ('e-10', 'v-10', 'repair', '2026-10-01', 1000, 'جلوبندی', 9000000, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, NULL)",
                )
            }
            val db = openLatest(dbName)
            try {
                val migrated = db.ledgerDao().findById("e-10")
                assertEquals("repair", migrated?.category)
                assertEquals(null, migrated?.tags)

                val repo = LedgerRepository(db)
                val entryId = UUID.randomUUID()
                assertEquals(
                    EntrySaveResult.Saved,
                    repo.create(
                        entryId,
                        2_000L,
                        EntryInput("v-10", "fuel", "2026-10-02", 5_000_000L, "30", tags = " سفر , گارانتی , سفر "),
                    ),
                )
                assertEquals("سفر,گارانتی", db.ledgerDao().findById(entryId.toString())?.tags)
                assertEquals(
                    "سفر,گارانتی",
                    db.ledgerDao().observeHistoryForVehicle("v-10").first().first { it.id == entryId.toString() }.tags,
                )
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migratesPopulatedV9ToV10AndSupportsReceiptPhotoLifecycle() = runBlocking {
        val dbName = "v9-to-v10-${UUID.randomUUID()}.db"
        try {
            createFixtureFromSchema(dbName, version = 9)
            context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null).use { raw ->
                raw.execSQL(
                    "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar, tankCapacityMl, photoUri) " +
                        "VALUES ('v-9', 'car', 'پژو ۲۰۷', NULL, NULL, NULL, NULL, NULL)",
                )
                raw.execSQL(
                    "INSERT INTO entries (id, vehicleId, category, occurredOn, createdAtEpochMillis, notes, amountRials, fuelVolumeMl, station_name, is_full_tank, occurredAtMinute, policyType, policyExpiresOn, policyReminder, policyInsurer, fuelUnitPriceRialsPerLiter, policyNumber, policyDiscountPercent, policyCoverageRials) " +
                        "VALUES ('e-9', 'v-9', 'repair', '2026-10-01', 1000, 'لنت ترمز', 12000000, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL)",
                )
            }
            val db = openLatest(dbName)
            try {
                val migrated = db.ledgerDao().findById("e-9")
                assertEquals("repair", migrated?.category)
                assertEquals(12_000_000L, migrated?.amountRials)
                assertEquals(null, migrated?.receiptPhotoUri)

                val obsoletePhotos = mutableListOf<String>()
                val repo = LedgerRepository(db, onManagedPhotoObsolete = { obsoletePhotos.add(it) })
                val photo1 = "app-photo://11111111-1111-1111-1111-111111111111.jpg"
                val photo2 = "app-photo://22222222-2222-2222-2222-222222222222.jpg"
                val entryId = UUID.randomUUID()
                assertEquals(
                    EntrySaveResult.Saved,
                    repo.create(
                        entryId,
                        2_000L,
                        EntryInput("v-9", "oil_change", "2026-10-02", 5_000_000L, receiptPhotoUri = photo1),
                    ),
                )
                assertEquals(photo1, db.ledgerDao().findById(entryId.toString())?.receiptPhotoUri)
                assertEquals(
                    photo1,
                    db.ledgerDao().observeHistoryForVehicle("v-9").first().first { it.id == entryId.toString() }.receiptPhotoUri,
                )

                assertEquals(
                    EntrySaveResult.Saved,
                    repo.update(
                        entryId,
                        EntryInput("v-9", "oil_change", "2026-10-02", 5_000_000L, receiptPhotoUri = photo2),
                    ),
                )
                assertEquals(listOf(photo1), obsoletePhotos)
                assertEquals(photo2, db.ledgerDao().findById(entryId.toString())?.receiptPhotoUri)

                assertEquals(EntrySaveResult.Saved, repo.deleteEntry("v-9", entryId))
                assertEquals(listOf(photo1, photo2), obsoletePhotos)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    private fun createFixtureFromSchema(name: String, version: Int) {
        val schemaPath = "${VehicleDatabase::class.java.name}/$version.json"
        val file = listOf(File("schemas/$schemaPath"), File("app/schemas/$schemaPath")).first { it.exists() }
        val schema = JSONObject(file.readText()).getJSONObject("database")
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { database ->
            val tables = schema.getJSONArray("entities")
            for (i in 0 until tables.length()) {
                val table = tables.getJSONObject(i)
                val tableName = table.getString("tableName")
                database.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", tableName))
                val indexes = table.optJSONArray("indices") ?: continue
                for (j in 0 until indexes.length()) {
                    database.execSQL(indexes.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                }
            }
            val setupQueries = schema.getJSONArray("setupQueries")
            for (i in 0 until setupQueries.length()) {
                database.execSQL(setupQueries.getString(i))
            }
            for (vehicle in vehicles) {
                database.execSQL(
                    "INSERT INTO vehicles (id, kind, displayLabel, catalogKey, productionYear, productionYearCalendar) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(vehicle.id, vehicle.kind, vehicle.displayLabel, vehicle.catalogKey, vehicle.productionYear, vehicle.productionYearCalendar),
                )
            }
            database.version = version
        }
    }

    private fun tableSchemaSql(database: SupportSQLiteDatabase): Map<String, String> {
        val whitespace = Regex("\\s+")
        return database.query(
            "SELECT name, sql FROM sqlite_master WHERE tbl_name IN ('vehicles', 'entries', 'odometer_readings', 'reminders') AND sql IS NOT NULL",
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), cursor.getString(1).replace(whitespace, ""))
                }
            }
        }
    }

    private inline fun <T> VehicleDatabase.useDatabase(block: (VehicleDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }
}
