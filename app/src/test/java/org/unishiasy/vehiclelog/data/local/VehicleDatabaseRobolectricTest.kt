package org.unishiasy.vehiclelog.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository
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
                db.execSQL("INSERT INTO reminders VALUES ('r-bad', '${canonicalVehicle.id}', 'Bad', NULL, NULL, 'active')")
            }
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO reminders VALUES ('r-both', '${canonicalVehicle.id}', 'Bad', '2026-03-21', 100, 'active')")
            }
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

    private fun freshDatabase() = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
        .allowMainThreadQueries()
        .addCallback(reminderConstraints)
        .build()

    private fun openLatest(name: String) = Room.databaseBuilder(context, VehicleDatabase::class.java, name)
        .allowMainThreadQueries()
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
        .addCallback(reminderConstraints)
        .build()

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
