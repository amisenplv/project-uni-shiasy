package org.unishiasy.vehiclelog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "trips",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicle_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["vehicle_id", "occurred_on"])],
)
data class TripEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "occurred_on") val occurredOn: String,
    val origin: String,
    val destination: String,
    @ColumnInfo(name = "distance_km") val distanceKm: Long,
    val purpose: String,
    @ColumnInfo(name = "estimated_fuel_cost_rials") val estimatedFuelCostRials: Long? = null,
    val notes: String? = null,
    @ColumnInfo(name = "created_at_epoch_millis") val createdAtEpochMillis: Long,
)
