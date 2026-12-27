package org.unishiasy.vehiclelog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val displayLabel: String,
    val catalogKey: String? = null,
    val productionYear: Int? = null,
    val productionYearCalendar: String? = null,
    val tankCapacityMl: Long? = null,
    val photoUri: String? = null,
    @ColumnInfo(name = "is_bi_fuel", defaultValue = "0") val isBiFuel: Boolean = false,
)
