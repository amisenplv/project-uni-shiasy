package org.unishiasy.vehiclelog.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

internal data class ActiveReminderContext(
    @Embedded val reminder: ReminderEntity,
    val vehicleLabel: String,
    val currentMileageKm: Long?,
)

@Dao
internal interface ReminderDao {
    @Insert
    suspend fun insert(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id AND vehicleId = :vehicleId")
    suspend fun deletePolicyReminder(id: String, vehicleId: String)

    @Query("SELECT id FROM reminders WHERE vehicleId = :vehicleId")
    suspend fun idsForVehicle(vehicleId: String): List<String>

    @Query("DELETE FROM reminders WHERE vehicleId = :vehicleId")
    suspend fun deleteAllForVehicle(vehicleId: String): Int

    @Query("SELECT * FROM reminders WHERE vehicleId = :vehicleId ORDER BY id")
    fun observeForVehicle(vehicleId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE state = 'active' AND dueOn IS NOT NULL ORDER BY dueOn, id")
    suspend fun activeDateReminders(): List<ReminderEntity>

    @Query("""
        SELECT
            reminders.*,
            vehicles.displayLabel AS vehicleLabel,
            (
                SELECT odometer_readings.kilometers
                FROM odometer_readings
                WHERE odometer_readings.vehicleId = reminders.vehicleId
                ORDER BY odometer_readings.occurredOn DESC, odometer_readings.kilometers DESC
                LIMIT 1
            ) AS currentMileageKm
        FROM reminders
        INNER JOIN vehicles ON vehicles.id = reminders.vehicleId
        WHERE reminders.state = 'active'
        ORDER BY reminders.dueOn, reminders.dueKilometers, reminders.id
    """)
    suspend fun activeRemindersWithContext(): List<ActiveReminderContext>

    @Query("SELECT * FROM reminders WHERE vehicleId = :vehicleId AND id = :id LIMIT 1")
    suspend fun findById(vehicleId: String, id: String): ReminderEntity?

    @Query("UPDATE reminders SET state = :state WHERE vehicleId = :vehicleId AND id = :id AND state = 'active'")
    suspend fun finish(vehicleId: String, id: String, state: String): Int

    @Query(
        "UPDATE reminders SET title = :title, dueOn = :dueOn, dueKilometers = :dueKilometers, " +
            "repeat_interval_months = :repeatIntervalMonths, repeat_interval_km = :repeatIntervalKm " +
            "WHERE vehicleId = :vehicleId AND id = :id AND state = 'active'",
    )
    suspend fun updateActive(
        vehicleId: String,
        id: String,
        title: String,
        dueOn: String?,
        dueKilometers: Long?,
        repeatIntervalMonths: Int? = null,
        repeatIntervalKm: Long? = null,
    ): Int
}
