package org.unishiasy.vehiclelog

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.backup.BackupRepository
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalog
import org.unishiasy.vehiclelog.data.cloud.CloudRepository
import org.unishiasy.vehiclelog.data.cloud.KeystoreCloudStore
import org.unishiasy.vehiclelog.data.cloud.LocalCloudApi
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalogLoader
import org.unishiasy.vehiclelog.data.export.ReportExportRepository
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
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.data.local.reminderConstraints
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import org.unishiasy.vehiclelog.reminders.ReminderScheduling

// Set an exact bundled asset path here only after its redistribution is approved.
private val approvedCatalogAsset: String? = "vehicle_catalog_ir.json"

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    private val database by lazy {
        Room.databaseBuilder(applicationContext, VehicleDatabase::class.java, "vehicle-ledger.db")
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14,
            )
            .addCallback(reminderConstraints)
            .build()
    }

    val appearancePreferences by lazy { org.unishiasy.vehiclelog.ui.settings.AppearancePreferences(applicationContext) }
    val backupPreferences by lazy { org.unishiasy.vehiclelog.ui.settings.BackupPreferences(applicationContext) }
    val budgetPreferences by lazy { org.unishiasy.vehiclelog.ui.settings.BudgetPreferences(applicationContext) }
    val reminderPreferences by lazy { org.unishiasy.vehiclelog.ui.settings.ReminderPreferences(applicationContext) }
    val selectedVehiclePreferences by lazy { org.unishiasy.vehiclelog.ui.home.SelectedVehiclePreferences(applicationContext) }
    val vehicleRepository by lazy {
        VehicleRepository(
            dao = database.vehicleDao(),
            onManagedPhotoObsolete = { uri ->
                org.unishiasy.vehiclelog.data.VehiclePhotoStorage.deleteManagedPhoto(applicationContext, uri)
            },
            deleteTransaction = { vehicleId ->
                database.withTransaction {
                    val existing = database.vehicleDao().findById(vehicleId)
                        ?: return@withTransaction org.unishiasy.vehiclelog.data.VehicleDeletionData(deleted = false)
                    val reminderIds = database.reminderDao().idsForVehicle(vehicleId)
                    val receiptPhotoUris = database.ledgerDao().receiptPhotoUrisForVehicle(vehicleId)
                    database.odometerDao().deleteAllForVehicle(vehicleId)
                    database.reminderDao().deleteAllForVehicle(vehicleId)
                    database.tripDao().deleteAllForVehicle(vehicleId)
                    database.ledgerDao().deleteAllForVehicle(vehicleId)
                    val rows = database.vehicleDao().deleteById(vehicleId)
                    if (rows > 0) {
                        receiptPhotoUris.forEach { uri ->
                            org.unishiasy.vehiclelog.data.VehiclePhotoStorage.deleteManagedPhoto(applicationContext, uri)
                        }
                    }
                    org.unishiasy.vehiclelog.data.VehicleDeletionData(
                        deleted = rows > 0,
                        photoUri = existing.photoUri,
                        reminderIds = reminderIds,
                    )
                }
            },
            onVehicleRemindersDeleted = { reminderIds ->
                reminderNotifications.clearForReminders(reminderIds)
                reconcileReminderSchedule()
            },
        )
    }
    val ledgerRepository by lazy {
        LedgerRepository(
            database,
            mutatePolicyReminder = { id, mutate -> reminderNotifications.updateAndResetDelivery(id, mutate) },
            onPolicyReminderChanged = ::reconcileReminderSchedule,
            onManagedPhotoObsolete = { uri ->
                org.unishiasy.vehiclelog.data.VehiclePhotoStorage.deleteManagedPhoto(applicationContext, uri)
            },
            appLanguage = { appearancePreferences.appLanguage.value },
        )
    }
    val tripRepository by lazy {
        org.unishiasy.vehiclelog.data.TripRepository(database)
    }
    val reminderRepository: ReminderRepository by lazy {
        ReminderRepository(
            database,
            ledgerRepository,
            onDateCreated = { if (reminderNotifications.optedIn()) reconcileReminderSchedule() },
            finishWithCleanup = { id, finish -> reminderNotifications.finishAndCancel(id, finish) },
            updateWithCleanup = { id, update -> reminderNotifications.updateAndResetDelivery(id, update) },
            calendarProvider = { appearancePreferences.calendarSystem.value },
        )
    }
    internal val reminderNotifications: ReminderNotifications by lazy {
        ReminderNotifications(
            context = applicationContext,
            activeDateReminders = reminderRepository::activeDateReminders,
            onPreferenceChanged = ::reconcileReminderSchedule,
            activeRemindersWithContext = reminderRepository::activeRemindersWithContext,
            thresholdsProvider = { reminderPreferences.thresholds.value },
        )
    }
    internal val backupRepository by lazy {
        BackupRepository(database, reminderNotifications, ::reconcileReminderSchedule)
    }
    internal val reportExportRepository by lazy {
        ReportExportRepository(
            context = applicationContext,
            vehicleRepository = vehicleRepository,
            ledgerRepository = ledgerRepository,
        )
    }
    internal val cloudRepository by lazy {
        if (BuildConfig.LOCAL_CLOUD_ENABLED) {
            CloudRepository(
                LocalCloudApi(), KeystoreCloudStore(applicationContext),
                backupRepository::captureSnapshot, backupRepository::bindIfEmpty,
                backup = backupRepository,
            )
        } else null
    }
    private val reminderScheduling by lazy { ReminderScheduling(applicationContext) }

    internal fun reconcileReminderSchedule() {
        try {
            reminderScheduling.update(reminderNotifications.optedIn())
        } catch (_: IllegalStateException) {
            if (BuildConfig.DEBUG) {
                Log.w("ReminderScheduling", "WorkManager unavailable for reminder reconciliation")
            }
        }
    }

    internal suspend fun loadVehicleCatalog(): VehicleCatalog? = withContext(Dispatchers.IO) {
        VehicleCatalogLoader.loadIfAvailable(approvedCatalogAsset) { path ->
            applicationContext.assets.open(path).bufferedReader(Charsets.UTF_8)
        }
    }
}
