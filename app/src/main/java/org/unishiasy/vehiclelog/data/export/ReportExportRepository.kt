package org.unishiasy.vehiclelog.data.export

import android.content.ContentResolver
import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.openTruncatedOutputStream
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.AppearancePreferences
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal class ReportExportRepository(
    private val context: Context,
    private val vehicleRepository: VehicleRepository,
    private val ledgerRepository: LedgerRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val languageProvider: () -> AppLanguage = { AppearancePreferences.readLanguage(context) },
    private val calendarProvider: () -> CalendarSystem = { AppearancePreferences.readCalendarSystem(context) },
) {
    private val pdfRenderer by lazy { VehiclePdfReportRenderer(context) }

    suspend fun availableJalaliYears(vehicleId: String): List<Int> {
        val (entries, readings) = withContext(ioDispatcher) {
            val history = ledgerRepository.observeHistoryForVehicle(vehicleId).first()
            val allReadings = ledgerRepository.observeAllReadings(vehicleId).first()
            history to allReadings
        }
        return withContext(computeDispatcher) {
            val today = JalaliDates.captureDefaultDate(clock)
            VehicleReportBuilder.availableJalaliYears(
                entries = entries,
                readings = readings,
                today = today,
                targetVehicleId = vehicleId,
                calendarSystem = calendarProvider(),
            )
        }
    }

    fun suggestedFilename(
        type: ReportExportType,
        vehicleLabel: String,
        jalaliYear: Int? = null,
        now: Instant = clock.instant(),
        suffix: String = UUID.randomUUID().toString().take(4),
    ): String {
        val stamp = filenameFormatter.format(now.atZone(tehranZone))
        val safeSuffix = suffix.lowercase(Locale.US)
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .ifEmpty { "0000" }
        val safeVehicle = vehicleLabel.trim()
            .take(16)
            .replace(Regex("[/\\\\:*?\"<>|\\s]+"), "-")
            .trim('-')
            .ifEmpty { "vehicle" }
        return when (type) {
            ReportExportType.SELLER_MAINTENANCE_PDF ->
                "farmoon-seller-$safeVehicle-$stamp-$safeSuffix.pdf"
            ReportExportType.ANNUAL_JALALI_SUMMARY_PDF -> {
                val cal = calendarProvider()
                val year = jalaliYear ?: AppCalendar.monthOf(JalaliDates.captureDefaultDate(clock), cal)?.year
                    ?: if (cal == CalendarSystem.JALALI) 1405 else JalaliDates.captureDefaultDate(clock).year
                "farmoon-annual-$year-$safeVehicle-$stamp-$safeSuffix.pdf"
            }
            ReportExportType.CUSTOM_FILTERED_PDF ->
                "farmoon-custom-$safeVehicle-$stamp-$safeSuffix.pdf"
            ReportExportType.FULL_LEDGER_CSV ->
                "farmoon-ledger-$safeVehicle-$stamp-$safeSuffix.csv"
        }
    }

    suspend fun exportSellerHistoryPdf(vehicleId: String, uri: Uri?): ExportOutcome =
        exportWithUri(uri) { streamOpener ->
            exportSellerHistoryPdf(vehicleId, streamOpener)
        }

    suspend fun exportAnnualSummaryPdf(vehicleId: String, jalaliYear: Int, uri: Uri?): ExportOutcome =
        exportWithUri(uri) { streamOpener ->
            exportAnnualSummaryPdf(vehicleId, jalaliYear, streamOpener)
        }

    suspend fun exportFullLedgerCsv(vehicleId: String, uri: Uri?): ExportOutcome =
        exportWithUri(uri) { streamOpener ->
            exportFullLedgerCsv(vehicleId, streamOpener)
        }

    internal suspend fun exportSellerHistoryPdf(
        vehicleId: String,
        openOutput: () -> OutputStream?,
    ): ExportOutcome {
        return executeGuarded {
            val (vehicle, entries, readings) = withContext(ioDispatcher) {
                val found = vehicleRepository.findById(vehicleId) ?: return@withContext Triple(null, emptyList(), emptyList())
                val history = ledgerRepository.observeHistoryForVehicle(vehicleId).first()
                val allReadings = ledgerRepository.observeAllReadings(vehicleId).first()
                Triple(found, history, allReadings)
            }
            if (vehicle == null) return@executeGuarded ExportOutcome.VehicleNotFound
            currentCoroutineContext().ensureActive()

            val (report, pages) = withContext(computeDispatcher) {
                val today = JalaliDates.captureDefaultDate(clock)
                val lang = languageProvider()
                val cal = calendarProvider()
                val built = VehicleReportBuilder.buildSellerHistoryReport(vehicle, entries, readings, today, cal, lang)
                built to pdfRenderer.buildSellerPages(built, lang, cal)
            }
            currentCoroutineContext().ensureActive()

            withContext(ioDispatcher) {
                val out = openOutput() ?: return@withContext ExportOutcome.FileUnavailable
                out.use { stream ->
                    pdfRenderer.renderPages(pages, stream)
                }
                ExportOutcome.Success(ReportExportType.SELLER_MAINTENANCE_PDF, report.totalServiceCount)
            }
        }
    }

    internal suspend fun exportAnnualSummaryPdf(
        vehicleId: String,
        jalaliYear: Int,
        openOutput: () -> OutputStream?,
    ): ExportOutcome {
        return executeGuarded {
            val (vehicle, entries, readings) = withContext(ioDispatcher) {
                val found = vehicleRepository.findById(vehicleId) ?: return@withContext Triple(null, emptyList(), emptyList())
                val history = ledgerRepository.observeHistoryForVehicle(vehicleId).first()
                val allReadings = ledgerRepository.observeAllReadings(vehicleId).first()
                Triple(found, history, allReadings)
            }
            if (vehicle == null) return@executeGuarded ExportOutcome.VehicleNotFound
            currentCoroutineContext().ensureActive()

            val (report, pages) = withContext(computeDispatcher) {
                val today = JalaliDates.captureDefaultDate(clock)
                val lang = languageProvider()
                val cal = calendarProvider()
                val built = VehicleReportBuilder.buildAnnualJalaliSummaryReport(vehicle, jalaliYear, entries, readings, today, cal, lang)
                built to pdfRenderer.buildAnnualPages(built, lang)
            }
            currentCoroutineContext().ensureActive()

            withContext(ioDispatcher) {
                val out = openOutput() ?: return@withContext ExportOutcome.FileUnavailable
                out.use { stream ->
                    pdfRenderer.renderPages(pages, stream)
                }
                ExportOutcome.Success(ReportExportType.ANNUAL_JALALI_SUMMARY_PDF, report.entryCount)
            }
        }
    }

    internal suspend fun exportCustomFilteredPdf(
        vehicleId: String,
        range: CustomReportRange,
        selectedCategories: Set<String>,
        openOutput: () -> OutputStream?,
    ): ExportOutcome {
        return executeGuarded {
            val (vehicle, entries, readings) = withContext(ioDispatcher) {
                val found = vehicleRepository.findById(vehicleId) ?: return@withContext Triple(null, emptyList(), emptyList())
                val history = ledgerRepository.observeHistoryForVehicle(vehicleId).first()
                val allReadings = ledgerRepository.observeAllReadings(vehicleId).first()
                Triple(found, history, allReadings)
            }
            if (vehicle == null) return@executeGuarded ExportOutcome.VehicleNotFound
            currentCoroutineContext().ensureActive()

            val (report, pages) = withContext(computeDispatcher) {
                val today = JalaliDates.captureDefaultDate(clock)
                val lang = languageProvider()
                val cal = calendarProvider()
                val built = VehicleReportBuilder.buildCustomFilteredReport(
                    vehicle = vehicle,
                    entries = entries,
                    readings = readings,
                    range = range,
                    selectedCategories = selectedCategories,
                    today = today,
                    calendarSystem = cal,
                    language = lang,
                )
                built to pdfRenderer.buildSellerPages(built, lang, cal)
            }
            currentCoroutineContext().ensureActive()

            withContext(ioDispatcher) {
                val out = openOutput() ?: return@withContext ExportOutcome.FileUnavailable
                out.use { stream ->
                    pdfRenderer.renderPages(pages, stream)
                }
                ExportOutcome.Success(ReportExportType.CUSTOM_FILTERED_PDF, report.totalServiceCount)
            }
        }
    }

    internal suspend fun exportFullLedgerCsv(
        vehicleId: String,
        openOutput: () -> OutputStream?,
    ): ExportOutcome {
        return executeGuarded {
            val (vehicle, entries) = withContext(ioDispatcher) {
                val found = vehicleRepository.findById(vehicleId) ?: return@withContext null to emptyList()
                val history = ledgerRepository.observeHistoryForVehicle(vehicleId).first()
                found to history
            }
            if (vehicle == null) return@executeGuarded ExportOutcome.VehicleNotFound
            currentCoroutineContext().ensureActive()

            val filtered = withContext(computeDispatcher) {
                entries.filter { it.vehicleId == vehicle.id }
            }
            currentCoroutineContext().ensureActive()

            withContext(ioDispatcher) {
                val out = openOutput() ?: return@withContext ExportOutcome.FileUnavailable
                val count = out.use { stream ->
                    VehicleCsvExporter.writeCsv(vehicle, filtered, stream, languageProvider(), calendarProvider())
                }
                ExportOutcome.Success(ReportExportType.FULL_LEDGER_CSV, count)
            }
        }
    }

    private suspend fun exportWithUri(
        uri: Uri?,
        block: suspend (() -> OutputStream?) -> ExportOutcome,
    ): ExportOutcome {
        if (uri == null) return ExportOutcome.Canceled
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return ExportOutcome.FileUnavailable
        return block { context.contentResolver.openTruncatedOutputStream(uri) }
    }

    private suspend fun executeGuarded(block: suspend () -> ExportOutcome): ExportOutcome = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SQLiteException) {
        ExportOutcome.StorageFailure
    } catch (_: IllegalStateException) {
        ExportOutcome.StorageFailure
    } catch (_: IOException) {
        ExportOutcome.FileUnavailable
    } catch (_: SecurityException) {
        ExportOutcome.FileUnavailable
    } catch (_: IllegalArgumentException) {
        ExportOutcome.FileUnavailable
    }

    companion object {
        private val tehranZone: ZoneId = ZoneId.of("Asia/Tehran")
        private val filenameFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    }
}
