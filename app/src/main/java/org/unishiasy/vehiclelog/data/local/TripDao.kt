package org.unishiasy.vehiclelog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TripDao {
    @Query(
        """
        SELECT * FROM trips
        WHERE vehicle_id = :vehicleId
        ORDER BY occurred_on DESC, created_at_epoch_millis DESC, id ASC
        """,
    )
    fun observeForVehicle(vehicleId: String): Flow<List<TripEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM trips WHERE vehicle_id = :vehicleId")
    suspend fun deleteAllForVehicle(vehicleId: String): Int
}
