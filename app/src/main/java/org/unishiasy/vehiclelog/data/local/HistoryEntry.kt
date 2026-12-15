package org.unishiasy.vehiclelog.data.local

data class HistoryEntry(
    val id: String,
    val vehicleId: String,
    val category: String,
    val occurredOn: String,
    val createdAtEpochMillis: Long,
    val notes: String?,
    val amountRials: Long?,
    val fuelVolumeMl: Long?,
    val linkedOdometerKm: Long?,
    val stationName: String? = null,
    val isFullTank: Boolean = false,
    val occurredAtMinute: Int? = null,
    val policyType: String? = null,
    val policyExpiresOn: String? = null,
    val policyReminder: Boolean = false,
    val policyInsurer: String? = null,
    val fuelUnitPriceRialsPerLiter: Long? = null,
    val policyNumber: String? = null,
    val policyDiscountPercent: Int? = null,
    val policyCoverageRials: Long? = null,
)
