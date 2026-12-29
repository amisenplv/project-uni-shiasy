package org.unishiasy.vehiclelog.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import java.util.UUID
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

enum class EntrySaveResult {
    Saved,
    NotFound,
    InvalidCategory,
    InvalidOccurrenceDate,
    InvalidAmount,
    InvalidFuelVolume,
    InvalidFuelUnitPrice,
    InvalidKilometers,
    MileageConflict,
    ReadingRequiresVehicleConfirmation,
    ConstraintViolation,
    StorageFailure,
}

private val unpricedServiceCategories = setOf("oil_change", "repair", "parts")
private val serviceReminderCategories = unpricedServiceCategories + setOf("wash", "other")
private val categories = unpricedServiceCategories + setOf("fuel", "insurance", "wash", "other", "income")

internal fun allowsUnpricedEntry(category: String): Boolean = category in unpricedServiceCategories
internal fun isKnownEntryCategory(category: String): Boolean = category in categories

data class EntryWithReading(val entry: EntryEntity, val reading: OdometerReadingEntity?)

class LedgerRepository internal constructor(
    private val database: VehicleDatabase,
    private val mutatePolicyReminder: suspend (UUID, suspend () -> Int) -> Int = { _, mutate -> mutate() },
    private val onPolicyReminderChanged: () -> Unit = {},
    private val gateWrite: suspend () -> Unit = {},
    private val onManagedPhotoObsolete: (String) -> Unit = {},
    private val appLanguage: () -> org.unishiasy.vehiclelog.ui.settings.AppLanguage = {
        org.unishiasy.vehiclelog.ui.settings.AppLanguage.PERSIAN
    },
) {
    private val dao = database.ledgerDao()
    private val reminders = database.reminderDao()
    private val readings = database.odometerDao()

    fun observeForVehicle(vehicleId: String): Flow<List<EntryEntity>> = dao.observeForVehicle(vehicleId)

    internal fun observeMonthlyReport(
        vehicleId: String,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): Flow<VehicleMonthlyReport> =
        observeForVehicle(vehicleId)
            .map { calculateMonthlyReport(vehicleId, it, calendarSystem) }
            .flowOn(Dispatchers.Default)

    internal fun observeRecentForVehicle(vehicleId: String): Flow<List<EntryEntity>> = dao.observeRecentForVehicle(vehicleId)

    fun observeHistoryForVehicle(vehicleId: String): Flow<List<HistoryEntry>> = dao.observeHistoryForVehicle(vehicleId)

    suspend fun findById(id: UUID): EntryEntity? = dao.findById(id.toString())

    suspend fun findWithReading(id: UUID): EntryWithReading? = database.withTransaction {
        val entry = dao.findById(id.toString()) ?: return@withTransaction null
        EntryWithReading(entry, readings.findForEntry(entry.id))
    }

    suspend fun findReadingById(id: UUID): OdometerReadingEntity? = readings.findById(id.toString())

    fun observeCurrentMileage(vehicleId: String): Flow<Long?> = readings.observeCurrentMileage(vehicleId)

    fun observeStandaloneReadings(vehicleId: String): Flow<List<OdometerReadingEntity>> =
        readings.observeStandaloneForVehicle(vehicleId)

    fun observeAllReadings(vehicleId: String): Flow<List<OdometerReadingEntity>> =
        readings.observeAllForVehicle(vehicleId)

    suspend fun recentStationNames(vehicleId: String, category: String, limit: Int = 6): List<String> =
        try {
            dao.recentStationNames(vehicleId, category, limit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }

    suspend fun latestFuelUnitPriceRialsPerLiter(vehicleId: String, fuelType: String? = null): Long? =
        try {
            val row = if (fuelType != null) {
                dao.latestFuelPriceRowByType(vehicleId, fuelType)
            } else {
                dao.latestFuelPriceRow(vehicleId)
            } ?: return null
            org.unishiasy.vehiclelog.domain.Money.effectiveFuelUnitPriceRialsPerLiter(
                explicitUnitPriceRialsPerLiter = row.fuelUnitPriceRialsPerLiter,
                amountRials = row.amountRials,
                fuelVolumeMl = row.fuelVolumeMl,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            null
        } catch (_: IllegalStateException) {
            null
        }

    suspend fun create(
        id: UUID,
        createdAtEpochMillis: Long,
        input: EntryInput,
        kilometers: Long? = null,
        serviceReminder: ReminderInput? = null,
        serviceReminderId: UUID = UUID.randomUUID(),
    ): EntrySaveResult {
        if (serviceReminder != null && (input.category !in serviceReminderCategories || !serviceReminder.isValid())) {
            return EntrySaveResult.ConstraintViolation
        }
        var insertedDateServiceReminder = false
        val result = saveEntry(id, input) { notes, fuelVolumeMl ->
            val entry = EntryEntity(
                id = id.toString(),
                vehicleId = input.vehicleId,
                category = input.category,
                occurredOn = input.occurredOn,
                createdAtEpochMillis = createdAtEpochMillis,
                notes = notes,
                amountRials = input.amountRials,
                fuelVolumeMl = fuelVolumeMl,
                stationName = input.stationName?.trim()?.takeIf { it.isNotBlank() },
                isFullTank = input.isFullTank,
                occurredAtMinute = input.occurredAtMinute,
                policyType = input.policyType,
                policyExpiresOn = input.policyExpiresOn,
                policyReminder = input.policyReminder,
                policyInsurer = input.policyInsurer?.trim()?.takeIf { it.isNotEmpty() },
                fuelUnitPriceRialsPerLiter = input.fuelUnitPriceRialsPerLiter,
                policyNumber = input.policyNumber?.trim()?.takeIf { it.isNotEmpty() },
                policyDiscountPercent = input.policyDiscountPercent,
                policyCoverageRials = input.policyCoverageRials,
                receiptPhotoUri = input.receiptPhotoUri?.trim()?.takeIf { VehiclePhotoStorage.isValidPhotoUri(it) },
                tags = normalizeEntryTags(input.tags),
                incomeSource = if (input.category == "income") input.incomeSource?.takeIf { it in INCOME_SOURCE_KEYS } else null,
                workMinutes = if (input.category == "income") input.workMinutes?.takeIf { it in 1..1440 } else null,
                tripCount = if (input.category == "income") input.tripCount?.takeIf { it in 1..500 } else null,
                commissionRials = if (input.category == "income") input.commissionRials?.takeIf { it >= 0L } else null,
                fuelType = if (input.category == "fuel") input.fuelType?.takeIf { it in FUEL_TYPE_KEYS } else null,
                missedPreviousFillUp = input.category == "fuel" && input.missedPreviousFillUp,
            )
            val existing = dao.findById(entry.id)
            if (existing != null) {
                val existingReading = readings.findForEntry(entry.id)
                val sameReading = if (existingReading == null) {
                    kilometers == null
                } else {
                    kilometers != null && existingReading == linkedReading(entry.id, input, kilometers, existingReading.id)
                }
                return@saveEntry if (existing == entry && sameReading) {
                    EntrySaveResult.Saved
                } else {
                    EntrySaveResult.ConstraintViolation
                }
            }

            val reading = kilometers?.let { linkedReading(entry.id, input, it) }
            if (reading != null) {
                readingError(reading)?.let { return@saveEntry it }
            }
            dao.insert(entry)
            reading?.let { readings.insert(it) }
            syncPolicyReminder(id, null, input)
            if (serviceReminder != null) {
                reminders.insert(
                    ReminderEntity(
                        id = serviceReminderId.toString(),
                        vehicleId = input.vehicleId,
                        title = serviceReminder.title.trim(),
                        dueOn = serviceReminder.dueOn,
                        dueKilometers = serviceReminder.dueKilometers,
                        state = ReminderState.Active.key,
                    ),
                )
                if (serviceReminder.dueOn != null) {
                    insertedDateServiceReminder = true
                }
            }
            EntrySaveResult.Saved
        }
        if (result == EntrySaveResult.Saved && (insertedDateServiceReminder || kilometers != null)) {
            onPolicyReminderChanged()
        }
        return result
    }

    suspend fun update(
        id: UUID,
        input: EntryInput,
        readingEdit: LinkedReadingEdit = LinkedReadingEdit.Keep,
    ): EntrySaveResult {
        var obsoletePhoto: String? = null
        val result = saveEntry(id, input) { notes, fuelVolumeMl ->
        val entryId = id.toString()
        val existing = dao.findById(entryId) ?: return@saveEntry EntrySaveResult.NotFound
        val existingReading = readings.findForEntry(entryId)
        val reading = when (readingEdit) {
            LinkedReadingEdit.Keep -> existingReading?.let {
                if (existing.vehicleId != input.vehicleId) {
                    return@saveEntry EntrySaveResult.ReadingRequiresVehicleConfirmation
                }
                linkedReading(entryId, input, it.kilometers, it.id)
            }
            is LinkedReadingEdit.Set -> linkedReading(entryId, input, readingEdit.kilometers, existingReading?.id)
            LinkedReadingEdit.Remove -> null
        }
        if (reading != null && reading != existingReading) {
            readingError(reading)?.let { return@saveEntry it }
        }
        val sanitizedReceiptPhoto = input.receiptPhotoUri?.trim()?.takeIf { VehiclePhotoStorage.isValidPhotoUri(it) }
        val updated = dao.update(
            id = entryId,
            vehicleId = input.vehicleId,
            category = input.category,
            occurredOn = input.occurredOn,
            notes = notes,
            amountRials = input.amountRials,
            fuelVolumeMl = fuelVolumeMl,
            stationName = input.stationName?.trim()?.takeIf { it.isNotBlank() },
            isFullTank = input.isFullTank,
            occurredAtMinute = input.occurredAtMinute,
            policyType = input.policyType,
            policyExpiresOn = input.policyExpiresOn,
            policyReminder = input.policyReminder,
            policyInsurer = input.policyInsurer?.trim()?.takeIf { it.isNotEmpty() },
            fuelUnitPriceRialsPerLiter = input.fuelUnitPriceRialsPerLiter,
            policyNumber = input.policyNumber?.trim()?.takeIf { it.isNotEmpty() },
            policyDiscountPercent = input.policyDiscountPercent,
            policyCoverageRials = input.policyCoverageRials,
            receiptPhotoUri = sanitizedReceiptPhoto,
            tags = normalizeEntryTags(input.tags),
            incomeSource = if (input.category == "income") input.incomeSource?.takeIf { it in INCOME_SOURCE_KEYS } else null,
            workMinutes = if (input.category == "income") input.workMinutes?.takeIf { it in 1..1440 } else null,
            tripCount = if (input.category == "income") input.tripCount?.takeIf { it in 1..500 } else null,
            commissionRials = if (input.category == "income") input.commissionRials?.takeIf { it >= 0L } else null,
            fuelType = if (input.category == "fuel") input.fuelType?.takeIf { it in FUEL_TYPE_KEYS } else null,
            missedPreviousFillUp = input.category == "fuel" && input.missedPreviousFillUp,
        )
        if (updated == 0) return@saveEntry EntrySaveResult.NotFound
        val oldPhoto = existing.receiptPhotoUri
        if (oldPhoto != null && oldPhoto != sanitizedReceiptPhoto) {
            obsoletePhoto = oldPhoto
        }
        syncPolicyReminder(id, existing, input)
        when {
            reading == existingReading -> Unit
            reading == null -> readings.deleteForEntry(entryId)
            existingReading == null -> readings.insert(reading)
            else -> readings.update(reading)
        }
        EntrySaveResult.Saved
    }
        if (result == EntrySaveResult.Saved) {
            obsoletePhoto?.let(onManagedPhotoObsolete)
            if (readingEdit is LinkedReadingEdit.Set) {
                onPolicyReminderChanged()
            }
        }
        return result
    }

    suspend fun deleteEntry(id: UUID): EntrySaveResult = deleteEntryInternal(null, id)

    suspend fun deleteEntry(vehicleId: String, id: UUID): EntrySaveResult = deleteEntryInternal(vehicleId, id)

    private suspend fun deleteEntryInternal(vehicleId: String?, id: UUID): EntrySaveResult {
        var obsoletePhoto: String? = null
        val result = withPolicyReminder(id) {
            val existing = dao.findById(id.toString()) ?: return@withPolicyReminder EntrySaveResult.NotFound
            if (vehicleId != null && existing.vehicleId != vehicleId) return@withPolicyReminder EntrySaveResult.NotFound
            dao.delete(id.toString())
            if (existing.policyReminder) reminders.deletePolicyReminder(policyReminderId(id).toString(), existing.vehicleId)
            obsoletePhoto = existing.receiptPhotoUri
            EntrySaveResult.Saved
        }
        if (result == EntrySaveResult.Saved) {
            obsoletePhoto?.let(onManagedPhotoObsolete)
        }
        return result
    }

    private suspend fun syncPolicyReminder(id: UUID, old: EntryEntity?, input: EntryInput) {
        if (old?.policyReminder == true && input.policyReminder &&
            old.policyExpiresOn == input.policyExpiresOn && old.vehicleId == input.vehicleId &&
            old.policyType == input.policyType
        ) return

        val reminderId = policyReminderId(id).toString()
        if (old?.policyReminder == true) reminders.deletePolicyReminder(reminderId, old.vehicleId)
        if (input.policyReminder) {
            val title = when (appLanguage()) {
                org.unishiasy.vehiclelog.ui.settings.AppLanguage.PERSIAN ->
                    if (input.policyType == "body") "انقضای بیمه بدنه" else "انقضای بیمه شخص ثالث"
                org.unishiasy.vehiclelog.ui.settings.AppLanguage.ENGLISH ->
                    if (input.policyType == "body") "Comprehensive insurance expiry" else "Third-party insurance expiry"
            }
            reminders.insert(ReminderEntity(reminderId, input.vehicleId, title, input.policyExpiresOn, null, "active"))
        }
    }

    private suspend fun withPolicyReminder(id: UUID, operation: suspend () -> EntrySaveResult): EntrySaveResult {
        var result: EntrySaveResult = EntrySaveResult.StorageFailure
        val changed = mutatePolicyReminder(policyReminderId(id)) {
            var reminderChanged = false
            result = write {
                val old = dao.findById(id.toString())
                operation().also { status ->
                    if (status == EntrySaveResult.Saved) {
                        val current = dao.findById(id.toString())
                        val wasEnabled = old?.policyReminder == true
                        val enabled = current?.policyReminder == true
                        reminderChanged = wasEnabled != enabled ||
                            (enabled && (old?.policyExpiresOn != current.policyExpiresOn ||
                                old?.vehicleId != current.vehicleId || old?.policyType != current.policyType))
                    }
                }
            }
            if (reminderChanged && result == EntrySaveResult.Saved) 1 else 0
        }
        if (changed == 1) onPolicyReminderChanged()
        return result
    }

    suspend fun createStandaloneReading(id: UUID, input: OdometerInput): EntrySaveResult =
        saveStandalone(input) {
            val reading = OdometerReadingEntity(id.toString(), input.vehicleId, input.occurredOn, input.kilometers, null)
            val existing = readings.findById(reading.id)
            if (existing != null) {
                return@saveStandalone if (existing == reading) EntrySaveResult.Saved else EntrySaveResult.ConstraintViolation
            }
            readingError(reading)?.let { return@saveStandalone it }
            readings.insert(reading)
            EntrySaveResult.Saved
        }.also { if (it == EntrySaveResult.Saved) onPolicyReminderChanged() }

    suspend fun updateStandaloneReading(id: UUID, input: OdometerInput): EntrySaveResult =
        saveStandalone(input) {
            val existing = readings.findById(id.toString()) ?: return@saveStandalone EntrySaveResult.NotFound
            if (existing.entryId != null) return@saveStandalone EntrySaveResult.NotFound
            val reading = existing.copy(
                vehicleId = input.vehicleId,
                occurredOn = input.occurredOn,
                kilometers = input.kilometers,
            )
            readingError(reading)?.let { return@saveStandalone it }
            readings.update(reading)
            EntrySaveResult.Saved
        }.also { if (it == EntrySaveResult.Saved) onPolicyReminderChanged() }

    suspend fun deleteStandaloneReading(id: UUID): EntrySaveResult = write {
        if (readings.deleteStandalone(id.toString()) == 0) EntrySaveResult.NotFound else EntrySaveResult.Saved
    }

    private fun linkedReading(
        entryId: String,
        input: EntryInput,
        kilometers: Long,
        readingId: String? = null,
    ) = OdometerReadingEntity(
        id = readingId ?: UUID.randomUUID().toString(),
        vehicleId = input.vehicleId,
        occurredOn = input.occurredOn,
        kilometers = kilometers,
        entryId = entryId,
    )

    // Call inside the write transaction so no other save can invalidate these bounds.
    private suspend fun readingError(reading: OdometerReadingEntity): EntrySaveResult? {
        if (reading.kilometers < 0) return EntrySaveResult.InvalidKilometers
        val lower = readings.earlierMaximum(reading.vehicleId, reading.occurredOn, reading.id)
        val upper = readings.laterMinimum(reading.vehicleId, reading.occurredOn, reading.id)
        return if ((lower != null && reading.kilometers < lower) || (upper != null && reading.kilometers > upper)) {
            EntrySaveResult.MileageConflict
        } else {
            null
        }
    }

    private suspend fun saveStandalone(input: OdometerInput, operation: suspend () -> EntrySaveResult): EntrySaveResult {
        if (!isValidOccurrenceDate(input.occurredOn)) return EntrySaveResult.InvalidOccurrenceDate
        if (input.kilometers < 0) return EntrySaveResult.InvalidKilometers
        return write(operation)
    }

    private suspend fun saveEntry(
        id: UUID,
        input: EntryInput,
        operation: suspend (notes: String?, fuelVolumeMl: Long?) -> EntrySaveResult,
    ): EntrySaveResult {
        if (!isKnownEntryCategory(input.category)) return EntrySaveResult.InvalidCategory
        if (!isValidOccurrenceDate(input.occurredOn) || input.occurredAtMinute?.let { it !in 0..1439 } == true) {
            return EntrySaveResult.InvalidOccurrenceDate
        }
        if (!isValidPolicy(input.category, input.occurredOn, input.policyType, input.policyExpiresOn, input.policyReminder) ||
            !isValidPolicyDetails(
                input.category,
                input.policyInsurer,
                input.policyNumber,
                input.policyDiscountPercent,
                input.policyCoverageRials,
            )
        ) {
            return EntrySaveResult.InvalidOccurrenceDate
        }
        val amount = input.amountRials
        val invalidAmount = if (amount == null) !allowsUnpricedEntry(input.category) else amount <= 0
        if (invalidAmount) return EntrySaveResult.InvalidAmount

        val liters = input.fuelVolumeLiters
        val fuelVolumeMl = if (input.category == "fuel") {
            if (liters == null) null else (parseFuelVolumeMl(liters) ?: return EntrySaveResult.InvalidFuelVolume)
        } else {
            if (liters != null) return EntrySaveResult.InvalidFuelVolume
            null
        }
        val unitPrice = input.fuelUnitPriceRialsPerLiter
        if (input.category == "fuel") {
            if (unitPrice != null && unitPrice <= 0) return EntrySaveResult.InvalidFuelUnitPrice
        } else {
            if (unitPrice != null) return EntrySaveResult.InvalidFuelUnitPrice
        }

        return withPolicyReminder(id) { operation(input.notes?.takeUnless { it.isBlank() }, fuelVolumeMl) }
    }

    internal fun observeTemplates(): Flow<List<org.unishiasy.vehiclelog.data.local.EntryTemplateEntity>> =
        database.entryTemplateDao().observeAll()

    internal suspend fun saveTemplate(template: org.unishiasy.vehiclelog.data.local.EntryTemplateEntity) {
        try {
            database.entryTemplateDao().insert(template)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            // Best-effort template save; never fail the primary entry save.
        }
    }

    internal suspend fun deleteTemplate(id: String) {
        try {
            database.entryTemplateDao().deleteById(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            // Best-effort template delete.
        }
    }

    private suspend fun write(operation: suspend () -> EntrySaveResult): EntrySaveResult =
        try {
            gateWrite()
            database.withTransaction { operation() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteConstraintException) {
            EntrySaveResult.ConstraintViolation
        } catch (_: SQLiteException) {
            EntrySaveResult.StorageFailure
        } catch (_: IllegalStateException) {
            EntrySaveResult.StorageFailure
        }
}
