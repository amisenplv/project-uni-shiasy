package org.unishiasy.vehiclelog.data.export

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity

class VehicleCsvExporterTest {

    private val vehicle = VehicleEntity(
        id = "veh-1",
        kind = "car",
        displayLabel = "تارا اتومات",
        productionYear = 1403,
        productionYearCalendar = "solar_hijri",
    )

    @Test
    fun emptyVehicleEmitsUtf8BomAndCrlfHeaderRowOnly() {
        val out = ByteArrayOutputStream()
        val count = VehicleCsvExporter.writeCsv(vehicle, emptyList(), out)

        assertEquals(0, count)
        val bytes = out.toByteArray()
        assertTrue(bytes.size >= 3)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])

        val csv = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        assertTrue("Header must terminate with CRLF", csv.contains("\r\n"))
        val rows = parseCsvRows(csv)
        assertEquals(1, rows.size)
        assertEquals(13, rows[0].size)
        assertEquals("خودرو", rows[0][0])
        assertFalse("CSV output must never contain em-dash", csv.contains("—"))
    }

    @Test
    fun exportsJalaliDatesPersianCategoriesTomanHalfAndFuelDetails() {
        val entries = listOf(
            HistoryEntry(
                id = "e-fuel",
                vehicleId = "veh-1",
                category = "fuel",
                occurredOn = "2026-03-21", // 1405/01/01
                createdAtEpochMillis = 2_000L,
                notes = "سوخت‌گیری کامل",
                amountRials = 1_500_005L, // 150000.5 Toman
                fuelVolumeMl = 50_250L, // 50.25 L
                linkedOdometerKm = 18_200L,
                stationName = "جایگاه آزادی",
                isFullTank = true,
                occurredAtMinute = 870, // 14:30
                fuelUnitPriceRialsPerLiter = 30_000L, // 3000 Toman/L
            ),
            HistoryEntry(
                id = "e-ins",
                vehicleId = "veh-1",
                category = "insurance",
                occurredOn = "2026-03-20", // 1404/12/29
                createdAtEpochMillis = 1_000L,
                notes = null,
                amountRials = 42_000_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = null,
                policyType = "third_party",
                policyExpiresOn = "2027-03-20",
                policyReminder = true,
                policyInsurer = "بیمه ایران",
            ),
        )

        val out = ByteArrayOutputStream()
        val count = VehicleCsvExporter.writeCsv(vehicle, entries, out)

        assertEquals(2, count)
        val csv = decodeBomCsv(out.toByteArray())
        val rows = parseCsvRows(csv)
        assertEquals(3, rows.size)

        val fuelRow = rows[1]
        assertEquals("تارا اتومات", fuelRow[0])
        assertEquals("۱۴۰۵/۰۱/۰۱", fuelRow[1])
        assertEquals("2026-03-21", fuelRow[2])
        assertEquals("۱۴:۳۰", fuelRow[3])
        assertEquals("سوخت", fuelRow[4])
        assertEquals("150000.5", fuelRow[5])
        assertEquals("50.25", fuelRow[6])
        assertEquals("بله", fuelRow[7])
        assertEquals("3000", fuelRow[8])
        assertEquals("جایگاه آزادی", fuelRow[9])
        assertEquals("18200", fuelRow[10])
        assertEquals("", fuelRow[11])
        assertEquals("سوخت‌گیری کامل", fuelRow[12])

        val insRow = rows[2]
        assertEquals("بیمه", insRow[4])
        assertTrue(insRow[11].contains("شخص ثالث"))
        assertTrue(insRow[11].contains("بیمه ایران"))
    }

    @Test
    fun isolatesSingleVehicleAndExcludesOtherVehicles() {
        val entries = listOf(
            HistoryEntry(
                id = "e-1",
                vehicleId = "veh-1",
                category = "wash",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 1_000L,
                notes = "فقط خودرو اول",
                amountRials = 2_000_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = null,
            ),
            HistoryEntry(
                id = "e-other",
                vehicleId = "veh-2",
                category = "repair",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 2_000L,
                notes = "نشت خودرو دوم",
                amountRials = 9_000_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = null,
            ),
        )

        val out = ByteArrayOutputStream()
        val count = VehicleCsvExporter.writeCsv(vehicle, entries, out)

        assertEquals(1, count)
        val csv = decodeBomCsv(out.toByteArray())
        assertTrue(csv.contains("فقط خودرو اول"))
        assertFalse(csv.contains("نشت خودرو دوم"))
    }

    @Test
    fun escapesRfc4180QuotesCommasNewlinesAndPreservesMixedDirectionText() {
        val entries = listOf(
            HistoryEntry(
                id = "e-bidi",
                vehicleId = "veh-1",
                category = "parts",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 2_000L,
                notes = "سرویس \"ویژه\" با\r\nدو خط، Bosch 12V باتری",
                amountRials = 4_500_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = 12_000L,
                stationName = "تعمیرگاه مرکزی, بخش ۱",
            ),
        )

        val out = ByteArrayOutputStream()
        VehicleCsvExporter.writeCsv(vehicle, entries, out)

        val csv = decodeBomCsv(out.toByteArray())
        val rows = parseCsvRows(csv)
        assertEquals(2, rows.size)
        assertEquals("تعمیرگاه مرکزی, بخش ۱", rows[1][9])
        assertEquals("سرویس \"ویژه\" با\r\nدو خط، Bosch 12V باتری", rows[1][12])
    }

    @Test
    fun neutralizesFormulaInjectionBeforeRfc4180Quoting() {
        val payloads = listOf(
            "=1+1",
            "-2+3",
            "@SUM",
            "+123",
            "  =1+1",
            "=SUM(A1),\"آزادی\"",
            "+cmd|' /C calc'!A0\nخط دوم",
            "\t=HYPERLINK(\"x\")",
            "\r=2+2",
            "\n@EXEC",
        )
        val entries = payloads.mapIndexed { idx, payload ->
            HistoryEntry(
                id = "inj-$idx",
                vehicleId = "veh-1",
                category = "other",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 1_000L + idx,
                notes = payload,
                amountRials = 100_000L,
                fuelVolumeMl = null,
                linkedOdometerKm = null,
                stationName = payload,
            )
        }

        val out = ByteArrayOutputStream()
        VehicleCsvExporter.writeCsv(vehicle, entries, out)
        val csv = decodeBomCsv(out.toByteArray())

        listOf(",=1+1", ",\"=1+1", ",-2+3", ",\"-2+3", ",@SUM", ",\"@SUM", ",+123", ",\"+123", ",\"=SUM(", ",\"+cmd")
            .forEach { dangerous ->
                assertFalse("Raw CSV must not contain $dangerous", csv.contains(dangerous))
            }

        val rows = parseCsvRows(csv)
        assertEquals(payloads.size + 1, rows.size)
        for (row in rows.drop(1)) {
            for (cell in listOf(row[9], row[12])) {
                val trimmed = cell.trimStart()
                assertFalse("Trimmed cell '$cell' must not start with '='", trimmed.startsWith("="))
                assertFalse("Trimmed cell '$cell' must not start with '+'", trimmed.startsWith("+"))
                assertFalse("Trimmed cell '$cell' must not start with '-'", trimmed.startsWith("-"))
                assertFalse("Trimmed cell '$cell' must not start with '@'", trimmed.startsWith("@"))
                assertTrue("Neutralized cell must start with apostrophe", cell.startsWith("'"))
            }
        }
        assertTrue(csv.contains("آزادی"))
        assertTrue(csv.contains("خط دوم"))
    }

    @Test
    fun handlesLargeRialAmountsAndUnpricedServiceEntriesWithoutOverflow() {
        val entries = listOf(
            HistoryEntry(
                id = "e-max",
                vehicleId = "veh-1",
                category = "repair",
                occurredOn = "2026-03-21",
                createdAtEpochMillis = 2_000L,
                notes = "مبلغ بزرگ",
                amountRials = Long.MAX_VALUE,
                fuelVolumeMl = null,
                linkedOdometerKm = 99_000L,
            ),
            HistoryEntry(
                id = "e-unpriced",
                vehicleId = "veh-1",
                category = "oil_change",
                occurredOn = "2026-03-20",
                createdAtEpochMillis = 1_000L,
                notes = "بدون مبلغ",
                amountRials = null,
                fuelVolumeMl = null,
                linkedOdometerKm = 98_500L,
            ),
        )

        val out = ByteArrayOutputStream()
        val count = VehicleCsvExporter.writeCsv(vehicle, entries, out)

        assertEquals(2, count)
        val rows = parseCsvRows(decodeBomCsv(out.toByteArray()))
        assertEquals("922337203685477580.7", rows[1][5])
        assertEquals("", rows[2][5])
    }

    @Test
    fun buffersBomWithHeaderAcrossEmptySingleAndOver32KbStreamsWithoutClosingCallerStream() {
        val expectedHeaderBytes = (
            listOf(
                "خودرو",
                "تاریخ شمسی",
                "تاریخ میلادی",
                "ساعت",
                "دسته‌بندی",
                "مبلغ (تومان)",
                "حجم سوخت (لیتر)",
                "باک پر",
                "نرخ هر لیتر (تومان)",
                "نام جایگاه",
                "کارکرد (کیلومتر)",
                "جزئیات بیمه",
                "یادداشت",
            ).joinToString(",") + "\r\n"
            ).toByteArray(Charsets.UTF_8)
        val expectedBomPlusHeader = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + expectedHeaderBytes

        // 1) Empty dataset (0 entries)
        val emptyBytes = exportWithFlushTracking(
            entries = emptyList(),
            expectedCount = 0,
            expectedBomPlusHeader = expectedBomPlusHeader,
        )
        val emptyRows = parseCsvRows(decodeBomCsv(emptyBytes))
        assertEquals(1, emptyRows.size)
        assertEquals(13, emptyRows[0].size)

        // 2) Single-entry dataset (1 entry)
        val singleEntry = HistoryEntry(
            id = "single-1",
            vehicleId = "veh-1",
            category = "fuel",
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 2_000L,
            notes = "تک ردیف، آزمایشی",
            amountRials = 1_500_005L,
            fuelVolumeMl = 50_250L,
            linkedOdometerKm = 18_200L,
            stationName = "=SUM(A1)",
            isFullTank = true,
            occurredAtMinute = 870,
            fuelUnitPriceRialsPerLiter = 30_000L,
        )
        val singleBytes = exportWithFlushTracking(
            entries = listOf(singleEntry),
            expectedCount = 1,
            expectedBomPlusHeader = expectedBomPlusHeader,
        )
        val singleRows = parseCsvRows(decodeBomCsv(singleBytes))
        assertEquals(2, singleRows.size)
        assertEquals(13, singleRows[1].size)
        assertEquals("'=SUM(A1)", singleRows[1][9])

        // 3) 500-entry (>32KB) dataset with mixed-direction text, RFC 4180 chars, and formula payloads
        val baseDate = LocalDate.of(2025, 3, 21)
        val categories = listOf("fuel", "oil_change", "repair", "insurance", "wash", "parts", "other")
        val formulaPayloads = listOf(
            "=1+1",
            "-2+3",
            "@SUM",
            "+123",
            "  =1+1",
            "=SUM(A1),\"آزادی\"",
            "+cmd|' /C calc'!A0\nخط دوم",
            "\t=HYPERLINK(\"x\")",
            "\r=2+2",
            "\n@EXEC",
        )
        val largeEntries = (0 until 500).map { idx ->
            val category = categories[idx % categories.size]
            val payload = formulaPayloads[idx % formulaPayloads.size]
            val occurredOn = baseDate.plusDays(idx.toLong()).toString()
            HistoryEntry(
                id = "bulk-$idx",
                vehicleId = "veh-1",
                category = category,
                occurredOn = occurredOn,
                createdAtEpochMillis = 10_000L + idx,
                notes = if (idx % 2 == 0) payload else "سرویس دوره $idx، قطعه \"Bosch 12V\" و فیلتر اصلی",
                amountRials = 1_500_000L + (idx * 10_000L),
                fuelVolumeMl = if (category == "fuel") 40_000L + (idx % 15) * 500L else null,
                linkedOdometerKm = 10_000L + (idx * 250L),
                stationName = payload,
                isFullTank = category == "fuel" && idx % 2 == 0,
                occurredAtMinute = (8 * 60 + idx) % 1440,
                policyType = if (category == "insurance") "third_party" else null,
                policyExpiresOn = if (category == "insurance") baseDate.plusDays(idx.toLong() + 365L).toString() else null,
                policyReminder = category == "insurance",
                policyInsurer = if (category == "insurance") "بیمه ایران" else null,
                fuelUnitPriceRialsPerLiter = if (category == "fuel") 30_000L else null,
            )
        }
        val excludedOtherVehicleEntry = HistoryEntry(
            id = "bulk-other-veh",
            vehicleId = "veh-2",
            category = "repair",
            occurredOn = "2026-03-21",
            createdAtEpochMillis = 999_999L,
            notes = "رکورد خودروی دیگر نباید صادر شود",
            amountRials = 5_000_000L,
            fuelVolumeMl = null,
            linkedOdometerKm = 50_000L,
        )

        val largeBytes = exportWithFlushTracking(
            entries = largeEntries + excludedOtherVehicleEntry,
            expectedCount = 500,
            expectedBomPlusHeader = expectedBomPlusHeader,
        )
        assertTrue(
            "500-entry export must exceed 32KB (32,768 bytes), got ${largeBytes.size}",
            largeBytes.size > 32 * 1024,
        )

        val csv = decodeBomCsv(largeBytes)
        assertFalse(csv.contains("رکورد خودروی دیگر نباید صادر شود"))
        listOf(
            ",=1+1",
            ",\"=1+1",
            ",-2+3",
            ",\"-2+3",
            ",@SUM",
            ",\"@SUM",
            ",+123",
            ",\"+123",
            ",\"=SUM(",
            ",\"+cmd",
            ",\"\t=HYPERLINK",
            ",\"\r=2+2",
            ",\"\n@EXEC",
        ).forEach { dangerous ->
            assertFalse("Raw CSV must not contain un-neutralized $dangerous", csv.contains(dangerous))
        }

        val rows = parseCsvRows(csv)
        assertEquals(501, rows.size)
        for (row in rows) {
            assertEquals(13, row.size)
            for (cell in row) {
                val trimmed = cell.trimStart()
                if (trimmed.isNotEmpty()) {
                    assertFalse("Trimmed cell '$cell' must not start with '='", trimmed.startsWith("="))
                    assertFalse("Trimmed cell '$cell' must not start with '+'", trimmed.startsWith("+"))
                    assertFalse("Trimmed cell '$cell' must not start with '-'", trimmed.startsWith("-"))
                    assertFalse("Trimmed cell '$cell' must not start with '@'", trimmed.startsWith("@"))
                }
            }
        }
        val dataRows = rows.drop(1)
        assertEquals(500, dataRows.size)
        for (i in 0 until dataRows.lastIndex) {
            assertTrue(
                "Rows must remain sorted by descending occurredOn",
                dataRows[i][2] > dataRows[i + 1][2],
            )
        }
        for (row in dataRows) {
            assertEquals("تارا اتومات", row[0])
            assertTrue("Neutralized station cell must start with apostrophe: ${row[9]}", row[9].startsWith("'"))
            val afterQuote = row[9].substring(1).trimStart()
            assertTrue(
                "Expected neutralized formula prefix in station cell: ${row[9]}",
                afterQuote.firstOrNull() in setOf('=', '+', '-', '@'),
            )
        }
    }

    private fun exportWithFlushTracking(
        entries: List<HistoryEntry>,
        expectedCount: Int,
        expectedBomPlusHeader: ByteArray,
    ): ByteArray {
        val stream = FlushTrackingOutputStream()
        val count = VehicleCsvExporter.writeCsv(vehicle, entries, stream)
        assertEquals(expectedCount, count)
        assertFalse("Caller stream must never be closed by writeCsv", stream.closed)
        assertFalse("close event must never be recorded", "close" in stream.events)
        assertTrue("Expected at least one write call", stream.writeChunkSizes.isNotEmpty())

        val firstChunkSize = stream.writeChunkSizes.first()
        assertTrue(
            "First write chunk must be strictly > 3 bytes (never BOM alone); chunks=${stream.writeChunkSizes}",
            firstChunkSize > 3,
        )
        assertTrue(
            "First write chunk ($firstChunkSize bytes) must contain UTF-8 BOM + CSV header (${expectedBomPlusHeader.size} bytes); chunks=${stream.writeChunkSizes}",
            firstChunkSize >= expectedBomPlusHeader.size,
        )

        val bytes = stream.toByteArray()
        assertEquals(bytes.size, stream.writeChunkSizes.sum())
        assertTrue(
            "Output must begin with UTF-8 BOM + CSV header",
            bytes.size >= expectedBomPlusHeader.size &&
                bytes.copyOfRange(0, expectedBomPlusHeader.size).contentEquals(expectedBomPlusHeader),
        )

        // Confirm caller still owns an open stream after writeCsv returns.
        stream.write('\n'.code)
        stream.flush()
        assertFalse(stream.closed)
        return bytes
    }

    private class FlushTrackingOutputStream : OutputStream() {
        private val delegate = ByteArrayOutputStream()
        val writeChunkSizes = mutableListOf<Int>()
        val events = mutableListOf<String>()
        var closed: Boolean = false
            private set

        override fun write(b: Int) {
            if (closed) throw IOException("Stream already closed")
            delegate.write(b)
            writeChunkSizes.add(1)
            events.add("write(1)")
        }

        override fun write(b: ByteArray) {
            write(b, 0, b.size)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (closed) throw IOException("Stream already closed")
            if (off < 0 || len < 0 || off + len > b.size) {
                throw IndexOutOfBoundsException("off=$off len=$len size=${b.size}")
            }
            if (len == 0) return
            delegate.write(b, off, len)
            writeChunkSizes.add(len)
            events.add("write($len)")
        }

        override fun flush() {
            if (closed) throw IOException("Stream already closed")
            delegate.flush()
            events.add("flush")
        }

        override fun close() {
            closed = true
            events.add("close")
        }

        fun toByteArray(): ByteArray = delegate.toByteArray()
    }

    private fun decodeBomCsv(bytes: ByteArray): String {
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }

    private fun parseCsvRows(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < csv.length && csv[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < csv.length && csv[i + 1] == '\n') i++
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
