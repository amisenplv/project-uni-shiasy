package org.unishiasy.vehiclelog.ui.ledger

import android.database.sqlite.SQLiteException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.OdometerReadingEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.domain.StatisticsTimeframe
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold

internal data class LedgerUiState(
    val vehicle: VehicleEntity? = null,
    val entries: List<HistoryEntry>? = null,
    val latestMileage: Long? = null,
    val allReadings: List<OdometerReadingEntity> = emptyList(),
    val listFailed: Boolean = false,
    val openingEntry: Boolean = false,
    val draft: EntryDraft? = null,
    val returnToHome: Boolean = false,
    val draftChanged: Boolean = false,
    val fieldErrors: Map<EntryField, Int> = emptyMap(),
    val saving: Boolean = false,
    val result: EntrySaveResult? = null,
    val entryPendingDeletion: String? = null,
    val deleting: Boolean = false,
    val lastActionWasDelete: Boolean = false,
    val dashboard: MonthlyDashboardState? = null,
    val inspectingEntryId: String? = null,
    val toolsOpen: Boolean = false,
    val tripCalculatorOpen: Boolean = false,
    val tripLogOpen: Boolean = false,
    val reportsExportOpen: Boolean = false,
    val recentFuelStations: List<String> = emptyList(),
    val recentWashStations: List<String> = emptyList(),
    val templates: List<org.unishiasy.vehiclelog.data.local.EntryTemplateEntity> = emptyList(),
) {
    val recent: List<HistoryEntry>? get() = entries
}

internal class LedgerViewModel(
    private val repository: LedgerRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val savedStateHandle: SavedStateHandle? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val appLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.PERSIAN),
    private val calendarSystem: StateFlow<CalendarSystem> = MutableStateFlow(CalendarSystem.JALALI),
) : ViewModel() {
    private val mutableState = MutableStateFlow(restoreInitialState(savedStateHandle))
    val state = mutableState.asStateFlow()
    private val mutableHomeEntrySaved = MutableStateFlow(false)
    val homeEntrySaved: StateFlow<Boolean> = mutableHomeEntrySaved.asStateFlow()
    private val todayTrigger = MutableStateFlow(todayDate())
    private var observation: Job? = null
    private var dashboardObservation: Job? = null
    private var dashboardGeneration: Long = 0L

    init {
        viewModelScope.launch {
            repository.observeTemplates().collect { templates ->
                mutableState.update { it.copy(templates = templates) }
            }
        }
        val restored = mutableState.value
        val vehicle = restored.vehicle
        if (vehicle != null) {
            observe(vehicle.id)
            if (restored.dashboard != null) {
                observeDashboard(vehicle.id)
            }
        }
    }

    fun todayDate(): LocalDate = JalaliDates.captureDefaultDate(clock)

    fun currentTime(): LocalTime = JalaliDates.currentTehranTime(clock)

    fun refreshToday() {
        val today = todayDate()
        if (todayTrigger.value != today) {
            todayTrigger.value = today
        }
        val dash = state.value.dashboard ?: return
        val todayMonth = AppCalendar.monthOf(today, calendarSystem.value)?.toJalaliMonth()
        if (dash.currentMonth != todayMonth) {
            val updatedDashboard = if (dash.selectedMonth == dash.currentMonth) {
                dash.copy(currentMonth = todayMonth, selectedMonth = todayMonth)
            } else {
                dash.copy(currentMonth = todayMonth)
            }
            updateState { it.copy(dashboard = updatedDashboard) }
        }
    }

    fun openVehicle(vehicle: VehicleEntity, initialEntries: List<HistoryEntry>? = null) {
        if (state.value.vehicle != null) return
        setState(LedgerUiState(vehicle = vehicle, entries = initialEntries))
        observe(vehicle.id)
    }

    fun setDraftReceiptPhoto(photoUri: String?) {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving) return
        updateState {
            it.copy(
                draft = draft.copy(receiptPhotoUri = photoUri),
                draftChanged = true,
            )
        }
    }

    fun toggleDraftTag(tag: String) {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving) return
        val cleaned = tag.trim()
        if (cleaned.isEmpty()) return
        val exists = draft.tags.any { it.equals(cleaned, ignoreCase = true) }
        val updated = if (exists) {
            draft.tags.filterNot { it.equals(cleaned, ignoreCase = true) }
        } else {
            org.unishiasy.vehiclelog.data.parseEntryTags((draft.tags + cleaned).joinToString(","))
        }
        updateState {
            it.copy(
                draft = draft.copy(tags = updated),
                draftChanged = true,
            )
        }
    }

    fun addCustomDraftTag(rawTag: String) {
        val cleaned = rawTag.trim()
        if (cleaned.isEmpty()) return
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving) return
        val updated = org.unishiasy.vehiclelog.data.parseEntryTags((draft.tags + cleaned).joinToString(","))
        updateState {
            it.copy(
                draft = draft.copy(tags = updated),
                draftChanged = true,
            )
        }
    }

    fun importDraftReceiptPhoto(importer: suspend () -> String?) {
        val current = state.value
        val draftId = current.draft?.id ?: return
        if (current.saving) return
        viewModelScope.launch {
            val imported = importer() ?: return@launch
            updateState { latest ->
                if (latest.draft?.id != draftId || latest.saving) {
                    latest
                } else {
                    latest.copy(
                        draft = latest.draft.copy(receiptPhotoUri = imported),
                        draftChanged = true,
                    )
                }
            }
        }
    }

    fun openQuickAdd(vehicle: VehicleEntity, initialCategory: EntryCategory? = EntryCategory.Fuel) {
        val current = state.value
        if (current.vehicle != null && current.vehicle.id != vehicle.id ||
            current.draft != null || current.dashboard != null || current.openingEntry ||
            current.inspectingEntryId != null || current.entryPendingDeletion != null || current.deleting
        ) return
        setState(
            current.copy(
                vehicle = vehicle,
                draft = EntryDraft.create(
                    vehicle.id,
                    clock,
                    calendarSystem.value,
                    appLanguage.value,
                ).copy(category = initialCategory),
                returnToHome = current.vehicle == null,
                result = null,
                lastActionWasDelete = false,
            ),
        )
        if (current.vehicle == null) observe(vehicle.id)
        loadRepeatEntryHints(vehicle.id, applyLastFuelPrice = initialCategory == EntryCategory.Fuel)
    }

    fun switchDraftVehicle(newVehicle: VehicleEntity) {
        val current = state.value
        val draft = current.draft ?: return
        if (draft.editing || current.saving || current.vehicle?.id == newVehicle.id) return
        setState(
            current.copy(
                vehicle = newVehicle,
                draft = draft.copy(vehicleId = newVehicle.id),
                result = null,
            ),
        )
        observe(newVehicle.id)
        loadRepeatEntryHints(newVehicle.id, applyLastFuelPrice = false)
    }

    fun openDashboardForVehicle(
        vehicle: VehicleEntity,
        month: JalaliMonth? = AppCalendar.monthOf(todayDate(), calendarSystem.value)?.toJalaliMonth(),
        initialTab: DashboardTab = DashboardTab.COSTS,
    ) {
        if (state.value.vehicle != null) return
        val currentToolsOpen = state.value.toolsOpen
        refreshToday()
        setState(
            LedgerUiState(
                vehicle = vehicle,
                dashboard = MonthlyDashboardState(
                    currentMonth = month,
                    selectedTab = initialTab,
                ),
                returnToHome = true,
                toolsOpen = currentToolsOpen,
            ),
        )
        observe(vehicle.id)
        observeDashboard(vehicle.id)
    }

    fun openTools() {
        val current = state.value
        if (current.vehicle != null) {
            observation?.cancel()
            dashboardGeneration++
            dashboardObservation?.cancel()
        }
        setState(LedgerUiState(toolsOpen = true))
    }

    fun openTripCalculator() {
        updateState { it.copy(toolsOpen = true, tripCalculatorOpen = true, tripLogOpen = false, reportsExportOpen = false) }
    }

    fun closeTripCalculator() {
        updateState { it.copy(tripCalculatorOpen = false) }
    }

    fun openTripLog() {
        updateState { it.copy(toolsOpen = true, tripLogOpen = true, tripCalculatorOpen = false, reportsExportOpen = false) }
    }

    fun closeTripLog() {
        updateState { it.copy(tripLogOpen = false) }
    }

    fun openReportsExport() {
        updateState { it.copy(toolsOpen = true, tripCalculatorOpen = false, tripLogOpen = false, reportsExportOpen = true) }
    }

    fun closeReportsExport() {
        updateState { it.copy(reportsExportOpen = false) }
    }

    fun closeTools() {
        updateState { it.copy(toolsOpen = false, tripCalculatorOpen = false, tripLogOpen = false, reportsExportOpen = false) }
    }

    fun clearVehicleState() {
        observation?.cancel()
        dashboardGeneration++
        dashboardObservation?.cancel()
        setState(LedgerUiState())
    }

    fun openEntryFromHome(vehicle: VehicleEntity, entryId: String) {
        if (state.value.vehicle != null) return
        setState(LedgerUiState(vehicle = vehicle, inspectingEntryId = entryId))
        observe(vehicle.id)
    }

    fun inspectEntry(id: String) {
        val current = state.value
        if (current.draft != null || current.openingEntry || current.deleting) return
        updateState { it.copy(inspectingEntryId = id, result = null, lastActionWasDelete = false) }
    }

    fun dismissEntryDetail() {
        updateState { it.copy(inspectingEntryId = null) }
    }

    fun editFromDetail(id: String) {
        updateState { it.copy(inspectingEntryId = null) }
        editEntry(id)
    }

    fun deleteFromDetail(id: String) {
        updateState { it.copy(inspectingEntryId = null) }
        requestDelete(id)
    }

    fun retryList() {
        val vehicle = state.value.vehicle ?: return
        updateState { it.copy(listFailed = false, entries = null) }
        observe(vehicle.id)
    }

    private fun observe(vehicleId: String) {
        observation?.cancel()
        observation = viewModelScope.launch {
            combine(
                repository.observeHistoryForVehicle(vehicleId),
                repository.observeCurrentMileage(vehicleId),
                safeAllReadingsFlow(vehicleId),
                ::Triple,
            )
                .catch { failure ->
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateState { it.copy(listFailed = true) }
                }
                .collect { (entries, mileage, readings) ->
                    updateState { it.copy(entries = entries, latestMileage = mileage, allReadings = readings) }
                }
        }
    }

    fun openDashboard(initialTab: DashboardTab = DashboardTab.COSTS) {
        val current = state.value
        val vehicle = current.vehicle ?: return
        if (current.dashboard != null || current.draft != null || current.openingEntry ||
            current.entryPendingDeletion != null || current.deleting
        ) return
        refreshToday()
        setState(
            current.copy(
                dashboard = MonthlyDashboardState.open(
                    clock,
                    initialTab = initialTab,
                    calendarSystem = calendarSystem.value,
                ),
            ),
        )
        observeDashboard(vehicle.id)
    }

    fun selectDashboardMonth(month: JalaliMonth) {
        updateState { it.copy(dashboard = it.dashboard?.select(month)) }
    }

    fun selectDashboardTab(tab: DashboardTab) {
        updateState { it.copy(dashboard = it.dashboard?.selectTab(tab)) }
    }

    fun selectDashboardTimeframe(timeframe: StatisticsTimeframe) {
        updateState { it.copy(dashboard = it.dashboard?.selectTimeframe(timeframe)) }
    }

    fun retryDashboard() {
        val current = state.value
        val vehicle = current.vehicle ?: return
        val dashboard = current.dashboard?.takeIf { it.failed } ?: return
        refreshToday()
        setState(current.copy(dashboard = dashboard.copy(report = null, statistics = null, failed = false)))
        observeDashboard(vehicle.id)
    }

    private fun safeAllReadingsFlow(vehicleId: String) =
        repository.observeAllReadings(vehicleId)
            .catch { failure ->
                if (failure is CancellationException) throw failure
                if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                emit(emptyList())
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeDashboard(vehicleId: String) {
        dashboardObservation?.cancel()
        val generation = ++dashboardGeneration
        dashboardObservation = viewModelScope.launch {
            val statsFlow = combine(
                repository.observeHistoryForVehicle(vehicleId),
                safeAllReadingsFlow(vehicleId),
                todayTrigger,
                calendarSystem,
                appLanguage,
            ) { entries, readings, today, activeCal, activeLang ->
                DashboardStatsInput(entries, readings, today, activeCal, activeLang)
            }.mapLatest { (entries, readings, today, activeCal, activeLang) ->
                withContext(computeDispatcher) {
                    VehicleStatisticsCalculator.calculate(
                        entries = entries,
                        readings = readings,
                        today = today,
                        targetVehicleId = vehicleId,
                        calendarSystem = activeCal,
                        appLanguage = activeLang,
                    )
                }
            }

            val reportFlow = calendarSystem.flatMapLatest { activeCal ->
                repository.observeMonthlyReport(vehicleId, activeCal)
                    .mapLatest { report -> activeCal to report }
            }

            combine(reportFlow, statsFlow, ::Pair)
                .catch { failure ->
                    if (failure is CancellationException) throw failure
                    if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
                    updateState { current ->
                        if (current.vehicle?.id != vehicleId || dashboardGeneration != generation) {
                            return@updateState current
                        }
                        current.copy(
                            dashboard = current.dashboard?.copy(
                                report = null,
                                statistics = null,
                                failed = true,
                            ),
                        )
                    }
                }
                .collect { (calAndReport, statistics) ->
                    val (activeCal, report) = calAndReport
                    val activeCurrentMonth = AppCalendar.monthOf(todayDate(), activeCal)?.toJalaliMonth()
                    updateState { current ->
                        if (current.vehicle?.id != vehicleId || dashboardGeneration != generation) {
                            return@updateState current
                        }
                        val existingSelected = current.dashboard?.selectedMonth
                        val validSelected = existingSelected?.takeIf { sel ->
                            sel == activeCurrentMonth || report.months.any { it.month == sel }
                        }
                        current.copy(
                            dashboard = current.dashboard?.copy(
                                report = report,
                                statistics = statistics,
                                currentMonth = activeCurrentMonth,
                                selectedMonth = validSelected,
                                failed = false,
                            ),
                        )
                    }
                }
        }
    }

    fun newEntry() {
        val current = state.value
        val vehicle = current.vehicle ?: return
        if (current.draft != null || current.openingEntry || current.deleting) return
        setState(
            current.copy(
                draft = EntryDraft.create(vehicle.id, clock, calendarSystem.value, appLanguage.value),
                result = null,
                lastActionWasDelete = false,
            ),
        )
        loadRepeatEntryHints(vehicle.id, applyLastFuelPrice = true)
    }

    private fun loadRepeatEntryHints(vehicleId: String, applyLastFuelPrice: Boolean) {
        viewModelScope.launch {
            val fuelStations = repository.recentStationNames(vehicleId, EntryCategory.Fuel.key)
            val washStations = repository.recentStationNames(vehicleId, EntryCategory.Wash.key)
            val lastRate = if (applyLastFuelPrice) repository.latestFuelUnitPriceRialsPerLiter(vehicleId) else null
            updateState { current ->
                if (current.vehicle?.id != vehicleId) return@updateState current
                val updatedDraft = current.draft?.let { d ->
                    if (applyLastFuelPrice && !d.editing && !current.draftChanged &&
                        d.category == EntryCategory.Fuel && d.fuelPrice == null && d.customFuelPrice.isBlank() &&
                        lastRate != null && lastRate > 0L
                    ) {
                        val preset = FuelPrice.entries.firstOrNull { it.rialsPerLiter == lastRate }
                        if (preset != null) {
                            d.copy(fuelPrice = preset)
                        } else {
                            d.copy(
                                fuelPrice = FuelPrice.Custom,
                                customFuelPrice = org.unishiasy.vehiclelog.domain.Money.formatTomanInput(
                                    lastRate,
                                    appLanguage.value,
                                ),
                            )
                        }
                    } else {
                        d
                    }
                }
                current.copy(
                    draft = updatedDraft,
                    recentFuelStations = fuelStations,
                    recentWashStations = washStations,
                )
            }
        }
    }

    fun editEntry(id: String) {
        val current = state.value
        val vehicle = current.vehicle ?: return
        if (current.draft != null || current.openingEntry || current.deleting) return
        val uuid = runCatching { UUID.fromString(id) }.getOrNull()
        if (uuid == null) {
            updateState { it.copy(result = EntrySaveResult.NotFound, lastActionWasDelete = false) }
            return
        }
        updateState { it.copy(openingEntry = true, result = null, lastActionWasDelete = false) }
        viewModelScope.launch {
            val (draft, failure) = try {
                val saved = repository.findWithReading(uuid)?.takeIf { it.entry.vehicleId == vehicle.id }
                val draft = saved?.let { EntryDraft.edit(it, calendarSystem.value, appLanguage.value) }
                draft to EntrySaveResult.NotFound.takeIf { draft == null }
            } catch (_: SQLiteException) {
                null to EntrySaveResult.StorageFailure
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalStateException) {
                null to EntrySaveResult.StorageFailure
            }
            updateState { it.copy(draft = draft, openingEntry = false, result = failure) }
        }
    }

    fun requestDelete(id: String) {
        val current = state.value
        if (current.saving || current.openingEntry || current.deleting) return
        updateState { it.copy(entryPendingDeletion = id, result = null) }
    }

    fun cancelDelete() {
        if (state.value.deleting) return
        updateState { it.copy(entryPendingDeletion = null) }
    }

    fun confirmDelete() {
        val current = state.value
        val entryId = current.entryPendingDeletion ?: return
        val vehicle = current.vehicle ?: return
        if (current.deleting) return
        val uuid = runCatching { UUID.fromString(entryId) }.getOrNull()
        if (uuid == null) {
            updateState {
                it.copy(
                    entryPendingDeletion = null,
                    result = EntrySaveResult.NotFound,
                    lastActionWasDelete = true,
                )
            }
            return
        }
        updateState { it.copy(deleting = true) }
        viewModelScope.launch {
            val result = repository.deleteEntry(vehicle.id, uuid)
            updateState {
                it.copy(
                    deleting = false,
                    entryPendingDeletion = null,
                    draft = if (result == EntrySaveResult.Saved && it.draft?.id == uuid) null else it.draft,
                    result = result,
                    lastActionWasDelete = true,
                )
            }
        }
    }

    fun back() {
        val current = state.value
        if (current.tripCalculatorOpen) {
            closeTripCalculator()
            return
        }
        if (current.tripLogOpen) {
            closeTripLog()
            return
        }
        if (current.reportsExportOpen) {
            closeReportsExport()
            return
        }
        if (current.dashboard != null) {
            dashboardGeneration++
            dashboardObservation?.cancel()
            if (current.returnToHome) {
                observation?.cancel()
                setState(if (current.toolsOpen) LedgerUiState(toolsOpen = true) else LedgerUiState())
            } else {
                setState(current.copy(dashboard = null))
            }
            return
        }
        if (current.toolsOpen) {
            closeTools()
            return
        }
        if (current.saving || current.openingEntry || current.deleting) return
        if (current.entryPendingDeletion != null) {
            cancelDelete()
            return
        }
        if (current.inspectingEntryId != null) {
            dismissEntryDetail()
            return
        }
        if (current.draft != null && !current.returnToHome) {
            setState(
                current.copy(
                    draft = null,
                    draftChanged = false,
                    result = null,
                    fieldErrors = emptyMap(),
                    lastActionWasDelete = false,
                ),
            )
        } else {
            observation?.cancel()
            setState(LedgerUiState())
        }
    }

    fun changeCategory(category: EntryCategory) = change(
        setOf(EntryField.Category, EntryField.Amount, EntryField.Volume, EntryField.UnitPrice, EntryField.ServiceReminder),
    ) {
        it.copy(
            category = category,
            createServiceReminder = it.createServiceReminder && category.supportsServiceReminder,
            policyExpiry = if (category == EntryCategory.Insurance) {
                autoPolicyExpiry(it.date, calendarSystem.value, appLanguage.value)
            } else {
                it.policyExpiry
            },
        )
    }

    fun changePolicyReminder(enabled: Boolean) = change(setOf(EntryField.PolicyExpiry)) {
        val nextExpiry = if (enabled && it.policyExpiry.isBlank()) {
            autoPolicyExpiry(it.date, calendarSystem.value, appLanguage.value)
        } else {
            it.policyExpiry
        }
        it.copy(policyReminder = enabled, policyExpiry = nextExpiry)
    }

    fun changeServiceReminder(enabled: Boolean) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            createServiceReminder = enabled,
            serviceReminderThreshold = if (enabled) {
                it.serviceReminderThreshold ?: it.effectiveServiceReminderThreshold()
            } else {
                it.serviceReminderThreshold
            },
        )
    }

    fun changeServiceReminderThreshold(threshold: ReminderThreshold?) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(serviceReminderThreshold = threshold)
    }

    fun changeServiceReminderIntervalKm(intervalKm: Long) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Mileage,
            serviceReminderIntervalKm = intervalKm,
            serviceReminderUseCustomKm = false,
        )
    }

    fun selectCustomServiceReminderKm() = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Mileage,
            serviceReminderUseCustomKm = true,
        )
    }

    fun changeServiceReminderCustomKm(value: String) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Mileage,
            serviceReminderUseCustomKm = true,
            serviceReminderCustomKm = value,
        )
    }

    fun changeServiceReminderIntervalMonths(months: Int) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Date,
            serviceReminderIntervalMonths = months,
            serviceReminderUseCustomDate = false,
        )
    }

    fun selectCustomServiceReminderDate() = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Date,
            serviceReminderUseCustomDate = true,
        )
    }

    fun changeServiceReminderCustomDate(value: String) = change(setOf(EntryField.ServiceReminder)) {
        it.copy(
            serviceReminderThreshold = it.serviceReminderThreshold ?: ReminderThreshold.Date,
            serviceReminderUseCustomDate = true,
            serviceReminderCustomDate = value,
        )
    }

    fun changeField(field: EntryField, value: String) = change(
        when (field) {
            EntryField.Amount, EntryField.Volume, EntryField.UnitPrice ->
                setOf(EntryField.Amount, EntryField.Volume, EntryField.UnitPrice)
            else -> setOf(field)
        },
    ) {
        when (field) {
            EntryField.Category -> it
            EntryField.Amount -> it.copy(amount = value).withFuelAutoCalculation(EntryField.Amount, appLanguage.value)
            EntryField.Date -> if (it.category == EntryCategory.Insurance) {
                it.copy(date = value, policyExpiry = autoPolicyExpiry(value, calendarSystem.value, appLanguage.value))
            } else {
                it.copy(date = value)
            }
            EntryField.Volume -> it.copy(volume = value).withFuelAutoCalculation(EntryField.Volume, appLanguage.value)
            EntryField.UnitPrice -> it.copy(customFuelPrice = value).withFuelAutoCalculation(EntryField.UnitPrice, appLanguage.value)
            EntryField.Mileage -> it.copy(mileage = value)
            EntryField.Notes -> it.copy(notes = value)
            EntryField.CustomTitle -> it.copy(customTitle = value)
            EntryField.PartName -> it.copy(partName = value)
            EntryField.ServiceReminderPart -> it.copy(serviceReminderPartName = value)
            EntryField.StationName -> it.copy(stationName = value)
            EntryField.Time -> it.copy(time = value)
            EntryField.PolicyType -> it.copy(policyType = value)
            EntryField.PolicyExpiry -> it.copy(policyExpiry = value)
            EntryField.PolicyInsurer -> it.copy(policyInsurer = value)
            EntryField.PolicyNumber -> it.copy(policyNumber = value)
            EntryField.PolicyDiscount -> it.copy(policyDiscountPercent = value)
            EntryField.PolicyCoverage -> it.copy(policyCoverage = value)
            EntryField.ServiceReminder -> it
            EntryField.IncomeWorkHours -> it.copy(incomeWorkHours = value)
            EntryField.IncomeTripCount -> it.copy(incomeTripCount = value)
            EntryField.IncomeCommission -> it.copy(incomeCommissionAmount = value, incomeCommissionPercent = null)
        }
    }

    fun selectIncomeSource(sourceKey: String?) = change(emptySet()) {
        it.copy(incomeSource = if (it.incomeSource == sourceKey) null else sourceKey)
    }

    fun selectIncomeCommissionPercent(percent: Int?) = change(setOf(EntryField.IncomeCommission)) {
        val next = if (percent == 0 || it.incomeCommissionPercent == percent) null else percent
        it.copy(incomeCommissionPercent = next, incomeCommissionAmount = "")
    }

    fun selectFuelPrice(price: FuelPrice) = change(
        setOf(EntryField.UnitPrice, EntryField.Amount, EntryField.Volume),
    ) {
        it.copy(fuelPrice = price).withFuelAutoCalculation(EntryField.UnitPrice, appLanguage.value)
    }

    fun changeFullTank(isFullTank: Boolean) = change(emptySet()) {
        it.copy(isFullTank = isFullTank)
    }

    fun changeMissedPreviousFillUp(missed: Boolean) = change(emptySet()) {
        it.copy(missedPreviousFillUp = missed)
    }

    fun changeMileageTripMode(tripMode: Boolean) = change(setOf(EntryField.Mileage)) {
        if (it.mileageTripMode == tripMode) it else it.copy(mileageTripMode = tripMode, mileage = "")
    }

    fun selectFuelType(fuelType: String) {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving || draft.fuelType == fuelType) return
        change(emptySet()) { it.copy(fuelType = fuelType) }
        val vehicleId = current.vehicle?.id ?: return
        if (!draft.editing && draft.amount.isBlank() && draft.volume.isBlank()) {
            viewModelScope.launch {
                val lastPrice = repository.latestFuelUnitPriceRialsPerLiter(vehicleId, fuelType) ?: return@launch
                updateState { latest ->
                    val d = latest.draft ?: return@updateState latest
                    if (d.vehicleId != vehicleId || d.fuelType != fuelType || d.amount.isNotBlank() || d.volume.isNotBlank()) {
                        return@updateState latest
                    }
                    val matchingPreset = FuelPrice.entries.firstOrNull { it.rialsPerLiter == lastPrice }
                    latest.copy(
                        draft = if (matchingPreset != null) {
                            d.copy(fuelPrice = matchingPreset, customFuelPrice = "")
                        } else {
                            d.copy(
                                fuelPrice = FuelPrice.Custom,
                                customFuelPrice = org.unishiasy.vehiclelog.domain.Money.formatTomanInput(lastPrice, appLanguage.value),
                            )
                        },
                    )
                }
            }
        }
    }

    fun toggleMileageRemoval() = change(setOf(EntryField.Mileage)) {
        it.copy(omitMileage = !it.omitMileage)
    }

    private fun change(fields: Set<EntryField>, transform: (EntryDraft) -> EntryDraft) {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving) return
        val mileageChanged = EntryField.Mileage in fields || EntryField.Date in fields
        val clearsConflict = mileageChanged && current.result == EntrySaveResult.MileageConflict
        val changedDraft = transform(draft)
        val remainingErrors = current.fieldErrors - fields -
            if (EntryField.Volume in fields && current.fieldErrors[EntryField.UnitPrice] == R.string.ledger_fuel_total_invalid) {
                setOf(EntryField.UnitPrice)
            } else {
                emptySet()
            } -
            if (mileageChanged) setOf(EntryField.ServiceReminder) else emptySet()
        setState(
            current.copy(
                draft = changedDraft,
                draftChanged = current.draftChanged || draft != changedDraft,
                fieldErrors = if (clearsConflict) remainingErrors - EntryField.Mileage else remainingErrors,
                result = current.result.takeIf { it == EntrySaveResult.MileageConflict && !mileageChanged },
            )
        )
    }

    fun saveWithoutMileage() {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving || current.result != EntrySaveResult.MileageConflict) return
        val adjustedThreshold = if (
            draft.serviceReminderThreshold == ReminderThreshold.Mileage &&
            current.latestMileage == null
        ) {
            null
        } else {
            draft.serviceReminderThreshold
        }
        setState(
            current.copy(
                draft = draft.copy(
                    omitMileage = true,
                    serviceReminderThreshold = adjustedThreshold,
                ),
                draftChanged = true,
            ),
        )
        save()
    }

    fun changeSaveAsTemplate(enabled: Boolean) {
        updateState { current ->
            val draft = current.draft ?: return@updateState current
            if (current.saving) return@updateState current
            current.copy(draft = draft.copy(saveAsTemplate = enabled))
        }
    }

    fun changeTemplateName(name: String) {
        updateState { current ->
            val draft = current.draft ?: return@updateState current
            if (current.saving) return@updateState current
            current.copy(draft = draft.copy(templateName = name.take(40)))
        }
    }

    fun applyTemplate(template: org.unishiasy.vehiclelog.data.local.EntryTemplateEntity) {
        updateState { current ->
            val draft = current.draft ?: return@updateState current
            if (current.saving || draft.editing) return@updateState current
            val category = EntryCategory.entries.firstOrNull { it.key == template.category } ?: draft.category
            val amountText = template.amountRials?.takeIf { it > 0L }?.let {
                org.unishiasy.vehiclelog.domain.Money.formatTomanInput(it, appLanguage.value)
            }.orEmpty()
            val (partName, notesAfterPart) = extractPartAndNotes(category, template.notes)
            val (customTitle, cleanNotes) = extractCustomTitleAndNotes(category, notesAfterPart)
            val parsedTags = template.tags
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            current.copy(
                draft = draft.copy(
                    category = category,
                    amount = amountText,
                    partName = partName,
                    customTitle = customTitle,
                    notes = cleanNotes,
                    tags = parsedTags,
                    volume = "",
                    fuelPrice = null,
                    customFuelPrice = "",
                    autoFilledFuelField = null,
                    isFullTank = false,
                    fuelType = "regular",
                    missedPreviousFillUp = false,
                    stationName = "",
                    policyType = null,
                    policyInsurer = "",
                    policyNumber = "",
                    policyDiscountPercent = "",
                    policyCoverage = "",
                    policyExpiry = "",
                    policyReminder = false,
                    incomeSource = null,
                    incomeWorkHours = "",
                    incomeTripCount = "",
                    incomeCommissionPercent = null,
                    incomeCommissionAmount = "",
                ),
                draftChanged = true,
                fieldErrors = emptyMap(),
            )
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteTemplate(id)
        }
    }

    fun save() {
        val current = state.value
        val draft = current.draft ?: return
        if (current.saving) return
        when (val validation = draft.validate(
            fallbackMileageKm = current.latestMileage,
            tankCapacityMl = current.vehicle?.tankCapacityMl,
            calendar = calendarSystem.value,
            language = appLanguage.value,
        )) {
            is DraftValidation.Invalid -> setState(current.copy(fieldErrors = validation.errors))
            is DraftValidation.Valid -> {
                setState(current.copy(saving = true, fieldErrors = emptyMap(), result = null, lastActionWasDelete = false))
                viewModelScope.launch {
                    val result = if (draft.editing) {
                        repository.update(draft.id, validation.input, validation.readingEdit)
                    } else {
                        repository.create(
                            draft.id,
                            draft.createdAt,
                            validation.input,
                            validation.kilometers,
                            validation.serviceReminder,
                        )
                    }
                    if (result == EntrySaveResult.Saved && !draft.editing && draft.saveAsTemplate &&
                        draft.category != EntryCategory.Fuel && draft.category != EntryCategory.Insurance
                    ) {
                        val fallbackTitle = draft.customTitle.trim()
                            .ifBlank { draft.partName.trim() }
                            .ifBlank { draft.notes.trim().lineSequence().firstOrNull().orEmpty().take(32) }
                            .ifBlank { validation.input.category }
                        val finalTitle = draft.templateName.trim().ifBlank { fallbackTitle }
                        repository.saveTemplate(
                            org.unishiasy.vehiclelog.data.local.EntryTemplateEntity(
                                id = UUID.randomUUID().toString(),
                                title = finalTitle,
                                category = validation.input.category,
                                amountRials = validation.input.amountRials,
                                notes = validation.input.notes,
                                tags = validation.input.tags,
                                createdAtEpochMillis = clock.millis(),
                            ),
                        )
                    }
                    if (result == EntrySaveResult.Saved && state.value.returnToHome) {
                        observation?.cancel()
                        dashboardGeneration++
                        dashboardObservation?.cancel()
                        setState(LedgerUiState())
                        mutableHomeEntrySaved.value = true
                    } else {
                        updateState {
                            it.copy(
                                draft = it.draft.takeUnless { result == EntrySaveResult.Saved },
                                returnToHome = it.returnToHome && result != EntrySaveResult.Saved,
                                draftChanged = it.draftChanged && result != EntrySaveResult.Saved,
                                saving = false,
                                result = result,
                                fieldErrors = result.fieldErrors(),
                                lastActionWasDelete = false,
                            )
                        }
                    }
                }
            }
        }
    }

    fun consumeHomeEntrySaved() {
        mutableHomeEntrySaved.value = false
    }

    fun consumeTransientResult() {
        updateState { if (it.draft == null && it.result != null) it.copy(result = null, lastActionWasDelete = false) else it }
    }

    private fun setState(next: LedgerUiState) {
        mutableState.value = next
        persistState(next)
    }

    private inline fun updateState(transform: (LedgerUiState) -> LedgerUiState) {
        var nextState: LedgerUiState? = null
        mutableState.update { current ->
            transform(current).also { nextState = it }
        }
        nextState?.let(::persistState)
    }

    private fun persistState(state: LedgerUiState) {
        val handle = savedStateHandle ?: return
        val vehicle = state.vehicle
        handle[KEY_VEHICLE_PRESENT] = vehicle != null
        handle[KEY_VEHICLE_ID] = vehicle?.id
        handle[KEY_VEHICLE_KIND] = vehicle?.kind
        handle[KEY_VEHICLE_LABEL] = vehicle?.displayLabel
        handle[KEY_VEHICLE_CATALOG] = vehicle?.catalogKey
        handle[KEY_VEHICLE_YEAR] = vehicle?.productionYear
        handle[KEY_VEHICLE_CALENDAR] = vehicle?.productionYearCalendar
        handle[KEY_VEHICLE_TANK_CAPACITY_ML] = vehicle?.tankCapacityMl
        handle[KEY_VEHICLE_IS_BI_FUEL] = vehicle?.isBiFuel

        val draft = state.draft
        handle[KEY_DRAFT_PRESENT] = draft != null
        handle[KEY_RETURN_TO_HOME] = state.returnToHome
        handle[KEY_DRAFT_CHANGED] = state.draftChanged
        handle[KEY_DRAFT_VEHICLE_ID] = draft?.vehicleId
        handle[KEY_DRAFT_ID] = draft?.id?.toString()
        handle[KEY_DRAFT_CREATED_AT] = draft?.createdAt
        handle[KEY_DRAFT_EDITING] = draft?.editing
        handle[KEY_DRAFT_CATEGORY] = draft?.category?.key
        handle[KEY_DRAFT_AMOUNT] = draft?.amount
        handle[KEY_DRAFT_DATE] = draft?.date
        handle[KEY_DRAFT_ORIGINAL_DATE] = draft?.originalGregorianDate
        handle[KEY_DRAFT_VOLUME] = draft?.volume
        handle[KEY_ORIGINAL_FUEL_AMOUNT] = draft?.originalFuelAmountRials
        handle[KEY_ORIGINAL_FUEL_VOLUME] = draft?.originalFuelVolumeMl
        handle[KEY_FUEL_PRICE] = draft?.fuelPrice?.name
        handle[KEY_CUSTOM_FUEL_PRICE] = draft?.customFuelPrice
        handle[KEY_DRAFT_MILEAGE] = draft?.mileage
        handle[KEY_DRAFT_ORIGINAL_MILEAGE] = draft?.originalMileage
        handle[KEY_DRAFT_OMIT_MILEAGE] = draft?.omitMileage
        handle[KEY_DRAFT_NOTES] = draft?.notes
        handle[KEY_DRAFT_CUSTOM_TITLE] = draft?.customTitle
        handle[KEY_DRAFT_PART_NAME] = draft?.partName
        handle[KEY_SERVICE_REMINDER_PART] = draft?.serviceReminderPartName
        handle[KEY_DRAFT_STATION_NAME] = draft?.stationName
        handle[KEY_DRAFT_TIME] = draft?.time
        handle[KEY_POLICY_TYPE] = draft?.policyType
        handle[KEY_POLICY_INSURER] = draft?.policyInsurer
        handle[KEY_POLICY_NUMBER] = draft?.policyNumber
        handle[KEY_POLICY_DISCOUNT] = draft?.policyDiscountPercent
        handle[KEY_POLICY_COVERAGE] = draft?.policyCoverage
        handle[KEY_POLICY_EXPIRY] = draft?.policyExpiry
        handle[KEY_POLICY_REMINDER] = draft?.policyReminder
        handle[KEY_DRAFT_IS_FULL_TANK] = draft?.isFullTank
        handle[KEY_SERVICE_REMINDER] = draft?.createServiceReminder
        handle[KEY_SERVICE_REMINDER_THRESHOLD] = draft?.serviceReminderThreshold?.name
        handle[KEY_SERVICE_REMINDER_INTERVAL_KM] = draft?.serviceReminderIntervalKm
        handle[KEY_SERVICE_REMINDER_USE_CUSTOM_KM] = draft?.serviceReminderUseCustomKm
        handle[KEY_SERVICE_REMINDER_CUSTOM_KM] = draft?.serviceReminderCustomKm
        handle[KEY_SERVICE_REMINDER_INTERVAL_MONTHS] = draft?.serviceReminderIntervalMonths
        handle[KEY_SERVICE_REMINDER_USE_CUSTOM_DATE] = draft?.serviceReminderUseCustomDate
        handle[KEY_SERVICE_REMINDER_CUSTOM_DATE] = draft?.serviceReminderCustomDate
        handle[KEY_DRAFT_AUTO_FILLED_FUEL_FIELD] = draft?.autoFilledFuelField?.name
        handle[KEY_DRAFT_RECEIPT_PHOTO_URI] = draft?.receiptPhotoUri
        handle[KEY_DRAFT_TAGS] = draft?.tags?.let { ArrayList(it) }
        handle[KEY_DRAFT_SAVE_AS_TEMPLATE] = draft?.saveAsTemplate
        handle[KEY_DRAFT_TEMPLATE_NAME] = draft?.templateName
        handle[KEY_DRAFT_INCOME_SOURCE] = draft?.incomeSource
        handle[KEY_DRAFT_INCOME_WORK_HOURS] = draft?.incomeWorkHours
        handle[KEY_DRAFT_INCOME_TRIP_COUNT] = draft?.incomeTripCount
        handle[KEY_DRAFT_INCOME_COMMISSION_PERCENT] = draft?.incomeCommissionPercent
        handle[KEY_DRAFT_INCOME_COMMISSION_AMOUNT] = draft?.incomeCommissionAmount
        handle[KEY_DRAFT_FUEL_TYPE] = draft?.fuelType
        handle[KEY_DRAFT_MISSED_PREVIOUS_FILL_UP] = draft?.missedPreviousFillUp
        handle[KEY_DRAFT_MILEAGE_TRIP_MODE] = draft?.mileageTripMode

        val dashboard = state.dashboard
        handle[KEY_DASHBOARD_OPEN] = dashboard != null
        handle[KEY_DASHBOARD_CUR_YEAR] = dashboard?.currentMonth?.year
        handle[KEY_DASHBOARD_CUR_MONTH] = dashboard?.currentMonth?.month
        handle[KEY_DASHBOARD_SEL_YEAR] = dashboard?.selectedMonth?.year
        handle[KEY_DASHBOARD_SEL_MONTH] = dashboard?.selectedMonth?.month
        handle[KEY_DASHBOARD_TAB] = dashboard?.selectedTab?.name
        handle[KEY_DASHBOARD_TIMEFRAME] = dashboard?.selectedTimeframe?.name

        handle[KEY_INSPECTING_ENTRY_ID] = state.inspectingEntryId
        handle[KEY_PENDING_DELETION_ID] = state.entryPendingDeletion
        handle[KEY_TOOLS_OPEN] = state.toolsOpen
        handle[KEY_TRIP_CALCULATOR_OPEN] = state.tripCalculatorOpen
        handle[KEY_TRIP_LOG_OPEN] = state.tripLogOpen
        handle[KEY_REPORTS_EXPORT_OPEN] = state.reportsExportOpen
    }

    companion object {
        private const val KEY_TOOLS_OPEN = "ledger_vm_tools_open"
        private const val KEY_TRIP_CALCULATOR_OPEN = "ledger_vm_trip_calculator_open"
        private const val KEY_TRIP_LOG_OPEN = "ledger_vm_trip_log_open"
        private const val KEY_REPORTS_EXPORT_OPEN = "ledger_vm_reports_export_open"
        private const val KEY_VEHICLE_PRESENT = "ledger_vm_vehicle_present"
        private const val KEY_VEHICLE_ID = "ledger_vm_vehicle_id"
        private const val KEY_VEHICLE_KIND = "ledger_vm_vehicle_kind"
        private const val KEY_VEHICLE_LABEL = "ledger_vm_vehicle_label"
        private const val KEY_VEHICLE_CATALOG = "ledger_vm_vehicle_catalog"
        private const val KEY_VEHICLE_YEAR = "ledger_vm_vehicle_year"
        private const val KEY_VEHICLE_CALENDAR = "ledger_vm_vehicle_calendar"
        private const val KEY_VEHICLE_TANK_CAPACITY_ML = "ledger_vm_vehicle_tank_capacity_ml"
        private const val KEY_VEHICLE_IS_BI_FUEL = "ledger_vm_vehicle_is_bi_fuel"

        private const val KEY_DRAFT_CHANGED = "ledger_vm_draft_changed"
        private const val KEY_RETURN_TO_HOME = "ledger_vm_return_to_home"
        private const val KEY_DRAFT_PRESENT = "ledger_vm_draft_present"
        private const val KEY_DRAFT_VEHICLE_ID = "ledger_vm_draft_vehicle_id"
        private const val KEY_DRAFT_ID = "ledger_vm_draft_id"
        private const val KEY_DRAFT_CREATED_AT = "ledger_vm_draft_created_at"
        private const val KEY_DRAFT_EDITING = "ledger_vm_draft_editing"
        private const val KEY_DRAFT_CATEGORY = "ledger_vm_draft_category"
        private const val KEY_DRAFT_AMOUNT = "ledger_vm_draft_amount"
        private const val KEY_DRAFT_DATE = "ledger_vm_draft_date"
        private const val KEY_DRAFT_ORIGINAL_DATE = "ledger_vm_draft_original_date"
        private const val KEY_ORIGINAL_FUEL_AMOUNT = "ledger_vm_original_fuel_amount"
        private const val KEY_ORIGINAL_FUEL_VOLUME = "ledger_vm_original_fuel_volume"
        private const val KEY_FUEL_PRICE = "ledger_vm_fuel_price"
        private const val KEY_CUSTOM_FUEL_PRICE = "ledger_vm_custom_fuel_price"
        private const val KEY_DRAFT_VOLUME = "ledger_vm_draft_volume"
        private const val KEY_DRAFT_MILEAGE = "ledger_vm_draft_mileage"
        private const val KEY_DRAFT_ORIGINAL_MILEAGE = "ledger_vm_draft_original_mileage"
        private const val KEY_DRAFT_OMIT_MILEAGE = "ledger_vm_draft_omit_mileage"
        private const val KEY_DRAFT_NOTES = "ledger_vm_draft_notes"
        private const val KEY_DRAFT_CUSTOM_TITLE = "ledger_vm_draft_custom_title"
        private const val KEY_POLICY_TYPE = "ledger_vm_policy_type"
        private const val KEY_POLICY_INSURER = "ledger_vm_policy_insurer"
        private const val KEY_POLICY_NUMBER = "ledger_vm_policy_number"
        private const val KEY_POLICY_DISCOUNT = "ledger_vm_policy_discount"
        private const val KEY_POLICY_COVERAGE = "ledger_vm_policy_coverage"
        private const val KEY_POLICY_EXPIRY = "ledger_vm_policy_expiry"
        private const val KEY_POLICY_REMINDER = "ledger_vm_policy_reminder"
        private const val KEY_DRAFT_TIME = "ledger_vm_draft_time"
        private const val KEY_DRAFT_PART_NAME = "ledger_vm_draft_part_name"
        private const val KEY_SERVICE_REMINDER_PART = "ledger_vm_service_reminder_part"
        private const val KEY_DRAFT_STATION_NAME = "ledger_vm_draft_station_name"
        private const val KEY_DRAFT_IS_FULL_TANK = "ledger_vm_draft_is_full_tank"
        private const val KEY_SERVICE_REMINDER = "ledger_vm_service_reminder"
        private const val KEY_SERVICE_REMINDER_THRESHOLD = "ledger_vm_service_reminder_threshold"
        private const val KEY_SERVICE_REMINDER_INTERVAL_KM = "ledger_vm_service_reminder_interval_km"
        private const val KEY_SERVICE_REMINDER_USE_CUSTOM_KM = "ledger_vm_service_reminder_use_custom_km"
        private const val KEY_SERVICE_REMINDER_CUSTOM_KM = "ledger_vm_service_reminder_custom_km"
        private const val KEY_SERVICE_REMINDER_INTERVAL_MONTHS = "ledger_vm_service_reminder_interval_months"
        private const val KEY_SERVICE_REMINDER_USE_CUSTOM_DATE = "ledger_vm_service_reminder_use_custom_date"
        private const val KEY_SERVICE_REMINDER_CUSTOM_DATE = "ledger_vm_service_reminder_custom_date"
        private const val KEY_DRAFT_AUTO_FILLED_FUEL_FIELD = "ledger_vm_draft_auto_filled_fuel_field"
        private const val KEY_DRAFT_RECEIPT_PHOTO_URI = "ledger_vm_draft_receipt_photo_uri"
        private const val KEY_DRAFT_TAGS = "ledger_vm_draft_tags"
        private const val KEY_DRAFT_SAVE_AS_TEMPLATE = "ledger_vm_draft_save_as_template"
        private const val KEY_DRAFT_TEMPLATE_NAME = "ledger_vm_draft_template_name"
        private const val KEY_DRAFT_INCOME_SOURCE = "ledger_vm_draft_income_source"
        private const val KEY_DRAFT_INCOME_WORK_HOURS = "ledger_vm_draft_income_work_hours"
        private const val KEY_DRAFT_INCOME_TRIP_COUNT = "ledger_vm_draft_income_trip_count"
        private const val KEY_DRAFT_INCOME_COMMISSION_PERCENT = "ledger_vm_draft_income_commission_percent"
        private const val KEY_DRAFT_INCOME_COMMISSION_AMOUNT = "ledger_vm_draft_income_commission_amount"
        private const val KEY_DRAFT_FUEL_TYPE = "ledger_vm_draft_fuel_type"
        private const val KEY_DRAFT_MISSED_PREVIOUS_FILL_UP = "ledger_vm_draft_missed_previous_fill_up"
        private const val KEY_DRAFT_MILEAGE_TRIP_MODE = "ledger_vm_draft_mileage_trip_mode"

        private const val KEY_DASHBOARD_OPEN = "ledger_vm_dashboard_open"
        private const val KEY_DASHBOARD_CUR_YEAR = "ledger_vm_dashboard_cur_year"
        private const val KEY_DASHBOARD_CUR_MONTH = "ledger_vm_dashboard_cur_month"
        private const val KEY_DASHBOARD_SEL_YEAR = "ledger_vm_dashboard_sel_year"
        private const val KEY_DASHBOARD_SEL_MONTH = "ledger_vm_dashboard_sel_month"
        private const val KEY_DASHBOARD_TAB = "ledger_vm_dashboard_tab"
        private const val KEY_DASHBOARD_TIMEFRAME = "ledger_vm_dashboard_timeframe"
        private const val KEY_INSPECTING_ENTRY_ID = "ledger_vm_inspecting_entry_id"
        private const val KEY_PENDING_DELETION_ID = "ledger_vm_pending_deletion_id"

        private fun restoreInitialState(handle: SavedStateHandle?): LedgerUiState {
            if (handle == null) return LedgerUiState()
            val vehicle = if (handle.get<Boolean>(KEY_VEHICLE_PRESENT) == true) {
                val id = handle.get<String>(KEY_VEHICLE_ID)
                val kind = handle.get<String>(KEY_VEHICLE_KIND)
                val label = handle.get<String>(KEY_VEHICLE_LABEL)
                if (id != null && kind != null && label != null) {
                    VehicleEntity(
                        id = id,
                        kind = kind,
                        displayLabel = label,
                        catalogKey = handle.get<String>(KEY_VEHICLE_CATALOG),
                        productionYear = handle.get<Int>(KEY_VEHICLE_YEAR),
                        productionYearCalendar = handle.get<String>(KEY_VEHICLE_CALENDAR),
                        tankCapacityMl = handle.get<Long>(KEY_VEHICLE_TANK_CAPACITY_ML),
                        isBiFuel = handle.get<Boolean>(KEY_VEHICLE_IS_BI_FUEL) == true,
                    )
                } else null
            } else null
            val toolsOpen = handle.get<Boolean>(KEY_TOOLS_OPEN) == true
            val tripCalculatorOpen = handle.get<Boolean>(KEY_TRIP_CALCULATOR_OPEN) == true
            val tripLogOpen = handle.get<Boolean>(KEY_TRIP_LOG_OPEN) == true
            val reportsExportOpen = handle.get<Boolean>(KEY_REPORTS_EXPORT_OPEN) == true
            if (vehicle == null) {
                return LedgerUiState(
                    toolsOpen = toolsOpen,
                    tripCalculatorOpen = tripCalculatorOpen,
                    tripLogOpen = tripLogOpen,
                    reportsExportOpen = reportsExportOpen,
                )
            }

            val draft = if (handle.get<Boolean>(KEY_DRAFT_PRESENT) == true) {
                val draftVehicleId = handle.get<String>(KEY_DRAFT_VEHICLE_ID)
                val draftId = handle.get<String>(KEY_DRAFT_ID)?.let { raw ->
                    runCatching { UUID.fromString(raw) }.getOrNull()
                }
                val createdAt = handle.get<Long>(KEY_DRAFT_CREATED_AT)
                val categoryKey = handle.get<String>(KEY_DRAFT_CATEGORY)
                val category = EntryCategory.entries.firstOrNull { it.key == categoryKey }
                val editing = handle.get<Boolean>(KEY_DRAFT_EDITING) == true
                val categoryRestorable = category != null || (categoryKey == null && !editing)
                if (draftVehicleId != null && draftId != null && createdAt != null && categoryRestorable) {
                    EntryDraft(
                        vehicleId = draftVehicleId,
                        id = draftId,
                        createdAt = createdAt,
                        editing = editing,
                        category = category,
                        amount = handle.get<String>(KEY_DRAFT_AMOUNT).orEmpty(),
                        date = handle.get<String>(KEY_DRAFT_DATE).orEmpty(),
                        originalGregorianDate = handle.get<String>(KEY_DRAFT_ORIGINAL_DATE),
                        volume = handle.get<String>(KEY_DRAFT_VOLUME).orEmpty(),
                        originalFuelAmountRials = handle.get<Long>(KEY_ORIGINAL_FUEL_AMOUNT),
                        originalFuelVolumeMl = handle.get<Long>(KEY_ORIGINAL_FUEL_VOLUME),
                        fuelPrice = FuelPrice.entries.firstOrNull { it.name == handle.get<String>(KEY_FUEL_PRICE) },
                        customFuelPrice = handle.get<String>(KEY_CUSTOM_FUEL_PRICE).orEmpty(),
                        mileage = handle.get<String>(KEY_DRAFT_MILEAGE).orEmpty(),
                        originalMileage = handle.get<Long>(KEY_DRAFT_ORIGINAL_MILEAGE),
                        omitMileage = handle.get<Boolean>(KEY_DRAFT_OMIT_MILEAGE) == true,
                        notes = handle.get<String>(KEY_DRAFT_NOTES).orEmpty(),
                        customTitle = handle.get<String>(KEY_DRAFT_CUSTOM_TITLE).orEmpty(),
                        partName = handle.get<String>(KEY_DRAFT_PART_NAME).orEmpty(),
                        serviceReminderPartName = handle.get<String>(KEY_SERVICE_REMINDER_PART).orEmpty(),
                        stationName = handle.get<String>(KEY_DRAFT_STATION_NAME).orEmpty(),
                        time = handle.get<String>(KEY_DRAFT_TIME).orEmpty(),
                        policyType = handle.get<String>(KEY_POLICY_TYPE),
                        policyInsurer = handle.get<String>(KEY_POLICY_INSURER).orEmpty(),
                        policyNumber = handle.get<String>(KEY_POLICY_NUMBER).orEmpty(),
                        policyDiscountPercent = handle.get<String>(KEY_POLICY_DISCOUNT).orEmpty(),
                        policyCoverage = handle.get<String>(KEY_POLICY_COVERAGE).orEmpty(),
                        policyExpiry = handle.get<String>(KEY_POLICY_EXPIRY).orEmpty(),
                        policyReminder = handle.get<Boolean>(KEY_POLICY_REMINDER) ?: false,
                        isFullTank = handle.get<Boolean>(KEY_DRAFT_IS_FULL_TANK) == true,
                        createServiceReminder = handle.get<Boolean>(KEY_SERVICE_REMINDER) == true,
                        serviceReminderThreshold = handle.get<String>(KEY_SERVICE_REMINDER_THRESHOLD)?.let { raw ->
                            ReminderThreshold.entries.firstOrNull { it.name == raw }
                        },
                        serviceReminderIntervalKm = handle.get<Long>(KEY_SERVICE_REMINDER_INTERVAL_KM)
                            ?: DEFAULT_SERVICE_INTERVAL_KM,
                        serviceReminderUseCustomKm = handle.get<Boolean>(KEY_SERVICE_REMINDER_USE_CUSTOM_KM) == true,
                        serviceReminderCustomKm = handle.get<String>(KEY_SERVICE_REMINDER_CUSTOM_KM).orEmpty(),
                        serviceReminderIntervalMonths = handle.get<Int>(KEY_SERVICE_REMINDER_INTERVAL_MONTHS)
                            ?: DEFAULT_SERVICE_INTERVAL_MONTHS,
                        serviceReminderUseCustomDate = handle.get<Boolean>(KEY_SERVICE_REMINDER_USE_CUSTOM_DATE) == true,
                        serviceReminderCustomDate = handle.get<String>(KEY_SERVICE_REMINDER_CUSTOM_DATE).orEmpty(),
                        autoFilledFuelField = handle.get<String>(KEY_DRAFT_AUTO_FILLED_FUEL_FIELD)?.let { raw ->
                            EntryField.entries.firstOrNull { it.name == raw }
                        },
                        receiptPhotoUri = handle.get<String>(KEY_DRAFT_RECEIPT_PHOTO_URI),
                        tags = handle.get<ArrayList<String>>(KEY_DRAFT_TAGS)?.toList().orEmpty(),
                        saveAsTemplate = handle.get<Boolean>(KEY_DRAFT_SAVE_AS_TEMPLATE) == true,
                        templateName = handle.get<String>(KEY_DRAFT_TEMPLATE_NAME).orEmpty(),
                        incomeSource = handle.get<String>(KEY_DRAFT_INCOME_SOURCE),
                        incomeWorkHours = handle.get<String>(KEY_DRAFT_INCOME_WORK_HOURS).orEmpty(),
                        incomeTripCount = handle.get<String>(KEY_DRAFT_INCOME_TRIP_COUNT).orEmpty(),
                        incomeCommissionPercent = handle.get<Int>(KEY_DRAFT_INCOME_COMMISSION_PERCENT),
                        incomeCommissionAmount = handle.get<String>(KEY_DRAFT_INCOME_COMMISSION_AMOUNT).orEmpty(),
                        fuelType = handle.get<String>(KEY_DRAFT_FUEL_TYPE) ?: "regular",
                        missedPreviousFillUp = handle.get<Boolean>(KEY_DRAFT_MISSED_PREVIOUS_FILL_UP) == true,
                        mileageTripMode = handle.get<Boolean>(KEY_DRAFT_MILEAGE_TRIP_MODE) == true,
                    )
                } else null
            } else null

            val dashboard = if (handle.get<Boolean>(KEY_DASHBOARD_OPEN) == true) {
                val curYear = handle.get<Int>(KEY_DASHBOARD_CUR_YEAR)
                val curMonth = handle.get<Int>(KEY_DASHBOARD_CUR_MONTH)
                val selYear = handle.get<Int>(KEY_DASHBOARD_SEL_YEAR)
                val selMonth = handle.get<Int>(KEY_DASHBOARD_SEL_MONTH)
                val current = if (curYear != null && curMonth != null) JalaliMonth(curYear, curMonth) else null
                val selected = if (selYear != null && selMonth != null) JalaliMonth(selYear, selMonth) else current
                val tab = handle.get<String>(KEY_DASHBOARD_TAB)?.let { raw ->
                    DashboardTab.entries.firstOrNull { it.name == raw }
                } ?: DashboardTab.COSTS
                val timeframe = handle.get<String>(KEY_DASHBOARD_TIMEFRAME)?.let { raw ->
                    StatisticsTimeframe.entries.firstOrNull { it.name == raw }
                } ?: StatisticsTimeframe.ALL_TIME
                MonthlyDashboardState(
                    currentMonth = current,
                    selectedMonth = selected,
                    selectedTab = tab,
                    selectedTimeframe = timeframe,
                )
            } else null

            return LedgerUiState(
                vehicle = vehicle,
                draft = draft,
                returnToHome = (draft != null || dashboard != null) && handle.get<Boolean>(KEY_RETURN_TO_HOME) == true,
                draftChanged = draft != null && handle.get<Boolean>(KEY_DRAFT_CHANGED) == true,
                dashboard = dashboard,
                inspectingEntryId = handle.get<String>(KEY_INSPECTING_ENTRY_ID),
                entryPendingDeletion = handle.get<String>(KEY_PENDING_DELETION_ID),
                toolsOpen = toolsOpen,
                tripCalculatorOpen = tripCalculatorOpen,
                tripLogOpen = tripLogOpen,
                reportsExportOpen = reportsExportOpen,
            )
        }
    }
}

private data class DashboardStatsInput(
    val entries: List<HistoryEntry>,
    val readings: List<OdometerReadingEntity>,
    val today: LocalDate,
    val calendarSystem: CalendarSystem,
    val appLanguage: AppLanguage,
)

private fun EntrySaveResult.fieldErrors(): Map<EntryField, Int> = when (this) {
    EntrySaveResult.InvalidOccurrenceDate -> mapOf(EntryField.Date to R.string.ledger_date_invalid)
    EntrySaveResult.InvalidAmount -> mapOf(EntryField.Amount to R.string.ledger_amount_invalid)
    EntrySaveResult.InvalidFuelVolume -> mapOf(EntryField.Volume to R.string.ledger_volume_invalid)
    EntrySaveResult.InvalidFuelUnitPrice -> mapOf(EntryField.UnitPrice to R.string.ledger_fuel_price_invalid)
    EntrySaveResult.InvalidKilometers -> mapOf(EntryField.Mileage to R.string.ledger_mileage_invalid)
    EntrySaveResult.MileageConflict -> mapOf(EntryField.Mileage to R.string.ledger_mileage_conflict)
    else -> emptyMap()
}
