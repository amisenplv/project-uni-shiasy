package org.unishiasy.vehiclelog.data.backup

import org.unishiasy.vehiclelog.data.ReminderInput
import org.unishiasy.vehiclelog.data.ReminderState
import org.unishiasy.vehiclelog.data.TRIP_PURPOSE_KEYS
import org.unishiasy.vehiclelog.data.allowsUnpricedEntry
import org.unishiasy.vehiclelog.data.isKnownEntryCategory
import org.unishiasy.vehiclelog.data.isValidIncomeDetails
import org.unishiasy.vehiclelog.data.isValidPolicy
import org.unishiasy.vehiclelog.data.isValidPolicyDetails
import org.unishiasy.vehiclelog.data.isValid
import org.unishiasy.vehiclelog.data.isValidOccurrenceDate
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.policyReminderId

private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

internal fun validateSnapshot(
    snapshot: BackupSnapshot,
    formatVersion: Long = BackupCodec.CURRENT_VERSION,
) = validateSnapshotWithLimits(
    snapshot = snapshot,
    formatVersion = formatVersion,
    maxVehicles = BackupCodec.MAX_VEHICLES,
    maxEntries = BackupCodec.MAX_ENTRIES,
    maxReadings = BackupCodec.MAX_READINGS,
    maxReminders = BackupCodec.MAX_REMINDERS,
    maxTrips = BackupCodec.MAX_TRIPS,
    maxTemplates = BackupCodec.MAX_TEMPLATES,
    maxTextBytes = BackupCodec.MAX_BYTES,
)

internal fun validateSnapshotWithLimits(
    snapshot: BackupSnapshot,
    formatVersion: Long = BackupCodec.CURRENT_VERSION,
    maxVehicles: Int,
    maxEntries: Int,
    maxReadings: Int,
    maxReminders: Int,
    maxTrips: Int = BackupCodec.MAX_TRIPS,
    maxTemplates: Int = BackupCodec.MAX_TEMPLATES,
    maxTextBytes: Int,
) {
    checkSnapshot(
        snapshot.vehicles.size <= maxVehicles && snapshot.entries.size <= maxEntries &&
            snapshot.readings.size <= maxReadings && snapshot.reminders.size <= maxReminders &&
            snapshot.trips.size <= maxTrips && snapshot.templates.size <= maxTemplates,
        BackupError.CollectionLimit,
    )
    val vehicles = rowIds(snapshot.vehicles) { it.id }
    rowIds(snapshot.entries) { it.id }
    rowIds(snapshot.readings) { it.id }
    rowIds(snapshot.reminders) { it.id }
    rowIds(snapshot.trips) { it.id }
    rowIds(snapshot.templates) { it.id }

    for (vehicle in snapshot.vehicles) {
        val year = vehicle.productionYear
        checkSnapshot(
            vehicle.kind == "car" && vehicle.displayLabel.isNotBlank() &&
                (vehicle.catalogKey == null || vehicle.catalogKey.isNotBlank()) &&
                if (year == null) vehicle.productionYearCalendar == null
                else year in 1..9999 && vehicle.productionYearCalendar in setOf("solar_hijri", "gregorian"),
            BackupError.InvalidVehicle,
        )
        checkSnapshot(vehicle.tankCapacityMl?.let { it > 0 } != false, BackupError.InvalidVehicle)
        validateText(maxTextBytes, vehicle.displayLabel, vehicle.catalogKey)
    }
    for (entry in snapshot.entries) {
        checkReference(entry.vehicleId, vehicles)
        val amount = entry.amountRials
        val validFuelVolume = if (formatVersion == BackupCodec.VERSION_V1) {
            entry.fuelVolumeMl?.let { it > 0 } == true
        } else {
            entry.fuelVolumeMl == null || entry.fuelVolumeMl > 0
        }
        val validFuelUnitPrice = if (formatVersion == BackupCodec.VERSION_V1) {
            entry.fuelUnitPriceRialsPerLiter == null
        } else {
            entry.fuelUnitPriceRialsPerLiter == null || entry.fuelUnitPriceRialsPerLiter > 0
        }
        checkSnapshot(
            isValidOccurrenceDate(entry.occurredOn) && isKnownEntryCategory(entry.category) &&
                (amount?.let { it > 0 } ?: allowsUnpricedEntry(entry.category)) &&
                if (entry.category == "fuel") validFuelVolume && validFuelUnitPrice
                else entry.fuelVolumeMl == null && entry.fuelUnitPriceRialsPerLiter == null,
            BackupError.InvalidEntry,
        )
        checkSnapshot(entry.occurredAtMinute?.let { it in 0..1439 } != false, BackupError.InvalidEntry)
        checkSnapshot(
            isValidPolicy(entry.category, entry.occurredOn, entry.policyType, entry.policyExpiresOn, entry.policyReminder),
            BackupError.InvalidEntry,
        )
        checkSnapshot(
            isValidPolicyDetails(
                entry.category,
                entry.policyInsurer,
                entry.policyNumber,
                entry.policyDiscountPercent,
                entry.policyCoverageRials,
            ),
            BackupError.InvalidEntry,
        )
        checkSnapshot(
            isValidIncomeDetails(
                entry.category,
                entry.incomeSource,
                entry.workMinutes,
                entry.tripCount,
                entry.commissionRials,
            ),
            BackupError.InvalidEntry,
        )
        validateText(maxTextBytes, entry.notes, entry.stationName, entry.policyInsurer, entry.policyNumber, entry.tags, entry.incomeSource)
    }
    val entries = snapshot.entries.associateBy { it.id }
    val linkedEntries = HashSet<String>()
    for (reading in snapshot.readings) {
        checkReference(reading.vehicleId, vehicles)
        checkSnapshot(isValidOccurrenceDate(reading.occurredOn) && reading.kilometers >= 0, BackupError.InvalidReading)
        val entryId = reading.entryId ?: continue
        checkReference(entryId, entries.keys)
        val entry = entries.getValue(entryId)
        checkSnapshot(
            entry.vehicleId == reading.vehicleId && entry.occurredOn == reading.occurredOn,
            BackupError.BrokenReference,
        )
        checkSnapshot(linkedEntries.add(entryId), BackupError.InvalidReading)
    }
    for (reminder in snapshot.reminders) {
        checkReference(reminder.vehicleId, vehicles)
        checkSnapshot(
            ReminderState.entries.any { it.key == reminder.state } &&
                ReminderInput(
                    title = reminder.title,
                    dueOn = reminder.dueOn,
                    dueKilometers = reminder.dueKilometers,
                    repeatIntervalMonths = reminder.repeatIntervalMonths,
                    repeatIntervalKm = reminder.repeatIntervalKm,
                ).isValid() &&
                (reminder.repeatIntervalMonths == null || reminder.repeatIntervalMonths in 1..120) &&
                (reminder.repeatIntervalKm == null || reminder.repeatIntervalKm > 0L),
            BackupError.InvalidReminder,
        )
        validateText(maxTextBytes, reminder.title)
    }
    for (trip in snapshot.trips) {
        checkReference(trip.vehicleId, vehicles)
        checkSnapshot(
            isValidOccurrenceDate(trip.occurredOn) &&
                trip.origin.isNotBlank() &&
                trip.destination.isNotBlank() &&
                trip.distanceKm > 0L &&
                trip.purpose in TRIP_PURPOSE_KEYS &&
                (trip.estimatedFuelCostRials == null || trip.estimatedFuelCostRials >= 0L),
            BackupError.InvalidTrip,
        )
        validateText(maxTextBytes, trip.origin, trip.destination, trip.notes)
    }
    for (template in snapshot.templates) {
        checkSnapshot(
            template.title.isNotBlank() &&
                isKnownEntryCategory(template.category) &&
                (template.amountRials == null || template.amountRials > 0L),
            BackupError.InvalidTemplate,
        )
        validateText(maxTextBytes, template.title, template.notes, template.tags)
    }
    val reminders = snapshot.reminders.associateBy { it.id }
    for (entry in snapshot.entries) {
        val linkedReminder = reminders[policyReminderId(entry.id)]
        if (entry.policyReminder) {
            checkSnapshot(linkedReminder != null && linkedReminder.vehicleId == entry.vehicleId, BackupError.BrokenReference)
        } else {
            checkSnapshot(linkedReminder == null, BackupError.BrokenReference)
        }
    }
    validateMileageOrder(snapshot.readings)
}

private inline fun <T> rowIds(rows: List<T>, idOf: (T) -> String): Set<String> {
    val ids = HashSet<String>()
    for (row in rows) {
        val id = idOf(row)
        checkSnapshot(uuid.matches(id), BackupError.InvalidId)
        checkSnapshot(ids.add(id), BackupError.DuplicateId)
    }
    return ids
}

private fun checkReference(id: String, ids: Set<String>) {
    checkSnapshot(uuid.matches(id), BackupError.InvalidId)
    checkSnapshot(id in ids, BackupError.BrokenReference)
}

private fun validateText(maxTextBytes: Int, vararg values: String?) {
    for (value in values.filterNotNull()) {
        checkSnapshot(value.toByteArray(Charsets.UTF_8).size <= maxTextBytes, BackupError.SizeLimit)
        var index = 0
        while (index < value.length) {
            val character = value[index++]
            if (character.isHighSurrogate()) {
                checkSnapshot(value.getOrNull(index)?.isLowSurrogate() == true, BackupError.InvalidField)
                index++
            } else {
                checkSnapshot(!character.isLowSurrogate(), BackupError.InvalidField)
            }
        }
    }
}

private fun validateMileageOrder(readings: List<OdometerReadingEntity>) {
    var vehicleId: String? = null
    var day: String? = null
    var previousDaysMaximum = 0L
    var dayMaximum = 0L
    for (reading in readings.sortedWith(compareBy({ it.vehicleId }, { it.occurredOn }))) {
        if (reading.vehicleId != vehicleId) {
            vehicleId = reading.vehicleId
            day = null
            previousDaysMaximum = 0
            dayMaximum = 0
        }
        if (reading.occurredOn != day) {
            day = reading.occurredOn
            previousDaysMaximum = dayMaximum
            dayMaximum = 0
        }
        checkSnapshot(reading.kilometers >= previousDaysMaximum, BackupError.MileageOrder)
        dayMaximum = maxOf(dayMaximum, reading.kilometers)
    }
}
