package org.unishiasy.vehiclelog.ui.tools

import android.content.ContentResolver
import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.openTruncatedOutputStream
import org.unishiasy.vehiclelog.data.export.CustomReportRange
import org.unishiasy.vehiclelog.data.export.ExportOutcome
import org.unishiasy.vehiclelog.data.export.ReportExportRepository
import org.unishiasy.vehiclelog.data.export.ReportExportType
import org.unishiasy.vehiclelog.data.export.ShareExportHelper
import org.unishiasy.vehiclelog.data.export.VehicleReportBuilder
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal enum class ExportStatusTone { Info, Success, Error }

internal data class ExportStatusBanner(
    @param:StringRes val messageRes: Int,
    val tone: ExportStatusTone,
)

internal data class ReportsExportUiState(
    val vehicleId: String? = null,
    val vehicle: VehicleEntity? = null,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val entryCount: Int = 0,
    val serviceEntryCount: Int = 0,
    val availableYears: List<Int> = emptyList(),
    val selectedAnnualYear: Int = 1405,
    val customRange: CustomReportRange = CustomReportRange.ALL_TIME,
    val customCategories: Set<String> = DEFAULT_CUSTOM_CATEGORIES,
    val pendingReportType: ReportExportType? = null,
    val activeExportType: ReportExportType? = null,
    val statusBanner: ExportStatusBanner? = null,
) {
    val isExporting: Boolean get() = activeExportType != null
    val isEmptyLedger: Boolean get() = !isLoading && vehicle != null && entryCount == 0
    val canTriggerExport: Boolean get() = vehicle != null && !isLoading && activeExportType == null
    val canTriggerCustomExport: Boolean get() = canTriggerExport && customCategories.isNotEmpty()

    companion object {
        val DEFAULT_CUSTOM_CATEGORIES: Set<String> = setOf(
            "fuel",
            "oil_change",
            "repair",
            "insurance",
            "wash",
            "parts",
            "other",
        )
    }
}

internal class ReportsExportViewModel(
    private val exportRepository: ReportExportRepository,
    private val vehicleRepository: VehicleRepository,
    private val ledgerRepository: LedgerRepository,
    private val resolver: ContentResolver,
    private val clock: Clock = Clock.systemUTC(),
    private val savedStateHandle: SavedStateHandle? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val calendarSystem: StateFlow<CalendarSystem> = MutableStateFlow(CalendarSystem.JALALI),
) : ViewModel() {

    private val mutableState = MutableStateFlow(restoreInitialState(savedStateHandle, clock, calendarSystem.value))
    val state = mutableState.asStateFlow()

    private var observedVehicleId: String? = null
    private var lastNonNullVehicleId: String? = null
    private var hasBoundVehicle: Boolean = false
    private var observationJob: Job? = null

    fun setVehicleId(vehicleId: String?) {
        if (hasBoundVehicle && observedVehicleId == vehicleId && (vehicleId == null || observationJob != null)) {
            return
        }
        val switchingBetweenVehicles = lastNonNullVehicleId != null &&
            vehicleId != null &&
            lastNonNullVehicleId != vehicleId

        hasBoundVehicle = true
        observedVehicleId = vehicleId
        if (vehicleId != null) {
            lastNonNullVehicleId = vehicleId
        }
        savedStateHandle?.set(KEY_VEHICLE_ID, vehicleId)
        observationJob?.cancel()

        val currentYear = currentJalaliYear()
        if (vehicleId == null) {
            observationJob = null
            mutableState.update { current ->
                val years = defaultYears(currentYear)
                current.copy(
                    vehicleId = null,
                    vehicle = null,
                    isLoading = false,
                    loadFailed = false,
                    entryCount = 0,
                    serviceEntryCount = 0,
                    availableYears = years,
                    selectedAnnualYear = current.selectedAnnualYear.takeIf { it in years } ?: currentYear,
                    statusBanner = if (switchingBetweenVehicles) null else current.statusBanner,
                )
            }
            return
        }

        mutableState.update { current ->
            current.copy(
                vehicleId = vehicleId,
                vehicle = if (switchingBetweenVehicles) null else current.vehicle,
                isLoading = true,
                loadFailed = false,
                entryCount = if (switchingBetweenVehicles) 0 else current.entryCount,
                serviceEntryCount = if (switchingBetweenVehicles) 0 else current.serviceEntryCount,
                statusBanner = if (switchingBetweenVehicles) null else current.statusBanner,
            )
        }

        observationJob = viewModelScope.launch {
            combine(
                vehicleRepository.observeAll(),
                ledgerRepository.observeHistoryForVehicle(vehicleId),
                ledgerRepository.observeAllReadings(vehicleId),
                calendarSystem,
            ) { vehicles, entries, readings, activeCalendar ->
                val vehicle = vehicles.firstOrNull { it.id == vehicleId }
                val vehicleEntries = entries.filter { it.vehicleId == vehicleId }
                val vehicleReadings = readings.filter { it.vehicleId == vehicleId }
                val today = JalaliDates.captureDefaultDate(clock)
                val years = VehicleReportBuilder.availableJalaliYears(
                    entries = vehicleEntries,
                    readings = vehicleReadings,
                    today = today,
                    targetVehicleId = vehicleId,
                    calendarSystem = activeCalendar,
                )
                val serviceCount = vehicleEntries.count {
                    !it.category.equals("fuel", ignoreCase = true) && !it.category.equals("income", ignoreCase = true)
                }
                ObservedVehicleSnapshot(
                    vehicle = vehicle,
                    entryCount = vehicleEntries.size,
                    serviceEntryCount = serviceCount,
                    availableYears = years,
                )
            }
                .flowOn(computeDispatcher)
                .catch { error ->
                    if (error is CancellationException) throw error
                    if (error is SQLiteException || error is IllegalStateException) {
                        mutableState.update { current ->
                            current.copy(
                                isLoading = false,
                                loadFailed = true,
                            )
                        }
                    } else {
                        throw error
                    }
                }
                .collect { snapshot ->
                    mutableState.update { current ->
                        val resolvedYear = if (current.selectedAnnualYear in snapshot.availableYears) {
                            current.selectedAnnualYear
                        } else {
                            snapshot.availableYears.firstOrNull() ?: currentYear
                        }
                        savedStateHandle?.set(KEY_SELECTED_YEAR, resolvedYear)
                        current.copy(
                            vehicle = snapshot.vehicle,
                            isLoading = false,
                            loadFailed = false,
                            entryCount = snapshot.entryCount,
                            serviceEntryCount = snapshot.serviceEntryCount,
                            availableYears = snapshot.availableYears,
                            selectedAnnualYear = resolvedYear,
                        )
                    }
                }
        }
    }

    fun selectAnnualYear(year: Int) {
        val current = mutableState.value
        if (current.isExporting || year !in current.availableYears) return
        savedStateHandle?.set(KEY_SELECTED_YEAR, year)
        mutableState.update { it.copy(selectedAnnualYear = year) }
    }

    fun selectCustomRange(range: CustomReportRange) {
        val current = mutableState.value
        if (current.isExporting) return
        mutableState.update { it.copy(customRange = range) }
    }

    fun toggleCustomCategory(categoryKey: String) {
        val current = mutableState.value
        if (current.isExporting) return
        mutableState.update { state ->
            val updated = if (categoryKey in state.customCategories) {
                state.customCategories - categoryKey
            } else {
                state.customCategories + categoryKey
            }
            state.copy(customCategories = updated)
        }
    }

    fun prepareExport(type: ReportExportType): String? {
        val current = mutableState.value
        if (!current.canTriggerExport) return null
        savedStateHandle?.set(KEY_PENDING_TYPE, type.name)
        mutableState.update {
            it.copy(
                pendingReportType = type,
                statusBanner = null,
            )
        }
        return suggestedFilename(type, current.selectedAnnualYear)
    }

    fun onPickerUnavailable(type: ReportExportType) {
        val current = mutableState.value
        if (current.pendingReportType == type && !current.isExporting) {
            savedStateHandle?.set(KEY_PENDING_TYPE, null)
            mutableState.update {
                it.copy(
                    pendingReportType = null,
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_file_unavailable,
                        tone = ExportStatusTone.Error,
                    ),
                )
            }
        }
    }

    fun onSafDocumentSelected(type: ReportExportType, uri: Uri?) {
        val current = mutableState.value
        if (current.isExporting) return

        savedStateHandle?.set(KEY_PENDING_TYPE, null)

        if (uri == null) {
            mutableState.update {
                it.copy(
                    pendingReportType = null,
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_canceled,
                        tone = ExportStatusTone.Info,
                    ),
                )
            }
            return
        }

        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            mutableState.update {
                it.copy(
                    pendingReportType = null,
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_file_unavailable,
                        tone = ExportStatusTone.Error,
                    ),
                )
            }
            return
        }

        val vehicleId = current.vehicle?.id ?: current.vehicleId
        if (vehicleId == null) {
            mutableState.update {
                it.copy(
                    pendingReportType = null,
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_vehicle_missing,
                        tone = ExportStatusTone.Error,
                    ),
                )
            }
            return
        }

        val annualYear = current.selectedAnnualYear
        val customRange = current.customRange
        val customCategories = current.customCategories
        savedStateHandle?.set(KEY_EXPORTING, true)
        mutableState.update {
            it.copy(
                pendingReportType = null,
                activeExportType = type,
                statusBanner = null,
            )
        }

        viewModelScope.launch {
            val outcome = try {
                when (type) {
                    ReportExportType.SELLER_MAINTENANCE_PDF ->
                        exportRepository.exportSellerHistoryPdf(vehicleId) { resolver.openTruncatedOutputStream(uri) }
                    ReportExportType.ANNUAL_JALALI_SUMMARY_PDF ->
                        exportRepository.exportAnnualSummaryPdf(vehicleId, annualYear) { resolver.openTruncatedOutputStream(uri) }
                    ReportExportType.CUSTOM_FILTERED_PDF ->
                        exportRepository.exportCustomFilteredPdf(vehicleId, customRange, customCategories) { resolver.openTruncatedOutputStream(uri) }
                    ReportExportType.FULL_LEDGER_CSV ->
                        exportRepository.exportFullLedgerCsv(vehicleId) { resolver.openTruncatedOutputStream(uri) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                ExportOutcome.FileUnavailable
            } catch (_: IllegalStateException) {
                ExportOutcome.StorageFailure
            } finally {
                savedStateHandle?.set(KEY_EXPORTING, false)
            }

            mutableState.update { stateAfter ->
                stateAfter.copy(
                    activeExportType = null,
                    statusBanner = if (stateAfter.vehicleId == vehicleId) {
                        outcome.toBanner()
                    } else {
                        stateAfter.statusBanner
                    },
                )
            }
        }
    }

    fun shareReport(
        context: Context,
        type: ReportExportType,
        onReady: (File, String) -> Boolean,
    ) {
        val current = mutableState.value
        if (!current.canTriggerExport) return
        val vehicleId = current.vehicle?.id ?: current.vehicleId
        if (vehicleId == null) {
            mutableState.update {
                it.copy(
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_vehicle_missing,
                        tone = ExportStatusTone.Error,
                    ),
                )
            }
            return
        }
        val annualYear = current.selectedAnnualYear
        val customRange = current.customRange
        val customCategories = current.customCategories
        val filename = suggestedFilename(type, annualYear)
        savedStateHandle?.set(KEY_EXPORTING, true)
        mutableState.update {
            it.copy(
                pendingReportType = null,
                activeExportType = type,
                statusBanner = null,
            )
        }
        viewModelScope.launch {
            var tempFile: File? = null
            val banner = try {
                val file = ShareExportHelper.createTempFile(context, filename)
                tempFile = file
                if (file == null) {
                    ExportOutcome.FileUnavailable.toBanner()
                } else {
                    val outcome = when (type) {
                        ReportExportType.SELLER_MAINTENANCE_PDF ->
                            exportRepository.exportSellerHistoryPdf(vehicleId) { ShareExportHelper.openTempOutputStream(file) }
                        ReportExportType.ANNUAL_JALALI_SUMMARY_PDF ->
                            exportRepository.exportAnnualSummaryPdf(vehicleId, annualYear) { ShareExportHelper.openTempOutputStream(file) }
                        ReportExportType.CUSTOM_FILTERED_PDF ->
                            exportRepository.exportCustomFilteredPdf(vehicleId, customRange, customCategories) { ShareExportHelper.openTempOutputStream(file) }
                        ReportExportType.FULL_LEDGER_CSV ->
                            exportRepository.exportFullLedgerCsv(vehicleId) { ShareExportHelper.openTempOutputStream(file) }
                    }
                    if (outcome is ExportOutcome.Success) {
                        if (onReady(file, type.mimeType)) {
                            ExportStatusBanner(
                                messageRes = R.string.export_status_shared,
                                tone = ExportStatusTone.Info,
                            )
                        } else {
                            runCatching { file.delete() }
                            ExportStatusBanner(
                                messageRes = R.string.export_share_unavailable,
                                tone = ExportStatusTone.Error,
                            )
                        }
                    } else {
                        runCatching { file.delete() }
                        outcome.toBanner()
                    }
                }
            } catch (cancelled: CancellationException) {
                runCatching { tempFile?.delete() }
                throw cancelled
            } catch (_: SecurityException) {
                runCatching { tempFile?.delete() }
                ExportOutcome.FileUnavailable.toBanner()
            } catch (_: IllegalStateException) {
                runCatching { tempFile?.delete() }
                ExportOutcome.StorageFailure.toBanner()
            } finally {
                savedStateHandle?.set(KEY_EXPORTING, false)
            }

            mutableState.update { stateAfter ->
                stateAfter.copy(
                    activeExportType = null,
                    statusBanner = if (stateAfter.vehicleId == vehicleId) banner else stateAfter.statusBanner,
                )
            }
        }
    }

    fun dismissStatus() {
        mutableState.update { it.copy(statusBanner = null) }
    }

    fun suggestedFilename(
        type: ReportExportType,
        jalaliYear: Int,
        now: Instant = clock.instant(),
        suffix: String = UUID.randomUUID().toString().take(4),
    ): String {
        val label = mutableState.value.vehicle?.displayLabel.orEmpty()
        return exportRepository.suggestedFilename(
            type = type,
            vehicleLabel = label,
            jalaliYear = jalaliYear,
            now = now,
            suffix = suffix,
        )
    }

    private fun currentJalaliYear(): Int {
        val cal = calendarSystem.value
        val today = JalaliDates.captureDefaultDate(clock)
        return AppCalendar.monthOf(today, cal)?.year ?: if (cal == CalendarSystem.JALALI) 1405 else today.year
    }

    private fun defaultYears(currentYear: Int): List<Int> =
        listOf(currentYear, (currentYear - 1).coerceAtLeast(AppCalendar.firstSupportedYear(calendarSystem.value))).distinct()

    private fun ExportOutcome.toBanner(): ExportStatusBanner = when (this) {
        is ExportOutcome.Success -> ExportStatusBanner(
            messageRes = R.string.export_status_success,
            tone = ExportStatusTone.Success,
        )
        ExportOutcome.Canceled -> ExportStatusBanner(
            messageRes = R.string.export_status_canceled,
            tone = ExportStatusTone.Info,
        )
        ExportOutcome.VehicleNotFound -> ExportStatusBanner(
            messageRes = R.string.export_status_vehicle_missing,
            tone = ExportStatusTone.Error,
        )
        ExportOutcome.FileUnavailable -> ExportStatusBanner(
            messageRes = R.string.export_status_file_unavailable,
            tone = ExportStatusTone.Error,
        )
        ExportOutcome.StorageFailure -> ExportStatusBanner(
            messageRes = R.string.export_status_storage_failure,
            tone = ExportStatusTone.Error,
        )
    }

    private data class ObservedVehicleSnapshot(
        val vehicle: VehicleEntity?,
        val entryCount: Int,
        val serviceEntryCount: Int,
        val availableYears: List<Int>,
    )

    companion object {
        internal const val KEY_VEHICLE_ID = "reports_export_vehicle_id"
        internal const val KEY_SELECTED_YEAR = "reports_export_selected_year"
        internal const val KEY_PENDING_TYPE = "reports_export_pending_type"
        internal const val KEY_EXPORTING = "reports_export_is_exporting"

        private fun restoreInitialState(
            handle: SavedStateHandle?,
            clock: Clock,
            calendar: CalendarSystem = CalendarSystem.JALALI,
        ): ReportsExportUiState {
            val today = JalaliDates.captureDefaultDate(clock)
            val defaultYear = AppCalendar.monthOf(today, calendar)?.year
                ?: if (calendar == CalendarSystem.JALALI) 1405 else today.year
            val defaultYears = listOf(defaultYear, (defaultYear - 1).coerceAtLeast(AppCalendar.firstSupportedYear(calendar))).distinct()
            if (handle == null) {
                return ReportsExportUiState(
                    availableYears = defaultYears,
                    selectedAnnualYear = defaultYear,
                )
            }
            val vehicleId = handle.get<String>(KEY_VEHICLE_ID)
            val selectedYear = handle.get<Int>(KEY_SELECTED_YEAR) ?: defaultYear
            val wasExporting = handle.get<Boolean>(KEY_EXPORTING) == true
            if (wasExporting) {
                handle[KEY_EXPORTING] = false
                handle[KEY_PENDING_TYPE] = null
                return ReportsExportUiState(
                    vehicleId = vehicleId,
                    availableYears = defaultYears,
                    selectedAnnualYear = selectedYear,
                    statusBanner = ExportStatusBanner(
                        messageRes = R.string.export_status_storage_failure,
                        tone = ExportStatusTone.Error,
                    ),
                )
            }
            val pendingType = handle.get<String>(KEY_PENDING_TYPE)?.let { name ->
                ReportExportType.entries.firstOrNull { it.name == name }
            }
            return ReportsExportUiState(
                vehicleId = vehicleId,
                availableYears = defaultYears,
                selectedAnnualYear = selectedYear,
                pendingReportType = pendingType,
            )
        }
    }
}
