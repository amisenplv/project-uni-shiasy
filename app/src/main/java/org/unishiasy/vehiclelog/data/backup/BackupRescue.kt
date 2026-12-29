package org.unishiasy.vehiclelog.data.backup

import android.util.JsonReader
import android.util.JsonToken
import android.util.MalformedJsonException
import java.io.BufferedWriter
import java.io.EOFException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.CharacterCodingException
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipException
import kotlinx.serialization.json.JsonPrimitive
import org.unishiasy.vehiclelog.data.local.EntryEntity
import org.unishiasy.vehiclelog.data.local.EntryTemplateEntity
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity

internal object BackupRescue {
    const val MAX_COMPRESSED_BYTES = 16 * 1024 * 1024L
    const val MAX_DECOMPRESSED_BYTES = 128 * 1024 * 1024L
    const val MAX_VEHICLES = 500
    const val MAX_ENTRIES = 250_000
    const val MAX_READINGS = 250_000
    const val MAX_REMINDERS = 50_000
    const val MAX_TRIPS = 250_000
    const val MAX_TEMPLATES = 2_000
    private const val MAX_OBJECT_FIELDS = 32
    private const val CURRENCY = "legacy_irr"

    fun validate(snapshot: BackupSnapshot): BackupResult<Unit> = try {
        validateSnapshotWithLimits(
            snapshot,
            formatVersion = BackupCodec.CURRENT_VERSION,
            maxVehicles = MAX_VEHICLES,
            maxEntries = MAX_ENTRIES,
            maxReadings = MAX_READINGS,
            maxReminders = MAX_REMINDERS,
            maxTrips = MAX_TRIPS,
            maxTemplates = MAX_TEMPLATES,
            maxTextBytes = MAX_DECOMPRESSED_BYTES.toInt(),
        )
        BackupResult.Success(Unit)
    } catch (failure: InvalidSnapshot) {
        BackupResult.Failure(failure.reason)
    }

    fun encodeStream(snapshot: BackupSnapshot, output: OutputStream): BackupResult<Unit> = try {
        validateSnapshotWithLimits(
            snapshot,
            formatVersion = BackupCodec.CURRENT_VERSION,
            maxVehicles = MAX_VEHICLES,
            maxEntries = MAX_ENTRIES,
            maxReadings = MAX_READINGS,
            maxReminders = MAX_REMINDERS,
            maxTrips = MAX_TRIPS,
            maxTemplates = MAX_TEMPLATES,
            maxTextBytes = MAX_DECOMPRESSED_BYTES.toInt(),
        )
        GZIPOutputStream(output).use { gzip ->
            BufferedWriter(OutputStreamWriter(gzip, Charsets.UTF_8), 16_384).use { writer ->
                writer.write("""{"formatVersion":${BackupCodec.CURRENT_VERSION},"exportedAt":""")
                writer.write(JsonPrimitive(snapshot.exportedAt.toString()).toString())
                writer.write(",\"currencyUnit\":")
                writer.write(JsonPrimitive(CURRENCY).toString())

                writeRows(writer, "vehicles", snapshot.vehicles.sortedBy { it.id }) { v ->
                    writer.write("{\"id\":"); writer.write(JsonPrimitive(v.id).toString())
                    writer.write(",\"kind\":"); writer.write(JsonPrimitive(v.kind).toString())
                    writer.write(",\"displayLabel\":"); writer.write(JsonPrimitive(v.displayLabel).toString())
                    writer.write(",\"catalogKey\":"); writer.write(JsonPrimitive(v.catalogKey).toString())
                    writer.write(",\"productionYear\":"); writer.write(JsonPrimitive(v.productionYear).toString())
                    writer.write(",\"productionYearCalendar\":"); writer.write(JsonPrimitive(v.productionYearCalendar).toString())
                    writer.write(",\"tankCapacityMl\":"); writer.write(JsonPrimitive(v.tankCapacityMl).toString())
                    if (v.isBiFuel) {
                        writer.write(",\"isBiFuel\":true")
                    }
                    writer.write("}")
                }

                writeRows(writer, "entries", snapshot.entries.sortedBy { it.id }) { e ->
                    writer.write("{\"id\":"); writer.write(JsonPrimitive(e.id).toString())
                    writer.write(",\"vehicleId\":"); writer.write(JsonPrimitive(e.vehicleId).toString())
                    writer.write(",\"category\":"); writer.write(JsonPrimitive(e.category).toString())
                    writer.write(",\"occurredOn\":"); writer.write(JsonPrimitive(e.occurredOn).toString())
                    writer.write(",\"createdAtEpochMillis\":"); writer.write(JsonPrimitive(e.createdAtEpochMillis).toString())
                    writer.write(",\"notes\":"); writer.write(JsonPrimitive(e.notes).toString())
                    writer.write(",\"amountRials\":"); writer.write(JsonPrimitive(e.amountRials).toString())
                    writer.write(",\"fuelVolumeMl\":"); writer.write(JsonPrimitive(e.fuelVolumeMl).toString())
                    writer.write(",\"fuelUnitPriceRialsPerLiter\":"); writer.write(JsonPrimitive(e.fuelUnitPriceRialsPerLiter).toString())
                    writer.write(",\"stationName\":"); writer.write(JsonPrimitive(e.stationName).toString())
                    writer.write(",\"isFullTank\":"); writer.write(JsonPrimitive(e.isFullTank).toString())
                    writer.write(",\"occurredAtMinute\":"); writer.write(JsonPrimitive(e.occurredAtMinute).toString())
                    writer.write(",\"policyType\":"); writer.write(JsonPrimitive(e.policyType).toString())
                    writer.write(",\"policyExpiresOn\":"); writer.write(JsonPrimitive(e.policyExpiresOn).toString())
                    writer.write(",\"policyReminder\":"); writer.write(JsonPrimitive(e.policyReminder).toString())
                    e.policyInsurer?.let { insurer ->
                        writer.write(",\"policyInsurer\":"); writer.write(JsonPrimitive(insurer).toString())
                    }
                    e.policyNumber?.let { number ->
                        writer.write(",\"policyNumber\":"); writer.write(JsonPrimitive(number).toString())
                    }
                    e.policyDiscountPercent?.let { discount ->
                        writer.write(",\"policyDiscountPercent\":"); writer.write(JsonPrimitive(discount).toString())
                    }
                    e.policyCoverageRials?.let { coverage ->
                        writer.write(",\"policyCoverageRials\":"); writer.write(JsonPrimitive(coverage).toString())
                    }
                    e.tags?.let { tags ->
                        writer.write(",\"tags\":"); writer.write(JsonPrimitive(tags).toString())
                    }
                    e.incomeSource?.let { source ->
                        writer.write(",\"incomeSource\":"); writer.write(JsonPrimitive(source).toString())
                    }
                    e.workMinutes?.let { minutes ->
                        writer.write(",\"workMinutes\":"); writer.write(JsonPrimitive(minutes).toString())
                    }
                    e.tripCount?.let { count ->
                        writer.write(",\"tripCount\":"); writer.write(JsonPrimitive(count).toString())
                    }
                    e.commissionRials?.let { commission ->
                        writer.write(",\"commissionRials\":"); writer.write(JsonPrimitive(commission).toString())
                    }
                    e.fuelType?.let { fuelType ->
                        writer.write(",\"fuelType\":"); writer.write(JsonPrimitive(fuelType).toString())
                    }
                    if (e.missedPreviousFillUp) {
                        writer.write(",\"missedPreviousFillUp\":true")
                    }
                    writer.write("}")
                }

                writeRows(writer, "readings", snapshot.readings.sortedBy { it.id }) { r ->
                    writer.write("{\"id\":"); writer.write(JsonPrimitive(r.id).toString())
                    writer.write(",\"vehicleId\":"); writer.write(JsonPrimitive(r.vehicleId).toString())
                    writer.write(",\"occurredOn\":"); writer.write(JsonPrimitive(r.occurredOn).toString())
                    writer.write(",\"kilometers\":"); writer.write(JsonPrimitive(r.kilometers).toString())
                    writer.write(",\"entryId\":"); writer.write(JsonPrimitive(r.entryId).toString())
                    writer.write("}")
                }

                writeRows(writer, "reminders", snapshot.reminders.sortedBy { it.id }) { rem ->
                    writer.write("{\"id\":"); writer.write(JsonPrimitive(rem.id).toString())
                    writer.write(",\"vehicleId\":"); writer.write(JsonPrimitive(rem.vehicleId).toString())
                    writer.write(",\"title\":"); writer.write(JsonPrimitive(rem.title).toString())
                    writer.write(",\"dueOn\":"); writer.write(JsonPrimitive(rem.dueOn).toString())
                    writer.write(",\"dueKilometers\":"); writer.write(JsonPrimitive(rem.dueKilometers).toString())
                    writer.write(",\"state\":"); writer.write(JsonPrimitive(rem.state).toString())
                    rem.repeatIntervalMonths?.let { months ->
                        writer.write(",\"repeatIntervalMonths\":"); writer.write(JsonPrimitive(months).toString())
                    }
                    rem.repeatIntervalKm?.let { km ->
                        writer.write(",\"repeatIntervalKm\":"); writer.write(JsonPrimitive(km).toString())
                    }
                    writer.write("}")
                }

                if (snapshot.trips.isNotEmpty()) {
                    writeRows(writer, "trips", snapshot.trips.sortedBy { it.id }) { trip ->
                        writer.write("{\"id\":"); writer.write(JsonPrimitive(trip.id).toString())
                        writer.write(",\"vehicleId\":"); writer.write(JsonPrimitive(trip.vehicleId).toString())
                        writer.write(",\"occurredOn\":"); writer.write(JsonPrimitive(trip.occurredOn).toString())
                        writer.write(",\"origin\":"); writer.write(JsonPrimitive(trip.origin).toString())
                        writer.write(",\"destination\":"); writer.write(JsonPrimitive(trip.destination).toString())
                        writer.write(",\"distanceKm\":"); writer.write(JsonPrimitive(trip.distanceKm).toString())
                        writer.write(",\"purpose\":"); writer.write(JsonPrimitive(trip.purpose).toString())
                        writer.write(",\"createdAtEpochMillis\":"); writer.write(JsonPrimitive(trip.createdAtEpochMillis).toString())
                        trip.estimatedFuelCostRials?.let { cost ->
                            writer.write(",\"estimatedFuelCostRials\":"); writer.write(JsonPrimitive(cost).toString())
                        }
                        trip.notes?.let { notes ->
                            writer.write(",\"notes\":"); writer.write(JsonPrimitive(notes).toString())
                        }
                        writer.write("}")
                    }
                }

                if (snapshot.templates.isNotEmpty()) {
                    writeRows(writer, "templates", snapshot.templates.sortedBy { it.id }) { tmpl ->
                        writer.write("{\"id\":"); writer.write(JsonPrimitive(tmpl.id).toString())
                        writer.write(",\"title\":"); writer.write(JsonPrimitive(tmpl.title).toString())
                        writer.write(",\"category\":"); writer.write(JsonPrimitive(tmpl.category).toString())
                        writer.write(",\"createdAtEpochMillis\":"); writer.write(JsonPrimitive(tmpl.createdAtEpochMillis).toString())
                        tmpl.amountRials?.let { amount ->
                            writer.write(",\"amountRials\":"); writer.write(JsonPrimitive(amount).toString())
                        }
                        tmpl.notes?.let { notes ->
                            writer.write(",\"notes\":"); writer.write(JsonPrimitive(notes).toString())
                        }
                        tmpl.tags?.let { tags ->
                            writer.write(",\"tags\":"); writer.write(JsonPrimitive(tags).toString())
                        }
                        writer.write("}")
                    }
                }

                writer.write("}")
                writer.flush()
            }
        }
        BackupResult.Success(Unit)
    } catch (failure: InvalidSnapshot) {
        BackupResult.Failure(failure.reason)
    }

    fun decodeStream(input: InputStream): BackupResult<BackupSnapshot> = try {
        val compressedLimited = BoundedInputStream(input, MAX_COMPRESSED_BYTES)
        val gzip = GZIPInputStream(compressedLimited, 8192)
        val decompressedLimited = BoundedInputStream(gzip, MAX_DECOMPRESSED_BYTES)
        val strictUtf8 = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        val reader = JsonReader(InputStreamReader(decompressedLimited, strictUtf8))
        reader.isLenient = false

        var formatVersion: Long? = null
        var exportedAtStr: String? = null
        var currencyUnit: String? = null
        var vehicles: List<VehicleEntity>? = null
        var entriesMapList: List<Map<String, Any?>>? = null
        var readings: List<OdometerReadingEntity>? = null
        var reminders: List<ReminderEntity>? = null
        var trips: List<TripEntity>? = null
        var templates: List<EntryTemplateEntity>? = null

        val topKeys = HashSet<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            checkSnapshot(topKeys.add(key), BackupError.DuplicateField)
            checkSnapshot(topKeys.size <= MAX_OBJECT_FIELDS, BackupError.UnknownField)
            when (key) {
                "formatVersion" -> formatVersion = readLong(reader)
                "exportedAt" -> exportedAtStr = readString(reader)
                "currencyUnit" -> currencyUnit = readString(reader)
                "vehicles" -> vehicles = readArray(reader, MAX_VEHICLES) { readVehicle(it) }
                "entries" -> entriesMapList = readArray(reader, MAX_ENTRIES) { readObjectMap(it) }
                "readings" -> readings = readArray(reader, MAX_READINGS) { readReading(it) }
                "reminders" -> reminders = readArray(reader, MAX_REMINDERS) { readReminder(it) }
                "trips" -> trips = readArray(reader, MAX_TRIPS) { readTrip(it) }
                "templates" -> templates = readArray(reader, MAX_TEMPLATES) { readTemplate(it) }
                else -> throw InvalidSnapshot(BackupError.UnknownField)
            }
        }
        reader.endObject()
        checkSnapshot(reader.peek() == JsonToken.END_DOCUMENT, BackupError.MalformedJson)

        val version = formatVersion ?: throw InvalidSnapshot(BackupError.MissingField)
        checkSnapshot(version in BackupCodec.VERSION_V1..BackupCodec.VERSION_V2, BackupError.UnsupportedVersion)
        checkSnapshot((currencyUnit ?: throw InvalidSnapshot(BackupError.MissingField)) == CURRENCY, BackupError.UnsupportedCurrency)
        val timestamp = exportedAtStr ?: throw InvalidSnapshot(BackupError.MissingField)
        val exportedAt = Instant.parse(timestamp)
        checkSnapshot(exportedAt.toString() == timestamp, BackupError.InvalidField)

        val entries = (entriesMapList ?: throw InvalidSnapshot(BackupError.MissingField))
            .map { toEntryEntity(it, version) }
            .sortedBy { it.id }

        val snapshot = BackupSnapshot(
            exportedAt = exportedAt,
            vehicles = (vehicles ?: throw InvalidSnapshot(BackupError.MissingField)).sortedBy { it.id },
            entries = entries,
            readings = (readings ?: throw InvalidSnapshot(BackupError.MissingField)).sortedBy { it.id },
            reminders = (reminders ?: throw InvalidSnapshot(BackupError.MissingField)).sortedBy { it.id },
            trips = trips?.sortedBy { it.id }.orEmpty(),
            templates = templates?.sortedBy { it.id }.orEmpty(),
        )
        validateSnapshotWithLimits(
            snapshot,
            formatVersion = version,
            maxVehicles = MAX_VEHICLES,
            maxEntries = MAX_ENTRIES,
            maxReadings = MAX_READINGS,
            maxReminders = MAX_REMINDERS,
            maxTrips = MAX_TRIPS,
            maxTemplates = MAX_TEMPLATES,
            maxTextBytes = MAX_DECOMPRESSED_BYTES.toInt(),
        )
        BackupResult.Success(snapshot)
    } catch (failure: InvalidSnapshot) {
        BackupResult.Failure(failure.reason)
    } catch (_: ZipException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: EOFException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: MalformedJsonException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: CharacterCodingException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: IllegalStateException) {
        BackupResult.Failure(BackupError.MalformedJson)
    } catch (_: NumberFormatException) {
        BackupResult.Failure(BackupError.InvalidField)
    } catch (_: DateTimeParseException) {
        BackupResult.Failure(BackupError.InvalidField)
    }

    private inline fun <T> writeRows(writer: BufferedWriter, name: String, rows: List<T>, writeRow: (T) -> Unit) {
        writer.write(",\"")
        writer.write(name)
        writer.write("\":[")
        rows.forEachIndexed { index, row ->
            if (index > 0) writer.write(",")
            writeRow(row)
        }
        writer.write("]")
    }

    private inline fun <T> readArray(reader: JsonReader, max: Int, readItem: (JsonReader) -> T): List<T> {
        val list = ArrayList<T>()
        reader.beginArray()
        while (reader.hasNext()) {
            checkSnapshot(list.size < max, BackupError.CollectionLimit)
            list.add(readItem(reader))
        }
        reader.endArray()
        return list
    }

    private fun readObjectMap(reader: JsonReader): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            checkSnapshot(!map.containsKey(key), BackupError.DuplicateField)
            checkSnapshot(map.size < MAX_OBJECT_FIELDS, BackupError.UnknownField)
            map[key] = when (reader.peek()) {
                JsonToken.NULL -> { reader.nextNull(); null }
                JsonToken.BOOLEAN -> reader.nextBoolean()
                JsonToken.NUMBER -> readLong(reader)
                JsonToken.STRING -> reader.nextString()
                else -> throw InvalidSnapshot(BackupError.InvalidField)
            }
        }
        reader.endObject()
        return map
    }

    private fun readVehicle(reader: JsonReader): VehicleEntity {
        val map = readObjectMap(reader)
        val required = setOf("id", "kind", "displayLabel", "catalogKey", "productionYear", "productionYearCalendar")
        val allowed = required + setOf("tankCapacityMl", "isBiFuel")
        checkKeys(map, required, allowed)
        val year = map.optLong("productionYear")
        checkSnapshot(year == null || year in 1..9999, BackupError.InvalidVehicle)
        return VehicleEntity(
            map.reqText("id"), map.reqText("kind"), map.reqText("displayLabel"), map.optText("catalogKey"),
            year?.toInt(), map.optText("productionYearCalendar"), map.optLong("tankCapacityMl"),
            isBiFuel = map.optBool("isBiFuel", false),
        )
    }

    private fun toEntryEntity(map: Map<String, Any?>, version: Long): EntryEntity {
        val required = if (version >= BackupCodec.VERSION_V2) {
            setOf("id", "vehicleId", "category", "occurredOn", "createdAtEpochMillis", "notes", "amountRials", "fuelVolumeMl", "fuelUnitPriceRialsPerLiter")
        } else {
            setOf("id", "vehicleId", "category", "occurredOn", "createdAtEpochMillis", "notes", "amountRials", "fuelVolumeMl")
        }
        val allowed = required + setOf(
            "stationName", "isFullTank", "occurredAtMinute", "policyType", "policyExpiresOn",
            "policyReminder", "policyInsurer", "policyNumber", "policyDiscountPercent", "policyCoverageRials",
            "tags", "incomeSource", "workMinutes", "tripCount", "commissionRials",
            "fuelType", "missedPreviousFillUp",
        )
        checkKeys(map, required, allowed)
        val minute = map.optLong("occurredAtMinute")
        checkSnapshot(minute == null || minute in 0L..1439L, BackupError.InvalidEntry)
        val discount = map.optLong("policyDiscountPercent")
        checkSnapshot(discount == null || discount in 0L..100L, BackupError.InvalidEntry)
        val workMinutes = map.optLong("workMinutes")
        checkSnapshot(workMinutes == null || workMinutes in 1L..1440L, BackupError.InvalidEntry)
        val tripCount = map.optLong("tripCount")
        checkSnapshot(tripCount == null || tripCount in 1L..500L, BackupError.InvalidEntry)
        val commissionRials = map.optLong("commissionRials")
        checkSnapshot(commissionRials == null || commissionRials >= 0L, BackupError.InvalidEntry)
        return EntryEntity(
            map.reqText("id"), map.reqText("vehicleId"), map.reqText("category"), map.reqText("occurredOn"),
            map.reqLong("createdAtEpochMillis"), map.optText("notes"), map.optLong("amountRials"), map.optLong("fuelVolumeMl"),
            map.optText("stationName"), map.optBool("isFullTank", false), minute?.toInt(),
            map.optText("policyType"), map.optText("policyExpiresOn"), map.optBool("policyReminder", false),
            map.optText("policyInsurer"),
            if (version >= BackupCodec.VERSION_V2) map.optLong("fuelUnitPriceRialsPerLiter") else null,
            map.optText("policyNumber"),
            discount?.toInt(),
            map.optLong("policyCoverageRials"),
            receiptPhotoUri = null,
            tags = org.unishiasy.vehiclelog.data.normalizeEntryTags(map.optText("tags")),
            incomeSource = map.optText("incomeSource"),
            workMinutes = workMinutes?.toInt(),
            tripCount = tripCount?.toInt(),
            commissionRials = commissionRials,
            fuelType = map.optText("fuelType"),
            missedPreviousFillUp = map.optBool("missedPreviousFillUp", false),
        )
    }

    private fun readReading(reader: JsonReader): OdometerReadingEntity {
        val map = readObjectMap(reader)
        val required = setOf("id", "vehicleId", "occurredOn", "kilometers", "entryId")
        checkKeys(map, required, required)
        return OdometerReadingEntity(map.reqText("id"), map.reqText("vehicleId"), map.reqText("occurredOn"), map.reqLong("kilometers"), map.optText("entryId"))
    }

    private fun readReminder(reader: JsonReader): ReminderEntity {
        val map = readObjectMap(reader)
        val required = setOf("id", "vehicleId", "title", "dueOn", "dueKilometers", "state")
        val allowed = required + setOf("repeatIntervalMonths", "repeatIntervalKm")
        checkKeys(map, required, allowed)
        val repeatMonths = map.optLong("repeatIntervalMonths")
        checkSnapshot(repeatMonths == null || repeatMonths in 1L..120L, BackupError.InvalidReminder)
        val repeatKm = map.optLong("repeatIntervalKm")
        checkSnapshot(repeatKm == null || repeatKm > 0L, BackupError.InvalidReminder)
        return ReminderEntity(
            id = map.reqText("id"),
            vehicleId = map.reqText("vehicleId"),
            title = map.reqText("title"),
            dueOn = map.optText("dueOn"),
            dueKilometers = map.optLong("dueKilometers"),
            state = map.reqText("state"),
            repeatIntervalMonths = repeatMonths?.toInt(),
            repeatIntervalKm = repeatKm,
        )
    }

    private fun readTrip(reader: JsonReader): TripEntity {
        val map = readObjectMap(reader)
        val required = setOf("id", "vehicleId", "occurredOn", "origin", "destination", "distanceKm", "purpose", "createdAtEpochMillis")
        val allowed = required + setOf("estimatedFuelCostRials", "notes")
        checkKeys(map, required, allowed)
        return TripEntity(
            id = map.reqText("id"),
            vehicleId = map.reqText("vehicleId"),
            occurredOn = map.reqText("occurredOn"),
            origin = map.reqText("origin"),
            destination = map.reqText("destination"),
            distanceKm = map.reqLong("distanceKm"),
            purpose = map.reqText("purpose"),
            estimatedFuelCostRials = map.optLong("estimatedFuelCostRials"),
            notes = map.optText("notes"),
            createdAtEpochMillis = map.reqLong("createdAtEpochMillis"),
        )
    }

    private fun readTemplate(reader: JsonReader): EntryTemplateEntity {
        val map = readObjectMap(reader)
        val required = setOf("id", "title", "category", "createdAtEpochMillis")
        val allowed = required + setOf("amountRials", "notes", "tags")
        checkKeys(map, required, allowed)
        return EntryTemplateEntity(
            id = map.reqText("id"),
            title = map.reqText("title"),
            category = map.reqText("category"),
            amountRials = map.optLong("amountRials"),
            notes = map.optText("notes"),
            tags = org.unishiasy.vehiclelog.data.normalizeEntryTags(map.optText("tags")),
            createdAtEpochMillis = map.reqLong("createdAtEpochMillis"),
        )
    }

    private fun checkKeys(map: Map<String, Any?>, required: Set<String>, allowed: Set<String>) {
        checkSnapshot(map.keys.all { it in allowed }, BackupError.UnknownField)
        checkSnapshot(map.keys.containsAll(required), BackupError.MissingField)
    }

    private fun Map<String, Any?>.reqText(key: String): String =
        this[key] as? String ?: throw InvalidSnapshot(BackupError.InvalidField)

    private fun Map<String, Any?>.optText(key: String): String? {
        val v = this[key] ?: return null
        return v as? String ?: throw InvalidSnapshot(BackupError.InvalidField)
    }

    private fun Map<String, Any?>.reqLong(key: String): Long =
        this[key] as? Long ?: throw InvalidSnapshot(BackupError.InvalidField)

    private fun Map<String, Any?>.optLong(key: String): Long? {
        val v = this[key] ?: return null
        return v as? Long ?: throw InvalidSnapshot(BackupError.InvalidField)
    }

    private fun Map<String, Any?>.optBool(key: String, default: Boolean): Boolean {
        val v = this[key] ?: return default
        return v as? Boolean ?: throw InvalidSnapshot(BackupError.InvalidField)
    }

    private fun readLong(reader: JsonReader): Long {
        if (reader.peek() != JsonToken.NUMBER) throw InvalidSnapshot(BackupError.InvalidField)
        return reader.nextString().toLongOrNull() ?: throw InvalidSnapshot(BackupError.InvalidField)
    }

    private fun readString(reader: JsonReader): String {
        if (reader.peek() != JsonToken.STRING) throw InvalidSnapshot(BackupError.InvalidField)
        return reader.nextString()
    }

    private class BoundedInputStream(
        input: InputStream,
        private val limitBytes: Long,
    ) : FilterInputStream(input) {
        private var readBytes = 0L

        override fun read(): Int {
            val b = super.read()
            if (b != -1) {
                readBytes++
                if (readBytes > limitBytes) throw InvalidSnapshot(BackupError.SizeLimit)
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) {
                readBytes += count
                if (readBytes > limitBytes) throw InvalidSnapshot(BackupError.SizeLimit)
            }
            return count
        }
    }
}
