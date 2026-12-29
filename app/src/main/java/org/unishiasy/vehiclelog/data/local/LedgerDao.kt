package org.unishiasy.vehiclelog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface LedgerDao {
    @Query("""
        SELECT
            entries.id,
            entries.vehicleId,
            entries.category,
            entries.occurredOn,
            entries.createdAtEpochMillis,
            entries.notes,
            entries.amountRials,
            entries.fuelVolumeMl,
            entries.station_name AS stationName,
            entries.is_full_tank AS isFullTank,
            entries.occurredAtMinute,
            entries.policyType,
            entries.policyExpiresOn,
            entries.policyReminder,
            entries.policyInsurer,
            entries.fuelUnitPriceRialsPerLiter,
            entries.policyNumber,
            entries.policyDiscountPercent,
            entries.policyCoverageRials,
            entries.receipt_photo_uri AS receiptPhotoUri,
            entries.tags,
            entries.income_source AS incomeSource,
            entries.work_minutes AS workMinutes,
            entries.trip_count AS tripCount,
            entries.commission_rials AS commissionRials,
            entries.fuel_type AS fuelType,
            entries.missed_previous_fill_up AS missedPreviousFillUp,
            odometer_readings.kilometers AS linkedOdometerKm
        FROM entries
        LEFT JOIN odometer_readings ON odometer_readings.entryId = entries.id
        WHERE entries.vehicleId = :vehicleId
        ORDER BY entries.occurredOn DESC, entries.occurredAtMinute DESC, entries.createdAtEpochMillis DESC, entries.id ASC
    """)
    fun observeHistoryForVehicle(vehicleId: String): Flow<List<HistoryEntry>>

    @Query("""
        SELECT * FROM entries WHERE vehicleId = :vehicleId
        ORDER BY occurredOn DESC, createdAtEpochMillis DESC, id ASC
    """)
    fun observeForVehicle(vehicleId: String): Flow<List<EntryEntity>>

    @Query("""
        SELECT * FROM entries WHERE vehicleId = :vehicleId
        ORDER BY occurredOn DESC, createdAtEpochMillis DESC, id ASC LIMIT 5
    """)
    fun observeRecentForVehicle(vehicleId: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun findById(id: String): EntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: EntryEntity)

    @Query("""
        UPDATE entries SET vehicleId = :vehicleId, category = :category, occurredOn = :occurredOn,
            notes = :notes, amountRials = :amountRials, fuelVolumeMl = :fuelVolumeMl,
            station_name = :stationName, is_full_tank = :isFullTank, occurredAtMinute = :occurredAtMinute,
            policyType = :policyType, policyExpiresOn = :policyExpiresOn, policyReminder = :policyReminder,
            policyInsurer = :policyInsurer, fuelUnitPriceRialsPerLiter = :fuelUnitPriceRialsPerLiter,
            policyNumber = :policyNumber, policyDiscountPercent = :policyDiscountPercent,
            policyCoverageRials = :policyCoverageRials, receipt_photo_uri = :receiptPhotoUri,
            tags = :tags, income_source = :incomeSource, work_minutes = :workMinutes,
            trip_count = :tripCount, commission_rials = :commissionRials,
            fuel_type = :fuelType, missed_previous_fill_up = :missedPreviousFillUp
        WHERE id = :id
    """)
    suspend fun update(
        id: String,
        vehicleId: String,
        category: String,
        occurredOn: String,
        notes: String?,
        amountRials: Long?,
        fuelVolumeMl: Long?,
        stationName: String? = null,
        isFullTank: Boolean = false,
        occurredAtMinute: Int? = null,
        policyType: String? = null,
        policyExpiresOn: String? = null,
        policyReminder: Boolean = false,
        policyInsurer: String? = null,
        fuelUnitPriceRialsPerLiter: Long? = null,
        policyNumber: String? = null,
        policyDiscountPercent: Int? = null,
        policyCoverageRials: Long? = null,
        receiptPhotoUri: String? = null,
        tags: String? = null,
        incomeSource: String? = null,
        workMinutes: Int? = null,
        tripCount: Int? = null,
        commissionRials: Long? = null,
        fuelType: String? = null,
        missedPreviousFillUp: Boolean = false,
    ): Int

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun delete(id: String): Int

    @Query("DELETE FROM entries WHERE id = :id AND vehicleId = :vehicleId")
    suspend fun deleteForVehicle(id: String, vehicleId: String): Int

    @Query("DELETE FROM entries WHERE vehicleId = :vehicleId")
    suspend fun deleteAllForVehicle(vehicleId: String): Int

    @Query("SELECT receipt_photo_uri FROM entries WHERE vehicleId = :vehicleId AND receipt_photo_uri IS NOT NULL")
    suspend fun receiptPhotoUrisForVehicle(vehicleId: String): List<String>

    @Query("""
        SELECT DISTINCT TRIM(station_name) FROM entries
        WHERE vehicleId = :vehicleId AND category = :category
          AND station_name IS NOT NULL AND TRIM(station_name) != ''
        ORDER BY occurredOn DESC, occurredAtMinute DESC, createdAtEpochMillis DESC
        LIMIT :limit
    """)
    suspend fun recentStationNames(vehicleId: String, category: String, limit: Int = 6): List<String>

    @Query("""
        SELECT fuelUnitPriceRialsPerLiter, amountRials, fuelVolumeMl FROM entries
        WHERE vehicleId = :vehicleId AND category = 'fuel'
          AND (fuelUnitPriceRialsPerLiter IS NOT NULL OR (amountRials > 0 AND fuelVolumeMl > 0))
        ORDER BY occurredOn DESC, occurredAtMinute DESC, createdAtEpochMillis DESC
        LIMIT 1
    """)
    suspend fun latestFuelPriceRow(vehicleId: String): LatestFuelPriceRow?

    @Query("""
        SELECT fuelUnitPriceRialsPerLiter, amountRials, fuelVolumeMl FROM entries
        WHERE vehicleId = :vehicleId AND category = 'fuel' AND COALESCE(fuel_type, 'regular') = :fuelType
          AND (fuelUnitPriceRialsPerLiter IS NOT NULL OR (amountRials > 0 AND fuelVolumeMl > 0))
        ORDER BY occurredOn DESC, occurredAtMinute DESC, createdAtEpochMillis DESC
        LIMIT 1
    """)
    suspend fun latestFuelPriceRowByType(vehicleId: String, fuelType: String): LatestFuelPriceRow?
}

internal data class LatestFuelPriceRow(
    val fuelUnitPriceRialsPerLiter: Long?,
    val amountRials: Long?,
    val fuelVolumeMl: Long?,
)
