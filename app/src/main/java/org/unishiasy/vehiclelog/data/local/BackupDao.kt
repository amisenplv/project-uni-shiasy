package org.unishiasy.vehiclelog.data.local

import androidx.room.Dao
import androidx.room.Query

@Dao
internal interface BackupDao {
    @Query("""
        SELECT NOT EXISTS (SELECT 1 FROM vehicles)
           AND NOT EXISTS (SELECT 1 FROM entries)
           AND NOT EXISTS (SELECT 1 FROM odometer_readings)
           AND NOT EXISTS (SELECT 1 FROM reminders)
           AND NOT EXISTS (SELECT 1 FROM trips)
           AND NOT EXISTS (SELECT 1 FROM entry_templates)
    """)
    suspend fun isEmpty(): Boolean

    @Query("SELECT * FROM vehicles LIMIT :limit")
    suspend fun vehicles(limit: Int): List<VehicleEntity>

    @Query("SELECT * FROM entries LIMIT :limit")
    suspend fun entries(limit: Int): List<EntryEntity>

    @Query("SELECT * FROM odometer_readings LIMIT :limit")
    suspend fun readings(limit: Int): List<OdometerReadingEntity>

    @Query("SELECT * FROM reminders LIMIT :limit")
    suspend fun reminders(limit: Int): List<ReminderEntity>

    @Query("SELECT * FROM trips LIMIT :limit")
    suspend fun trips(limit: Int): List<TripEntity>

    @Query("SELECT * FROM entry_templates LIMIT :limit")
    suspend fun templates(limit: Int): List<EntryTemplateEntity>

    @Query("""
        SELECT
            (SELECT COUNT(*) FROM vehicles) AS vehicleCount,
            (SELECT COUNT(*) FROM entries) AS entryCount,
            (SELECT COUNT(*) FROM odometer_readings) AS readingCount,
            (SELECT COUNT(*) FROM reminders) AS reminderCount,
            (SELECT COUNT(*) FROM trips) AS tripCount,
            (SELECT COUNT(*) FROM entry_templates) AS templateCount,
            (SELECT COALESCE(SUM(LENGTH(displayLabel) + COALESCE(LENGTH(catalogKey), 0)), 0) FROM vehicles) +
            (SELECT COALESCE(SUM(COALESCE(LENGTH(notes), 0) + COALESCE(LENGTH(station_name), 0) + COALESCE(LENGTH(policyInsurer), 0) + COALESCE(LENGTH(policyNumber), 0)), 0) FROM entries) +
            (SELECT COALESCE(SUM(LENGTH(title)), 0) FROM reminders) +
            (SELECT COALESCE(SUM(LENGTH(origin) + LENGTH(destination) + COALESCE(LENGTH(notes), 0)), 0) FROM trips) +
            (SELECT COALESCE(SUM(LENGTH(title) + COALESCE(LENGTH(notes), 0) + COALESCE(LENGTH(tags), 0)), 0) FROM entry_templates) AS totalTextChars
    """)
    suspend fun capacityStats(): BackupCapacityStats

    @Query("SELECT photoUri FROM vehicles WHERE photoUri IS NOT NULL")
    suspend fun allVehiclePhotoUris(): List<String>

    @Query("DELETE FROM odometer_readings")
    suspend fun deleteAllReadings()

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()

    @Query("DELETE FROM entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()

    @Query("DELETE FROM entry_templates")
    suspend fun deleteAllTemplates()

    @Query("DELETE FROM vehicles")
    suspend fun deleteAllVehicles()
}

internal data class BackupCapacityStats(
    val vehicleCount: Int,
    val entryCount: Int,
    val readingCount: Int,
    val reminderCount: Int,
    val tripCount: Int = 0,
    val templateCount: Int = 0,
    val totalTextChars: Long,
)
