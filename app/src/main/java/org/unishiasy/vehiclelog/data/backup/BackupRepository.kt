package org.unishiasy.vehiclelog.data.backup

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.reminders.RestoreNotificationResult

internal enum class BackupOutcome {
    Exported, Restored, RestoredWithNotificationWarning, Wiped, WipedWithNotificationWarning,
    Canceled, LedgerPopulated, TooLarge, UnsupportedFormat, InvalidData, FileUnavailable, StorageFailure,
}

internal data class BackupCapacityWarning(
    val nearLimit: Boolean,
    val estimatedBytes: Long,
    val estimatedJsonValues: Long,
)

internal class BackupRepository(
    private val database: VehicleDatabase,
    private val notifications: ReminderNotifications,
    private val reconcileSchedule: () -> Unit,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val dao = database.backupDao()

    suspend fun estimateCapacityWarning(): BackupCapacityWarning = withContext(Dispatchers.IO) {
        val stats = dao.capacityStats()
        val estimatedJsonValues = 8L +
            stats.vehicleCount * 8L +
            stats.entryCount * 16L +
            stats.readingCount * 6L +
            stats.reminderCount * 9L +
            stats.tripCount * 10L +
            stats.templateCount * 7L
        // Conservative UTF-8 upper bound (2 bytes/char for Persian text + per-row fixed JSON structure).
        val estimatedBytes = 140L +
            stats.vehicleCount * 220L +
            stats.entryCount * 380L +
            stats.readingCount * 160L +
            stats.reminderCount * 220L +
            stats.tripCount * 260L +
            stats.templateCount * 180L +
            stats.totalTextChars * 2L
        val nearLimit = stats.vehicleCount >= (BackupCodec.MAX_VEHICLES * 4) / 5 ||
            stats.entryCount >= (BackupCodec.MAX_ENTRIES * 4) / 5 ||
            stats.readingCount >= (BackupCodec.MAX_READINGS * 4) / 5 ||
            stats.reminderCount >= (BackupCodec.MAX_REMINDERS * 4) / 5 ||
            stats.tripCount >= (BackupCodec.MAX_TRIPS * 4) / 5 ||
            stats.templateCount >= (BackupCodec.MAX_TEMPLATES * 4) / 5 ||
            estimatedJsonValues >= 800_000L ||
            estimatedBytes >= (BackupCodec.MAX_BYTES.toLong() * 4L) / 5L
        BackupCapacityWarning(nearLimit, estimatedBytes, estimatedJsonValues)
    }

    suspend fun export(open: (() -> OutputStream?)?): BackupOutcome {
        if (open == null) return BackupOutcome.Canceled
        return backupOperation {
            val bytes = when (val result = captureSnapshot()) {
                is BackupResult.Success -> result.value
                is BackupResult.Failure -> return@backupOperation result.reason.toOutcome()
            }
            val stream = open() ?: return@backupOperation BackupOutcome.FileUnavailable
            stream.use { it.write(bytes) }
            BackupOutcome.Exported
        }
    }

    suspend fun exportRescue(open: (() -> OutputStream?)?): BackupOutcome {
        if (open == null) return BackupOutcome.Canceled
        return backupOperation {
            val snapshot = database.withTransaction {
                BackupSnapshot(
                    exportedAt = clock.instant(),
                    vehicles = dao.vehicles(BackupRescue.MAX_VEHICLES + 1),
                    entries = dao.entries(BackupRescue.MAX_ENTRIES + 1),
                    readings = dao.readings(BackupRescue.MAX_READINGS + 1),
                    reminders = dao.reminders(BackupRescue.MAX_REMINDERS + 1),
                    trips = dao.trips(BackupRescue.MAX_TRIPS + 1),
                    templates = dao.templates(BackupRescue.MAX_TEMPLATES + 1),
                )
            }
            when (val validation = BackupRescue.validate(snapshot)) {
                is BackupResult.Failure -> return@backupOperation validation.reason.toOutcome()
                is BackupResult.Success -> Unit
            }
            val stream = open() ?: return@backupOperation BackupOutcome.FileUnavailable
            stream.use { out ->
                when (val result = BackupRescue.encodeStream(snapshot, out)) {
                    is BackupResult.Success -> BackupOutcome.Exported
                    is BackupResult.Failure -> result.reason.toOutcome()
                }
            }
        }
    }

    internal suspend fun captureSnapshot(): BackupResult<ByteArray> = withContext(Dispatchers.IO) {
        val snapshot = database.withTransaction {
            BackupSnapshot(
                exportedAt = clock.instant(),
                vehicles = dao.vehicles(BackupCodec.MAX_VEHICLES + 1),
                entries = dao.entries(BackupCodec.MAX_ENTRIES + 1),
                readings = dao.readings(BackupCodec.MAX_READINGS + 1),
                reminders = dao.reminders(BackupCodec.MAX_REMINDERS + 1),
                trips = dao.trips(BackupCodec.MAX_TRIPS + 1),
                templates = dao.templates(BackupCodec.MAX_TEMPLATES + 1),
            )
        }
        BackupCodec.encode(snapshot)
    }

    internal suspend fun bindIfEmpty(bind: () -> Unit): Boolean = database.withTransaction {
        if (!dao.isEmpty()) return@withTransaction false
        bind()
        true
    }

    suspend fun restore(open: (() -> InputStream?)?): BackupOutcome {
        if (open == null) return BackupOutcome.Canceled
        return backupOperation {
            if (!dao.isEmpty()) return@backupOperation BackupOutcome.LedgerPopulated
            val stream = open() ?: return@backupOperation BackupOutcome.FileUnavailable
            val buffered = stream.buffered(8192)
            buffered.use { input ->
                input.mark(2)
                val b0 = input.read()
                val b1 = input.read()
                input.reset()
                if (b0 == 0x1F && b1 == 0x8B) {
                    val snapshot = when (val result = BackupRescue.decodeStream(input)) {
                        is BackupResult.Success -> result.value
                        is BackupResult.Failure -> return@backupOperation result.reason.toOutcome()
                    }
                    restoreSnapshot(snapshot)
                } else {
                    val bytes = input.readBackupBytes()
                        ?: return@backupOperation BackupOutcome.TooLarge
                    restoreBytes(bytes)
                }
            }
        }
    }

    internal suspend fun isEmpty(): Boolean = withContext(Dispatchers.IO) { dao.isEmpty() }

    internal suspend fun restoreBytes(
        bytes: ByteArray,
        verifyRemote: suspend () -> Unit = {},
        verifyLocal: () -> Unit = {},
    ): BackupOutcome = backupOperation {
        val snapshot = when (val result = BackupCodec.decode(bytes)) {
            is BackupResult.Success -> result.value
            is BackupResult.Failure -> return@backupOperation result.reason.toOutcome()
        }
        restoreSnapshot(snapshot, verifyRemote, verifyLocal)
    }

    suspend fun wipeAllLocalData(
        onAfterDbWipe: () -> Unit = {},
    ): BackupOutcome = backupOperation {
        val result = notifications.clearAllAndReset(reconcileSchedule) {
            database.withTransaction {
                dao.deleteAllReadings()
                dao.deleteAllReminders()
                dao.deleteAllEntries()
                // trips holds an FK RESTRICT to vehicles: deleting vehicles
                // first fails whenever any trip exists. Templates have no FK
                // but are user data, so a full wipe must clear them too.
                dao.deleteAllTrips()
                dao.deleteAllTemplates()
                dao.deleteAllVehicles()
            }
            onAfterDbWipe()
        }
        when (result) {
            RestoreNotificationResult.CleanupFailed -> BackupOutcome.WipedWithNotificationWarning
            RestoreNotificationResult.Reset, RestoreNotificationResult.LedgerPopulated -> BackupOutcome.Wiped
        }
    }

    private suspend fun restoreSnapshot(
        snapshot: BackupSnapshot,
        verifyRemote: suspend () -> Unit = {},
        verifyLocal: () -> Unit = {},
    ): BackupOutcome {
        verifyRemote()
        currentCoroutineContext().ensureActive()
        return when (notifications.restoreAndReset(reconcileSchedule) {
            database.withTransaction {
                verifyLocal()
                if (!dao.isEmpty()) return@withTransaction false
                snapshot.vehicles.forEach { database.vehicleDao().insert(it) }
                snapshot.entries.forEach { database.ledgerDao().insert(it) }
                snapshot.readings.forEach { database.odometerDao().insert(it) }
                snapshot.reminders.forEach { database.reminderDao().insert(it) }
                snapshot.trips.forEach { database.tripDao().upsert(it) }
                snapshot.templates.forEach { database.entryTemplateDao().insert(it) }
                true
            }
        }) {
            RestoreNotificationResult.LedgerPopulated -> BackupOutcome.LedgerPopulated
            RestoreNotificationResult.CleanupFailed -> BackupOutcome.RestoredWithNotificationWarning
            RestoreNotificationResult.Reset -> BackupOutcome.Restored
        }
    }

    private suspend fun backupOperation(operation: suspend () -> BackupOutcome): BackupOutcome =
        withContext(Dispatchers.IO) {
            try {
                operation()
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: SQLiteException) {
                BackupOutcome.StorageFailure
            } catch (_: IllegalStateException) {
                BackupOutcome.StorageFailure
            } catch (_: IOException) {
                BackupOutcome.FileUnavailable
            } catch (_: SecurityException) {
                BackupOutcome.FileUnavailable
            } catch (_: IllegalArgumentException) {
                BackupOutcome.FileUnavailable
            }
        }
}

private fun BackupError.toOutcome(): BackupOutcome = when (this) {
    BackupError.SizeLimit, BackupError.CollectionLimit -> BackupOutcome.TooLarge
    BackupError.UnsupportedVersion, BackupError.UnsupportedCurrency -> BackupOutcome.UnsupportedFormat
    else -> BackupOutcome.InvalidData
}
