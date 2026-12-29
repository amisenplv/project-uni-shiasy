package org.unishiasy.vehiclelog.data.backup

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.EntryTemplateEntity
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity

internal object BackupCodec {
    const val MAX_BYTES = 16 * 1024 * 1024
    const val MAX_VEHICLES = 100
    const val MAX_ENTRIES = 50_000
    const val MAX_READINGS = 50_000
    const val MAX_REMINDERS = 10_000
    const val MAX_TRIPS = 50_000
    const val MAX_TEMPLATES = 500
    const val VERSION_V1 = 1L
    const val VERSION_V2 = 2L
    const val CURRENT_VERSION = VERSION_V2
    private const val CURRENCY = "legacy_irr"

    fun decode(bytes: ByteArray): BackupResult<BackupSnapshot> = checked {
        checkSnapshot(bytes.size <= MAX_BYTES, BackupError.SizeLimit)
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        StrictBackupJson(text).validate()
        val root = Json.parseToJsonElement(text).asObject()
        val version = root.required("formatVersion").integer()
        checkSnapshot(version in VERSION_V1..VERSION_V2, BackupError.UnsupportedVersion)
        val envelope = Fields(
            root,
            required = setOf("formatVersion", "exportedAt", "currencyUnit", "vehicles", "entries", "readings", "reminders"),
            optional = setOf("trips", "templates"),
        )
        checkSnapshot(envelope.text("currencyUnit") == CURRENCY, BackupError.UnsupportedCurrency)
        val timestamp = envelope.text("exportedAt")
        val exportedAt = Instant.parse(timestamp)
        checkSnapshot(exportedAt.toString() == timestamp, BackupError.InvalidField)
        val vehicles = envelope.collection("vehicles", MAX_VEHICLES)
        val entries = envelope.collection("entries", MAX_ENTRIES)
        val readings = envelope.collection("readings", MAX_READINGS)
        val reminders = envelope.collection("reminders", MAX_REMINDERS)
        val trips = envelope.optionalCollection("trips", MAX_TRIPS)
        val templates = envelope.optionalCollection("templates", MAX_TEMPLATES)
        BackupSnapshot(
            exportedAt = exportedAt,
            vehicles = vehicles.map(::readVehicle).sortedBy { it.id },
            entries = entries.map { readEntry(it, version) }.sortedBy { it.id },
            readings = readings.map(::readReading).sortedBy { it.id },
            reminders = reminders.map(::readReminder).sortedBy { it.id },
            trips = trips?.map(::readTrip)?.sortedBy { it.id }.orEmpty(),
            templates = templates?.map(::readTemplate)?.sortedBy { it.id }.orEmpty(),
        ).also { validateSnapshot(it, version) }
    }

    fun encode(snapshot: BackupSnapshot): BackupResult<ByteArray> = checked {
        validateSnapshot(snapshot, CURRENT_VERSION)
        val output = StringBuilder()
        output.append("""{"formatVersion":$CURRENT_VERSION,"exportedAt":""")
        output.append(JsonPrimitive(snapshot.exportedAt.toString()))
        output.append(",\"currencyUnit\":").append(JsonPrimitive(CURRENCY))
        output.appendRows("vehicles", snapshot.vehicles.sortedBy { it.id }) {
            record(
                "id" to JsonPrimitive(it.id), "kind" to JsonPrimitive(it.kind), "displayLabel" to JsonPrimitive(it.displayLabel),
                "catalogKey" to JsonPrimitive(it.catalogKey), "productionYear" to JsonPrimitive(it.productionYear),
                "productionYearCalendar" to JsonPrimitive(it.productionYearCalendar),
                "tankCapacityMl" to JsonPrimitive(it.tankCapacityMl),
            ).let { fields ->
                if (it.isBiFuel) JsonObject(fields + ("isBiFuel" to JsonPrimitive(true))) else fields
            }
        }
        output.appendRows("entries", snapshot.entries.sortedBy { it.id }) {
            record(
                "id" to JsonPrimitive(it.id), "vehicleId" to JsonPrimitive(it.vehicleId), "category" to JsonPrimitive(it.category),
                "occurredOn" to JsonPrimitive(it.occurredOn), "createdAtEpochMillis" to JsonPrimitive(it.createdAtEpochMillis),
                "notes" to JsonPrimitive(it.notes), "amountRials" to JsonPrimitive(it.amountRials), "fuelVolumeMl" to JsonPrimitive(it.fuelVolumeMl),
                "fuelUnitPriceRialsPerLiter" to JsonPrimitive(it.fuelUnitPriceRialsPerLiter),
                "stationName" to JsonPrimitive(it.stationName), "isFullTank" to JsonPrimitive(it.isFullTank),
                "occurredAtMinute" to JsonPrimitive(it.occurredAtMinute),
                "policyType" to JsonPrimitive(it.policyType), "policyExpiresOn" to JsonPrimitive(it.policyExpiresOn),
                "policyReminder" to JsonPrimitive(it.policyReminder),
            ).let { fields ->
                val extras = buildMap<String, JsonPrimitive> {
                    it.policyInsurer?.let { put("policyInsurer", JsonPrimitive(it)) }
                    it.policyNumber?.let { put("policyNumber", JsonPrimitive(it)) }
                    it.policyDiscountPercent?.let { put("policyDiscountPercent", JsonPrimitive(it)) }
                    it.policyCoverageRials?.let { put("policyCoverageRials", JsonPrimitive(it)) }
                    it.tags?.let { put("tags", JsonPrimitive(it)) }
                    it.incomeSource?.let { put("incomeSource", JsonPrimitive(it)) }
                    it.workMinutes?.let { put("workMinutes", JsonPrimitive(it)) }
                    it.tripCount?.let { put("tripCount", JsonPrimitive(it)) }
                    it.commissionRials?.let { put("commissionRials", JsonPrimitive(it)) }
                    it.fuelType?.let { put("fuelType", JsonPrimitive(it)) }
                    if (it.missedPreviousFillUp) put("missedPreviousFillUp", JsonPrimitive(true))
                }
                if (extras.isEmpty()) fields else JsonObject(fields + extras)
            }
        }
        output.appendRows("readings", snapshot.readings.sortedBy { it.id }) {
            record(
                "id" to JsonPrimitive(it.id), "vehicleId" to JsonPrimitive(it.vehicleId), "occurredOn" to JsonPrimitive(it.occurredOn),
                "kilometers" to JsonPrimitive(it.kilometers), "entryId" to JsonPrimitive(it.entryId),
            )
        }
        output.appendRows("reminders", snapshot.reminders.sortedBy { it.id }) {
            record(
                "id" to JsonPrimitive(it.id), "vehicleId" to JsonPrimitive(it.vehicleId), "title" to JsonPrimitive(it.title),
                "dueOn" to JsonPrimitive(it.dueOn), "dueKilometers" to JsonPrimitive(it.dueKilometers), "state" to JsonPrimitive(it.state),
            ).let { fields ->
                val extras = buildMap<String, JsonPrimitive> {
                    it.repeatIntervalMonths?.let { put("repeatIntervalMonths", JsonPrimitive(it)) }
                    it.repeatIntervalKm?.let { put("repeatIntervalKm", JsonPrimitive(it)) }
                }
                if (extras.isEmpty()) fields else JsonObject(fields + extras)
            }
        }
        if (snapshot.trips.isNotEmpty()) {
            output.appendRows("trips", snapshot.trips.sortedBy { it.id }) {
                record(
                    "id" to JsonPrimitive(it.id),
                    "vehicleId" to JsonPrimitive(it.vehicleId),
                    "occurredOn" to JsonPrimitive(it.occurredOn),
                    "origin" to JsonPrimitive(it.origin),
                    "destination" to JsonPrimitive(it.destination),
                    "distanceKm" to JsonPrimitive(it.distanceKm),
                    "purpose" to JsonPrimitive(it.purpose),
                    "createdAtEpochMillis" to JsonPrimitive(it.createdAtEpochMillis),
                ).let { fields ->
                    val extras = buildMap<String, JsonPrimitive> {
                        it.estimatedFuelCostRials?.let { put("estimatedFuelCostRials", JsonPrimitive(it)) }
                        it.notes?.let { put("notes", JsonPrimitive(it)) }
                    }
                    if (extras.isEmpty()) fields else JsonObject(fields + extras)
                }
            }
        }
        if (snapshot.templates.isNotEmpty()) {
            output.appendRows("templates", snapshot.templates.sortedBy { it.id }) {
                record(
                    "id" to JsonPrimitive(it.id),
                    "title" to JsonPrimitive(it.title),
                    "category" to JsonPrimitive(it.category),
                    "createdAtEpochMillis" to JsonPrimitive(it.createdAtEpochMillis),
                ).let { fields ->
                    val extras = buildMap<String, JsonPrimitive> {
                        it.amountRials?.let { put("amountRials", JsonPrimitive(it)) }
                        it.notes?.let { put("notes", JsonPrimitive(it)) }
                        it.tags?.let { put("tags", JsonPrimitive(it)) }
                    }
                    if (extras.isEmpty()) fields else JsonObject(fields + extras)
                }
            }
        }
        output.append('}').toString().toByteArray(Charsets.UTF_8).also {
            checkSnapshot(it.size <= MAX_BYTES, BackupError.SizeLimit)
        }
    }

    private fun readVehicle(row: JsonElement): VehicleEntity {
        val f = Fields(
            row.asObject(),
            required = setOf("id", "kind", "displayLabel", "catalogKey", "productionYear", "productionYearCalendar"),
            optional = setOf("tankCapacityMl", "isBiFuel"),
        )
        val year = f.optionalInteger("productionYear")
        checkSnapshot(year == null || year in 1..9999, BackupError.InvalidVehicle)
        return VehicleEntity(f.text("id"), f.text("kind"), f.text("displayLabel"), f.optionalText("catalogKey"),
            year?.toInt(), f.optionalText("productionYearCalendar"), f.optionalInteger("tankCapacityMl"),
            isBiFuel = f.boolean("isBiFuel", default = false))
    }

    private fun readEntry(row: JsonElement, version: Long): EntryEntity {
        val required = if (version >= VERSION_V2) {
            setOf("id", "vehicleId", "category", "occurredOn", "createdAtEpochMillis", "notes", "amountRials", "fuelVolumeMl", "fuelUnitPriceRialsPerLiter")
        } else {
            setOf("id", "vehicleId", "category", "occurredOn", "createdAtEpochMillis", "notes", "amountRials", "fuelVolumeMl")
        }
        val f = Fields(
            row.asObject(),
            required = required,
            optional = setOf(
                "stationName", "isFullTank", "occurredAtMinute", "policyType", "policyExpiresOn",
                "policyReminder", "policyInsurer", "policyNumber", "policyDiscountPercent", "policyCoverageRials",
                "tags", "incomeSource", "workMinutes", "tripCount", "commissionRials",
                "fuelType", "missedPreviousFillUp",
            ),
        )
        val minute = f.optionalInteger("occurredAtMinute")
        checkSnapshot(minute == null || minute in 0L..1439L, BackupError.InvalidEntry)
        val discount = f.optionalInteger("policyDiscountPercent")
        checkSnapshot(discount == null || discount in 0L..100L, BackupError.InvalidEntry)
        val workMinutes = f.optionalInteger("workMinutes")
        checkSnapshot(workMinutes == null || workMinutes in 1L..1440L, BackupError.InvalidEntry)
        val tripCount = f.optionalInteger("tripCount")
        checkSnapshot(tripCount == null || tripCount in 1L..500L, BackupError.InvalidEntry)
        val commissionRials = f.optionalInteger("commissionRials")
        checkSnapshot(commissionRials == null || commissionRials >= 0L, BackupError.InvalidEntry)
        return EntryEntity(
            f.text("id"), f.text("vehicleId"), f.text("category"), f.text("occurredOn"),
            f.integer("createdAtEpochMillis"), f.optionalText("notes"), f.optionalInteger("amountRials"), f.optionalInteger("fuelVolumeMl"),
            f.optionalText("stationName"), f.boolean("isFullTank", default = false), minute?.toInt(),
            f.optionalText("policyType"), f.optionalText("policyExpiresOn"), f.boolean("policyReminder"),
            f.optionalText("policyInsurer"),
            if (version >= VERSION_V2) f.optionalInteger("fuelUnitPriceRialsPerLiter") else null,
            f.optionalText("policyNumber"),
            discount?.toInt(),
            f.optionalInteger("policyCoverageRials"),
            receiptPhotoUri = null,
            tags = org.unishiasy.vehiclelog.data.normalizeEntryTags(f.optionalText("tags")),
            incomeSource = f.optionalText("incomeSource"),
            workMinutes = workMinutes?.toInt(),
            tripCount = tripCount?.toInt(),
            commissionRials = commissionRials,
            fuelType = f.optionalText("fuelType"),
            missedPreviousFillUp = f.boolean("missedPreviousFillUp", default = false),
        )
    }

    private fun readReading(row: JsonElement): OdometerReadingEntity {
        val f = Fields(row.asObject(), "id", "vehicleId", "occurredOn", "kilometers", "entryId")
        return OdometerReadingEntity(f.text("id"), f.text("vehicleId"), f.text("occurredOn"), f.integer("kilometers"), f.optionalText("entryId"))
    }

    private fun readReminder(row: JsonElement): ReminderEntity {
        val f = Fields(
            row.asObject(),
            required = setOf("id", "vehicleId", "title", "dueOn", "dueKilometers", "state"),
            optional = setOf("repeatIntervalMonths", "repeatIntervalKm"),
        )
        val repeatMonths = f.optionalInteger("repeatIntervalMonths")
        checkSnapshot(repeatMonths == null || repeatMonths in 1L..120L, BackupError.InvalidReminder)
        val repeatKm = f.optionalInteger("repeatIntervalKm")
        checkSnapshot(repeatKm == null || repeatKm > 0L, BackupError.InvalidReminder)
        return ReminderEntity(
            id = f.text("id"),
            vehicleId = f.text("vehicleId"),
            title = f.text("title"),
            dueOn = f.optionalText("dueOn"),
            dueKilometers = f.optionalInteger("dueKilometers"),
            state = f.text("state"),
            repeatIntervalMonths = repeatMonths?.toInt(),
            repeatIntervalKm = repeatKm,
        )
    }

    private fun readTrip(row: JsonElement): TripEntity {
        val f = Fields(
            row.asObject(),
            required = setOf("id", "vehicleId", "occurredOn", "origin", "destination", "distanceKm", "purpose", "createdAtEpochMillis"),
            optional = setOf("estimatedFuelCostRials", "notes"),
        )
        return TripEntity(
            id = f.text("id"),
            vehicleId = f.text("vehicleId"),
            occurredOn = f.text("occurredOn"),
            origin = f.text("origin"),
            destination = f.text("destination"),
            distanceKm = f.integer("distanceKm"),
            purpose = f.text("purpose"),
            estimatedFuelCostRials = f.optionalInteger("estimatedFuelCostRials"),
            notes = f.optionalText("notes"),
            createdAtEpochMillis = f.integer("createdAtEpochMillis"),
        )
    }

    private fun readTemplate(row: JsonElement): EntryTemplateEntity {
        val f = Fields(
            row.asObject(),
            required = setOf("id", "title", "category", "createdAtEpochMillis"),
            optional = setOf("amountRials", "notes", "tags"),
        )
        return EntryTemplateEntity(
            id = f.text("id"),
            title = f.text("title"),
            category = f.text("category"),
            amountRials = f.optionalInteger("amountRials"),
            notes = f.optionalText("notes"),
            tags = org.unishiasy.vehiclelog.data.normalizeEntryTags(f.optionalText("tags")),
            createdAtEpochMillis = f.integer("createdAtEpochMillis"),
        )
    }

    private fun record(vararg fields: Pair<String, JsonPrimitive>) = JsonObject(linkedMapOf(*fields))

    private fun <T> StringBuilder.appendRows(name: String, rows: List<T>, toJson: (T) -> JsonObject) {
        append(",\"").append(name).append("\":[")
        rows.forEachIndexed { index, row ->
            if (index > 0) append(',')
            append(toJson(row))
            checkSnapshot(length <= MAX_BYTES, BackupError.SizeLimit)
        }
        append(']')
    }

    private inline fun <T> checked(action: () -> T): BackupResult<T> = try {
        BackupResult.Success(action())
    } catch (failure: InvalidSnapshot) {
        BackupResult.Failure(failure.reason)
    } catch (_: SerializationException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: CharacterCodingException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: DateTimeParseException) {
        BackupResult.Failure(BackupError.InvalidField)
    }
}

private class Fields(
    private val objectValue: JsonObject,
    required: Set<String>,
    optional: Set<String> = emptySet(),
) {
    constructor(objectValue: JsonObject, vararg names: String) : this(objectValue, names.toSet(), emptySet())

    init {
        val allAllowed = required + optional
        checkSnapshot(objectValue.keys.all { it in allAllowed }, BackupError.UnknownField)
        checkSnapshot(objectValue.keys.containsAll(required), BackupError.MissingField)
    }

    fun text(key: String): String = objectValue.required(key).text()
    fun integer(key: String): Long = objectValue.required(key).integer()
    fun optionalText(key: String): String? = objectValue[key]?.takeUnless { it == JsonNull }?.text()
    fun optionalInteger(key: String): Long? = objectValue[key]?.takeUnless { it == JsonNull }?.integer()
    fun boolean(key: String, default: Boolean = false): Boolean {
        val element = objectValue[key] ?: return default
        return element.boolean()
    }
    fun collection(key: String, max: Int): JsonArray {
        val array = objectValue.required(key) as? JsonArray ?: throw InvalidSnapshot(BackupError.InvalidField)
        checkSnapshot(array.size <= max, BackupError.CollectionLimit)
        return array
    }
    fun optionalCollection(key: String, max: Int): JsonArray? {
        val element = objectValue[key] ?: return null
        val array = element as? JsonArray ?: throw InvalidSnapshot(BackupError.InvalidField)
        checkSnapshot(array.size <= max, BackupError.CollectionLimit)
        return array
    }
}

private fun JsonObject.required(key: String): JsonElement = get(key) ?: throw InvalidSnapshot(BackupError.MissingField)
private fun JsonElement.asObject(): JsonObject = this as? JsonObject ?: throw InvalidSnapshot(BackupError.InvalidField)
private fun JsonElement.text(): String =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw InvalidSnapshot(BackupError.InvalidField)
private fun JsonElement.integer(): Long =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toLongOrNull() ?: throw InvalidSnapshot(BackupError.InvalidField)
private fun JsonElement.boolean(): Boolean =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toBooleanStrictOrNull() ?: throw InvalidSnapshot(BackupError.InvalidField)

