package org.unishiasy.vehiclelog.ui.home

import android.database.sqlite.SQLiteException
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.OdometerInput
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.ReminderUrgency
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.isDue
import org.unishiasy.vehiclelog.data.progress
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.HomeFuelSummary
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.MonthlyCostComparison
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.ui.reminders.millisUntilTehranMidnight
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

data class OdometerDraft(
    val vehicleId: String,
    val id: UUID = UUID.randomUUID(),
    val editing: Boolean = false,
    val kilometers: String = "",
    val date: String = "",
    val saving: Boolean = false,
    val error: Int? = null,
    val kmError: Int? = null,
    val dateError: Int? = null,
    val pendingDeleteId: String? = null,
)

data class HomeSparklineState(
    val points: List<Double> = emptyList(),
    val average: Double? = null,
    val deltaPercent: Double? = null,
    val baseline: Double? = average,
)

sealed interface HomeSectionState<out T> {
    data object Loading : HomeSectionState<Nothing>
    data class Loaded<T>(val data: T) : HomeSectionState<T>
    data class Unavailable<T>(val staleData: T? = null) : HomeSectionState<T>
}

data class HomeUiState(
    val vehicles: List<VehicleEntity>? = null,
    val selectedVehicleId: String? = null,
    val selectedVehicleMileage: Long? = null,
    val mileageLoaded: Boolean = false,
    val mileageState: HomeSectionState<Long?> = if (mileageLoaded) {
        HomeSectionState.Loaded(selectedVehicleMileage)
    } else {
        HomeSectionState.Loading
    },
    val listFailed: Boolean = false,
    val recentHistory: List<HistoryEntry>? = null,
    val allHistory: List<HistoryEntry>? = null,
    val historyState: HomeSectionState<List<HistoryEntry>> = when {
        allHistory != null -> HomeSectionState.Loaded(allHistory)
        recentHistory != null -> HomeSectionState.Loaded(recentHistory)
        else -> HomeSectionState.Loading
    },
    val standaloneReadings: List<OdometerReadingEntity> = emptyList(),
    val allReadings: List<OdometerReadingEntity> = emptyList(),
    val readingsState: HomeSectionState<List<OdometerReadingEntity>> = HomeSectionState.Loading,
    val monthlyReportStatus: HomeSectionState<Unit> = HomeSectionState.Loading,
    val odometerDraft: OdometerDraft? = null,
    val odometerFeedbackRes: Int? = null,
    val dueRemindersCount: Int = 0,
    val approachingRemindersCount: Int = 0,
    val reminderThresholds: ReminderThresholds = ReminderThresholds(),
    val fuelSummary: HomeFuelSummary? = null,
    val latestFuelPriceRelativeDate: String? = null,
    val monthlyComparison: MonthlyCostComparison? = null,
    val sparklineState: HomeSparklineState? = null,
) {
    val selectedVehicle: VehicleEntity?
        get() = vehicles?.firstOrNull { it.id == selectedVehicleId }
            ?: vehicles?.firstOrNull()
}

class SelectedVehiclePreferences(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("vehicle_log_selection", android.content.Context.MODE_PRIVATE)

    fun getSelectedVehicleId(): String? = prefs.getString(KEY_SELECTED_VEHICLE_ID, null)

    fun setSelectedVehicleId(vehicleId: String) {
        prefs.edit { putString(KEY_SELECTED_VEHICLE_ID, vehicleId) }
    }

    fun clearSelectedVehicleId() {
        prefs.edit { remove(KEY_SELECTED_VEHICLE_ID) }
    }

    companion object {
        private const val KEY_SELECTED_VEHICLE_ID = "selected_vehicle_id"
    }
}

class HomeViewModel(
    private val vehicleRepository: VehicleRepository,
    private val ledgerRepository: LedgerRepository,
    coroutineScope: CoroutineScope? = null,
    initialSelectedVehicleId: String? = null,
    private val onPersistSelectedVehicleId: (String) -> Unit = {},
    private val clock: Clock = Clock.systemUTC(),
    private val reminderRepository: ReminderRepository? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val reminderThresholds: StateFlow<ReminderThresholds> = MutableStateFlow(ReminderThresholds()),
    private val appLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.PERSIAN),
    private val calendarSystem: StateFlow<CalendarSystem> = MutableStateFlow(CalendarSystem.JALALI),
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        HomeUiState(
            selectedVehicleId = initialSelectedVehicleId,
            reminderThresholds = reminderThresholds.value,
        ),
    )
    val state = mutableState.asStateFlow()
    private val mutableMonthlyReport = MutableStateFlow<Pair<String, VehicleMonthlyReport>?>(null)
    internal val monthlyReport = mutableMonthlyReport.asStateFlow()
    private val mutableMonthlyReportState = MutableStateFlow<HomeSectionState<VehicleMonthlyReport>>(HomeSectionState.Loading)
    internal val monthlyReportState = mutableMonthlyReportState.asStateFlow()

    private val scope: CoroutineScope = coroutineScope ?: viewModelScope
    private val todayTrigger = MutableStateFlow(todayDate())
    private var vehiclesJob: Job? = null
    private var mileageJob: Job? = null
    private var historyJob: Job? = null
    private var reportJob: Job? = null
    private var readingsJob: Job? = null
    private var dueRemindersJob: Job? = null
    private var observedVehicleId: String? = null
    private var selectionGeneration: Long = 0L

    init {
        observeVehicles()
    }

    fun todayDate(): LocalDate = JalaliDates.captureDefaultDate(clock)

    internal val currentDate: Flow<LocalDate> = flow {
        while (true) {
            val now = clock.instant()
            emit(JalaliDates.captureDefaultDate(Clock.fixed(now, clock.zone)))
            delay(millisUntilTehranMidnight(now).coerceAtMost(3_600_000))
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    internal val currentMonth = combine(currentDate, calendarSystem) { date, cal ->
        AppCalendar.monthOf(date, cal)?.toJalaliMonth()
    }.distinctUntilChanged()

    fun refreshToday() {
        val latest = todayDate()
        if (todayTrigger.value != latest) {
            todayTrigger.value = latest
        }
    }

    fun selectVehicle(vehicleId: String) {
        if (state.value.selectedVehicleId == vehicleId) return
        onPersistSelectedVehicleId(vehicleId)
        mutableState.update { it.withVehicleSelection(vehicleId) }
        observeMileageForSelected()
    }

    fun clearSelectionIfMatches(vehicleId: String?) {
        if (vehicleId == null || state.value.selectedVehicleId == vehicleId) {
            cancelVehicleObservers()
            observedVehicleId = null
            selectionGeneration += 1L
            mutableMonthlyReport.value = null
            mutableMonthlyReportState.value = HomeSectionState.Loading
            mutableState.update { it.withVehicleSelection(null) }
        }
    }

    private fun HomeUiState.withVehicleSelection(vehicleId: String?): HomeUiState =
        if (selectedVehicleId == vehicleId) this
        else copy(
            selectedVehicleId = vehicleId,
            selectedVehicleMileage = null,
            mileageLoaded = false,
            mileageState = HomeSectionState.Loading,
            recentHistory = null,
            allHistory = null,
            historyState = HomeSectionState.Loading,
            standaloneReadings = emptyList(),
            allReadings = emptyList(),
            readingsState = HomeSectionState.Loading,
            monthlyReportStatus = HomeSectionState.Loading,
            odometerDraft = null,
            odometerFeedbackRes = null,
            dueRemindersCount = 0,
            approachingRemindersCount = 0,
            fuelSummary = null,
            latestFuelPriceRelativeDate = null,
            monthlyComparison = null,
            sparklineState = null,
        )

    private inline fun updateSelectedVehicle(
        vehicleId: String,
        generation: Long,
        update: (HomeUiState) -> HomeUiState,
    ) {
        mutableState.update { current ->
            if (current.selectedVehicle?.id == vehicleId && selectionGeneration == generation) {
                update(current)
            } else {
                current
            }
        }
    }

    fun openOdometerSheet() {
        val selectedId = state.value.selectedVehicle?.id ?: return
        val today = todayDate()
        val defaultDate = AppCalendar.formatDateInput(
            today.toString(),
            calendarSystem.value,
            appLanguage.value,
        ).orEmpty()
        mutableState.update {
            it.copy(
                odometerFeedbackRes = null,
                odometerDraft = OdometerDraft(
                    vehicleId = selectedId,
                    date = defaultDate,
                ),
            )
        }
    }

    fun closeOdometerSheet() {
        val draft = state.value.odometerDraft ?: return
        if (draft.saving) return
        mutableState.update { it.copy(odometerDraft = null) }
    }

    fun dismissOdometerFeedback() {
        mutableState.update { it.copy(odometerFeedbackRes = null) }
    }

    fun changeOdometerKilometers(value: String) {
        mutableState.update { current ->
            val draft = current.odometerDraft ?: return@update current
            if (draft.saving) return@update current
            current.copy(
                odometerDraft = draft.copy(
                    kilometers = value,
                    kmError = null,
                    error = null,
                ),
            )
        }
    }

    fun changeOdometerDate(value: String) {
        mutableState.update { current ->
            val draft = current.odometerDraft ?: return@update current
            if (draft.saving) return@update current
            current.copy(
                odometerDraft = draft.copy(
                    date = value,
                    dateError = null,
                    error = null,
                ),
            )
        }
    }

    fun editStandaloneReading(reading: OdometerReadingEntity) {
        val uuid = runCatching { UUID.fromString(reading.id) }.getOrNull() ?: return
        val formattedDate = AppCalendar.formatDateInput(
            reading.occurredOn,
            calendarSystem.value,
            appLanguage.value,
        ) ?: reading.occurredOn
        mutableState.update { current ->
            if (current.selectedVehicle?.id != reading.vehicleId || current.odometerDraft?.saving == true) {
                return@update current
            }
            current.copy(
                odometerDraft = OdometerDraft(
                    vehicleId = reading.vehicleId,
                    id = uuid,
                    editing = true,
                    kilometers = AppFormatters.formatDigits(reading.kilometers, appLanguage.value),
                    date = formattedDate,
                ),
            )
        }
    }

    fun requestDeleteStandaloneReading(readingId: String) {
        mutableState.update { current ->
            val draft = current.odometerDraft ?: return@update current
            if (draft.saving) return@update current
            current.copy(odometerDraft = draft.copy(pendingDeleteId = readingId, error = null))
        }
    }

    fun cancelDeleteStandaloneReading() {
        mutableState.update { current ->
            val draft = current.odometerDraft ?: return@update current
            if (draft.saving) return@update current
            current.copy(odometerDraft = draft.copy(pendingDeleteId = null))
        }
    }

    fun confirmDeleteStandaloneReading() {
        val current = state.value
        val draft = current.odometerDraft ?: return
        val deleteId = draft.pendingDeleteId ?: return
        if (draft.saving) return
        val uuid = runCatching { UUID.fromString(deleteId) }.getOrNull() ?: return
        val expectedVehicleId = draft.vehicleId
        val expectedDraftId = draft.id
        val expectedGeneration = selectionGeneration
        mutableState.update { it.copy(odometerDraft = draft.copy(saving = true, pendingDeleteId = null, error = null)) }
        scope.launch {
            val result = ledgerRepository.deleteStandaloneReading(uuid)
            mutableState.update { st ->
                val curDraft = st.odometerDraft
                if (st.selectedVehicle?.id != expectedVehicleId ||
                    selectionGeneration != expectedGeneration ||
                    curDraft?.id != expectedDraftId
                ) {
                    return@update st
                }
                if (result == EntrySaveResult.Saved) {
                    val resetEditing = curDraft.id == uuid
                    st.copy(
                        odometerFeedbackRes = R.string.odometer_deleted,
                        odometerDraft = if (resetEditing) {
                            OdometerDraft(
                                vehicleId = curDraft.vehicleId,
                                date = AppCalendar.formatDateInput(
                                    todayDate().toString(),
                                    calendarSystem.value,
                                    appLanguage.value,
                                ).orEmpty(),
                            )
                        } else {
                            curDraft.copy(saving = false, pendingDeleteId = null)
                        },
                    )
                } else {
                    st.copy(
                        odometerDraft = curDraft.copy(
                            saving = false,
                            error = R.string.ledger_storage_failure,
                        ),
                    )
                }
            }
        }
    }

    fun saveStandaloneOdometer() {
        val draft = state.value.odometerDraft ?: return
        if (draft.saving) return
        val normalizedKm = draft.kilometers.trim().normalizeInputDigits()
        val km = normalizedKm.takeIf { it.isNotEmpty() && it.all { ch -> ch in '0'..'9' } }?.toLongOrNull()
        val gregorian = AppCalendar.parseDateInput(draft.date, calendarSystem.value)
        val kmError = if (km == null) R.string.ledger_mileage_invalid else null
        val dateError = if (gregorian == null) R.string.ledger_date_invalid else null
        if (kmError != null || dateError != null || km == null || gregorian == null) {
            mutableState.update {
                it.copy(odometerDraft = draft.copy(kmError = kmError, dateError = dateError))
            }
            return
        }
        val expectedVehicleId = draft.vehicleId
        val expectedDraftId = draft.id
        val expectedGeneration = selectionGeneration
        mutableState.update {
            it.copy(odometerDraft = draft.copy(saving = true, kmError = null, dateError = null, error = null))
        }
        scope.launch {
            val input = OdometerInput(draft.vehicleId, gregorian, km)
            val result = if (draft.editing) {
                ledgerRepository.updateStandaloneReading(draft.id, input)
            } else {
                ledgerRepository.createStandaloneReading(draft.id, input)
            }
            mutableState.update { current ->
                val curDraft = current.odometerDraft
                if (current.selectedVehicle?.id != expectedVehicleId ||
                    selectionGeneration != expectedGeneration ||
                    curDraft?.id != expectedDraftId
                ) {
                    return@update current
                }
                when (result) {
                    EntrySaveResult.Saved -> current.copy(
                        odometerDraft = null,
                        odometerFeedbackRes = R.string.odometer_saved,
                    )
                    EntrySaveResult.MileageConflict -> current.copy(
                        odometerDraft = curDraft.copy(
                            saving = false,
                            kmError = R.string.ledger_mileage_conflict,
                            error = R.string.ledger_mileage_conflict,
                        ),
                    )
                    EntrySaveResult.InvalidKilometers -> current.copy(
                        odometerDraft = curDraft.copy(
                            saving = false,
                            kmError = R.string.ledger_mileage_invalid,
                        ),
                    )
                    EntrySaveResult.InvalidOccurrenceDate -> current.copy(
                        odometerDraft = curDraft.copy(
                            saving = false,
                            dateError = R.string.ledger_date_invalid,
                        ),
                    )
                    else -> current.copy(
                        odometerDraft = curDraft.copy(
                            saving = false,
                            error = R.string.ledger_storage_failure,
                        ),
                    )
                }
            }
        }
    }

    fun retry() {
        val current = state.value
        if (current.listFailed || current.vehicles == null) {
            cancelVehicleObservers()
            observedVehicleId = null
            selectionGeneration += 1L
            mutableMonthlyReport.value = null
            mutableMonthlyReportState.value = HomeSectionState.Loading
            mutableState.update { it.copy(listFailed = false, vehicles = null) }
            observeVehicles()
            return
        }
        if (current.selectedVehicle == null) return
        val anyUnavailable = current.mileageState is HomeSectionState.Unavailable ||
            current.historyState is HomeSectionState.Unavailable ||
            current.monthlyReportStatus is HomeSectionState.Unavailable ||
            current.readingsState is HomeSectionState.Unavailable
        if (!anyUnavailable) {
            observeMileageForSelected()
            return
        }
        if (current.mileageState is HomeSectionState.Unavailable) retryMileage()
        if (current.historyState is HomeSectionState.Unavailable) retryHistory()
        if (current.monthlyReportStatus is HomeSectionState.Unavailable) retryMonthlyReport()
        if (current.readingsState is HomeSectionState.Unavailable) retryReadings()
    }

    fun retryMileage() {
        val selectedId = state.value.selectedVehicle?.id ?: return
        val generation = selectionGeneration
        updateSelectedVehicle(selectedId, generation) {
            it.copy(
                selectedVehicleMileage = null,
                mileageLoaded = false,
                mileageState = HomeSectionState.Loading,
            )
        }
        launchMileageObserver(selectedId, generation)
    }

    fun retryHistory() {
        val selectedId = state.value.selectedVehicle?.id ?: return
        val generation = selectionGeneration
        updateSelectedVehicle(selectedId, generation) {
            it.copy(
                recentHistory = null,
                allHistory = null,
                historyState = HomeSectionState.Loading,
                fuelSummary = null,
                latestFuelPriceRelativeDate = null,
                monthlyComparison = null,
                sparklineState = null,
            )
        }
        launchHistoryObserver(selectedId, generation)
    }

    fun retryMonthlyReport() {
        val selectedId = state.value.selectedVehicle?.id ?: return
        val generation = selectionGeneration
        if (mutableMonthlyReport.value?.first == selectedId) {
            mutableMonthlyReport.value = null
        }
        mutableMonthlyReportState.value = HomeSectionState.Loading
        updateSelectedVehicle(selectedId, generation) {
            it.copy(monthlyReportStatus = HomeSectionState.Loading)
        }
        launchReportObserver(selectedId, generation)
    }

    fun retryReadings() {
        val selectedId = state.value.selectedVehicle?.id ?: return
        val generation = selectionGeneration
        updateSelectedVehicle(selectedId, generation) {
            it.copy(
                standaloneReadings = emptyList(),
                readingsState = HomeSectionState.Loading,
            )
        }
        launchReadingsObserver(selectedId, generation)
    }

    private fun cancelVehicleObservers() {
        mileageJob?.cancel()
        historyJob?.cancel()
        reportJob?.cancel()
        readingsJob?.cancel()
        dueRemindersJob?.cancel()
    }

    private fun observeVehicles() {
        vehiclesJob?.cancel()
        vehiclesJob = scope.launch {
            vehicleRepository.observeAll()
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    mutableState.update { it.copy(listFailed = true) }
                }
                .collect { list ->
                    var resolvedId: String? = null
                    mutableState.update { current ->
                        val selectedId = current.selectedVehicleId?.takeIf { id -> list.any { it.id == id } }
                            ?: list.firstOrNull()?.id
                        resolvedId = selectedId
                        current.withVehicleSelection(selectedId).copy(vehicles = list, listFailed = false)
                    }
                    resolvedId?.let(onPersistSelectedVehicleId)
                    if (observedVehicleId != resolvedId || resolvedId == null) {
                        observeMileageForSelected()
                    }
                }
        }
    }

    private fun observeMileageForSelected() {
        val selectedId = state.value.selectedVehicle?.id
        cancelVehicleObservers()
        selectionGeneration += 1L
        val generation = selectionGeneration
        observedVehicleId = selectedId
        mutableMonthlyReport.value = null
        mutableMonthlyReportState.value = HomeSectionState.Loading
        if (selectedId == null) {
            mutableState.update {
                it.copy(
                    selectedVehicleMileage = null,
                    mileageLoaded = true,
                    mileageState = HomeSectionState.Loaded(null),
                    recentHistory = emptyList(),
                    allHistory = emptyList(),
                    historyState = HomeSectionState.Loaded(emptyList()),
                    standaloneReadings = emptyList(),
                    allReadings = emptyList(),
                    readingsState = HomeSectionState.Loaded(emptyList()),
                    monthlyReportStatus = HomeSectionState.Loading,
                    dueRemindersCount = 0,
                    approachingRemindersCount = 0,
                    fuelSummary = null,
                    latestFuelPriceRelativeDate = null,
                    monthlyComparison = null,
                    sparklineState = null,
                )
            }
            return
        }
        launchMileageObserver(selectedId, generation)
        launchHistoryObserver(selectedId, generation)
        launchReportObserver(selectedId, generation)
        launchReadingsObserver(selectedId, generation)
        launchDueRemindersObserver(selectedId, generation)
    }

    private fun launchMileageObserver(selectedId: String, generation: Long) {
        mileageJob?.cancel()
        mileageJob = scope.launch {
            ledgerRepository.observeCurrentMileage(selectedId)
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateSelectedVehicle(selectedId, generation) { current ->
                        val stale = (current.mileageState as? HomeSectionState.Loaded)?.data
                            ?: (current.mileageState as? HomeSectionState.Unavailable)?.staleData
                        current.copy(
                            selectedVehicleMileage = null,
                            mileageLoaded = false,
                            mileageState = HomeSectionState.Unavailable(staleData = stale),
                        )
                    }
                }
                .collect { mileage ->
                    updateSelectedVehicle(selectedId, generation) { current ->
                        current.copy(
                            selectedVehicleMileage = mileage,
                            mileageLoaded = true,
                            mileageState = HomeSectionState.Loaded(mileage),
                        )
                    }
                }
        }
    }

    private fun safeAllReadingsFlow(selectedId: String): Flow<List<OdometerReadingEntity>> =
        ledgerRepository.observeAllReadings(selectedId)
            .catch { failure ->
                if (failure is CancellationException) throw failure
                if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                emit(emptyList())
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun launchHistoryObserver(selectedId: String, generation: Long) {
        historyJob?.cancel()
        historyJob = scope.launch {
            combine(
                ledgerRepository.observeHistoryForVehicle(selectedId),
                safeAllReadingsFlow(selectedId),
                todayTrigger,
                calendarSystem,
                appLanguage,
            ) { history, readings, today, activeCalendar, activeLanguage ->
                HistoryComputeInput(history, readings, today, activeCalendar, activeLanguage)
            }
                .mapLatest { (history, readings, today, activeCalendar, activeLanguage) ->
                    withContext(computeDispatcher) {
                        val stats = VehicleStatisticsCalculator.calculate(
                            entries = history,
                            readings = readings,
                            today = today,
                            targetVehicleId = selectedId,
                            calendarSystem = activeCalendar,
                            appLanguage = activeLanguage,
                        )
                        val summary = stats.homeFuelSummary
                        val relativeDate = summary.latestUnitPriceOccurredOn?.let {
                            AppCalendar.formatRelativeDate(it, today, activeCalendar, activeLanguage)
                        }
                        val sparkline = HomeSparklineState(
                            points = summary.sparklinePoints,
                            average = summary.averageConsumptionL100Km,
                            deltaPercent = summary.latestTrendChangePercent ?: summary.deltaPercentFromAverage,
                            baseline = summary.averageConsumptionL100Km,
                        )
                        ComputedHomeHistory(
                            history = history,
                            recentHistory = history.take(RECENT_HISTORY_LIMIT),
                            allReadings = readings,
                            fuelSummary = summary,
                            latestFuelPriceRelativeDate = relativeDate,
                            monthlyComparison = stats.monthlyComparison,
                            sparklineState = sparkline,
                        )
                    }
                }
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateSelectedVehicle(selectedId, generation) { current ->
                        val stale = (current.historyState as? HomeSectionState.Loaded)?.data
                            ?: (current.historyState as? HomeSectionState.Unavailable)?.staleData
                        current.copy(
                            recentHistory = null,
                            allHistory = null,
                            historyState = HomeSectionState.Unavailable(staleData = stale),
                            fuelSummary = null,
                            latestFuelPriceRelativeDate = null,
                            monthlyComparison = null,
                            sparklineState = null,
                        )
                    }
                }
                .collect { computed ->
                    updateSelectedVehicle(selectedId, generation) { current ->
                        current.copy(
                            recentHistory = computed.recentHistory,
                            allHistory = computed.history,
                            allReadings = computed.allReadings,
                            historyState = HomeSectionState.Loaded(computed.history),
                            fuelSummary = computed.fuelSummary,
                            latestFuelPriceRelativeDate = computed.latestFuelPriceRelativeDate,
                            monthlyComparison = computed.monthlyComparison,
                            sparklineState = computed.sparklineState,
                        )
                    }
                }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun launchReportObserver(selectedId: String, generation: Long) {
        reportJob?.cancel()
        reportJob = scope.launch {
            calendarSystem
                .flatMapLatest { cal -> ledgerRepository.observeMonthlyReport(selectedId, cal) }
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateSelectedVehicle(selectedId, generation) { current ->
                        val stale = (mutableMonthlyReportState.value as? HomeSectionState.Loaded)?.data
                            ?: (mutableMonthlyReportState.value as? HomeSectionState.Unavailable)?.staleData
                        if (mutableMonthlyReport.value?.first == selectedId) {
                            mutableMonthlyReport.value = null
                        }
                        mutableMonthlyReportState.value = HomeSectionState.Unavailable(staleData = stale)
                        current.copy(
                            monthlyReportStatus = HomeSectionState.Unavailable(staleData = Unit.takeIf { stale != null }),
                        )
                    }
                }
                .collect { report ->
                    updateSelectedVehicle(selectedId, generation) { current ->
                        mutableMonthlyReport.value = selectedId to report
                        mutableMonthlyReportState.value = HomeSectionState.Loaded(report)
                        current.copy(
                            monthlyReportStatus = HomeSectionState.Loaded(Unit),
                        )
                    }
                }
        }
    }

    private fun launchReadingsObserver(selectedId: String, generation: Long) {
        readingsJob?.cancel()
        readingsJob = scope.launch {
            ledgerRepository.observeStandaloneReadings(selectedId)
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateSelectedVehicle(selectedId, generation) { current ->
                        val stale = (current.readingsState as? HomeSectionState.Loaded)?.data
                            ?: (current.readingsState as? HomeSectionState.Unavailable)?.staleData
                        current.copy(
                            standaloneReadings = emptyList(),
                            readingsState = HomeSectionState.Unavailable(staleData = stale),
                        )
                    }
                }
                .collect { readings ->
                    updateSelectedVehicle(selectedId, generation) { current ->
                        current.copy(
                            standaloneReadings = readings,
                            readingsState = HomeSectionState.Loaded(readings),
                        )
                    }
                }
        }
    }

    private fun launchDueRemindersObserver(selectedId: String, generation: Long) {
        dueRemindersJob?.cancel()
        val repo = reminderRepository ?: return
        dueRemindersJob = scope.launch {
            combine(
                repo.observeForVehicle(selectedId),
                ledgerRepository.observeCurrentMileage(selectedId),
                todayTrigger,
                reminderThresholds,
            ) { reminders, mileage, today, thresholds ->
                var due = 0
                var approaching = 0
                for (reminder in reminders) {
                    if (reminder.isDue(today, mileage)) {
                        due += 1
                    } else if (reminder.progress(today, mileage, thresholds)?.urgency == ReminderUrgency.APPROACHING) {
                        approaching += 1
                    }
                }
                Triple(due, approaching, thresholds)
            }
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateSelectedVehicle(selectedId, generation) { current ->
                        current.copy(dueRemindersCount = 0, approachingRemindersCount = 0)
                    }
                }
                .collect { (due, approaching, thresholds) ->
                    updateSelectedVehicle(selectedId, generation) { current ->
                        current.copy(
                            dueRemindersCount = due,
                            approachingRemindersCount = approaching,
                            reminderThresholds = thresholds,
                        )
                    }
                }
        }
    }

    private data class HistoryComputeInput(
        val history: List<HistoryEntry>,
        val readings: List<OdometerReadingEntity>,
        val today: LocalDate,
        val calendarSystem: CalendarSystem,
        val appLanguage: AppLanguage,
    )

    private data class ComputedHomeHistory(
        val history: List<HistoryEntry>,
        val recentHistory: List<HistoryEntry>,
        val allReadings: List<OdometerReadingEntity>,
        val fuelSummary: HomeFuelSummary,
        val latestFuelPriceRelativeDate: String?,
        val monthlyComparison: MonthlyCostComparison,
        val sparklineState: HomeSparklineState,
    )

    private companion object {
        private const val RECENT_HISTORY_LIMIT = 5
    }
}
