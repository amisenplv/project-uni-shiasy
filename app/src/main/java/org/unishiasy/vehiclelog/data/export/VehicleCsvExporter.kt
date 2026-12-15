package org.unishiasy.vehiclelog.data.export

import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.math.BigDecimal
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.ui.ledger.formatEntryTime
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal object VehicleCsvExporter {
    private val FORMULA_LEADING_CHARS = setOf('=', '+', '-', '@', '\t', '\r', '\n')
    private val FORMULA_TRIMMED_CHARS = setOf('=', '+', '-', '@')
    private const val CRLF = "\r\n"

    private val headersFa = listOf(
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
    )

    private fun headersFor(language: AppLanguage, calendarSystem: CalendarSystem): List<String> =
        when (language) {
            AppLanguage.PERSIAN -> if (calendarSystem == CalendarSystem.JALALI) {
                headersFa
            } else {
                headersFa.toMutableList().apply { set(1, "تاریخ") }
            }
            AppLanguage.ENGLISH -> listOf(
                "Vehicle",
                if (calendarSystem == CalendarSystem.JALALI) "Jalali Date" else "Date",
                "ISO Date",
                "Time",
                "Category",
                "Amount (Toman)",
                "Fuel Volume (L)",
                "Full Tank",
                "Price/L (Toman)",
                "Station",
                "Odometer (km)",
                "Insurance Details",
                "Notes",
            )
        }

    fun writeCsv(
        vehicle: VehicleEntity,
        entries: List<HistoryEntry>,
        outputStream: OutputStream,
        language: AppLanguage = AppLanguage.PERSIAN,
        calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    ): Int {
        val writer = BufferedWriter(OutputStreamWriter(outputStream, Charsets.UTF_8))
        writer.append('\uFEFF')

        writeCsvRow(writer, headersFor(language, calendarSystem))

        val vehicleEntries = entries
            .filter { it.vehicleId == vehicle.id }
            .sortedWith(
                compareByDescending<HistoryEntry> { it.occurredOn }
                    .thenByDescending { it.occurredAtMinute ?: Int.MIN_VALUE }
                    .thenByDescending { it.createdAtEpochMillis }
                    .thenBy { it.id },
            )

        for (entry in vehicleEntries) {
            val isFuel = entry.category.equals("fuel", ignoreCase = true)
            val formattedDate = AppCalendar.formatDateInput(entry.occurredOn, calendarSystem, language) ?: ""
            val time = formatEntryTime(entry.occurredAtMinute, language).orEmpty()
            val categoryLabel = VehicleReportBuilder.categoryLabel(entry.category, language)
            val amountToman = entry.amountRials?.takeIf { it > 0L }?.let(::formatDecimalRialsAsToman).orEmpty()
            val fuelLiters = entry.fuelVolumeMl?.takeIf { it > 0L }?.let { ml ->
                BigDecimal.valueOf(ml, 3).stripTrailingZeros().toPlainString()
            }.orEmpty()
            val fullTank = if (isFuel) {
                when (language) {
                    AppLanguage.PERSIAN -> if (entry.isFullTank) "بله" else "خیر"
                    AppLanguage.ENGLISH -> if (entry.isFullTank) "Yes" else "No"
                }
            } else {
                ""
            }
            val unitPriceToman = if (isFuel) {
                Money.effectiveFuelUnitPriceRialsPerLiter(
                    explicitUnitPriceRialsPerLiter = entry.fuelUnitPriceRialsPerLiter,
                    amountRials = entry.amountRials,
                    fuelVolumeMl = entry.fuelVolumeMl,
                )?.let(::formatDecimalRialsAsToman).orEmpty()
            } else {
                ""
            }
            val stationName = entry.stationName.orEmpty()
            val odometerKm = entry.linkedOdometerKm?.toString().orEmpty()
            val policyDetails = VehicleReportBuilder.policySummary(entry, calendarSystem, language).orEmpty()
            val notes = entry.notes.orEmpty()

            writeCsvRow(
                writer,
                listOf(
                    vehicle.displayLabel,
                    formattedDate,
                    entry.occurredOn,
                    time,
                    categoryLabel,
                    amountToman,
                    fuelLiters,
                    fullTank,
                    unitPriceToman,
                    stationName,
                    odometerKm,
                    policyDetails,
                    notes,
                ),
            )
        }

        writer.flush()
        return vehicleEntries.size
    }

    internal fun formatCell(raw: String): String {
        val neutralized = neutralizeFormulaInjection(raw)
        return escapeRfc4180(neutralized)
    }

    private fun neutralizeFormulaInjection(raw: String): String {
        if (raw.isEmpty()) return raw
        val firstChar = raw[0]
        val trimmedFirst = raw.trimStart().firstOrNull()
        val dangerous = firstChar in FORMULA_LEADING_CHARS ||
            (trimmedFirst != null && trimmedFirst in FORMULA_TRIMMED_CHARS)
        return if (dangerous) "'$raw" else raw
    }

    private fun escapeRfc4180(value: String): String {
        val needsQuoting = value.indexOfAny(charArrayOf(',', '"', '\r', '\n')) >= 0
        if (!needsQuoting) return value
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun writeCsvRow(writer: BufferedWriter, cells: List<String>) {
        for (index in cells.indices) {
            if (index > 0) writer.append(',')
            writer.append(formatCell(cells[index]))
        }
        writer.append(CRLF)
    }

    private fun formatDecimalRialsAsToman(rials: Long): String =
        BigDecimal.valueOf(rials, 1).stripTrailingZeros().toPlainString()
}
