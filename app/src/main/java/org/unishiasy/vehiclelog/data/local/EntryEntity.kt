package org.unishiasy.vehiclelog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["vehicleId", "occurredOn"])],
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val category: String,
    val occurredOn: String,
    val createdAtEpochMillis: Long,
    val notes: String?,
    val amountRials: Long?,
    val fuelVolumeMl: Long?,
    @ColumnInfo(name = "station_name") val stationName: String? = null,
    @ColumnInfo(name = "is_full_tank", defaultValue = "0") val isFullTank: Boolean = false,
    val occurredAtMinute: Int? = null,
    val policyType: String? = null,
    val policyExpiresOn: String? = null,
    @ColumnInfo(defaultValue = "0") val policyReminder: Boolean = false,
    val policyInsurer: String? = null,
    val fuelUnitPriceRialsPerLiter: Long? = null,
    val policyNumber: String? = null,
    val policyDiscountPercent: Int? = null,
    val policyCoverageRials: Long? = null,
    @ColumnInfo(name = "receipt_photo_uri") val receiptPhotoUri: String? = null,
    @ColumnInfo(name = "tags") val tags: String? = null,
    @ColumnInfo(name = "income_source") val incomeSource: String? = null,
    @ColumnInfo(name = "work_minutes") val workMinutes: Int? = null,
    @ColumnInfo(name = "trip_count") val tripCount: Int? = null,
    @ColumnInfo(name = "commission_rials") val commissionRials: Long? = null,
    @ColumnInfo(name = "fuel_type") val fuelType: String? = null,
    @ColumnInfo(name = "missed_previous_fill_up", defaultValue = "0") val missedPreviousFillUp: Boolean = false,
)
