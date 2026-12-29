package org.unishiasy.vehiclelog.ui.reminders

import android.database.sqlite.SQLiteException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.data.LedgerRepository
import org.unishiasy.vehiclelog.data.ReminderProgress
import org.unishiasy.vehiclelog.data.ReminderRepository
import org.unishiasy.vehiclelog.data.ReminderState
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.ReminderWriteResult
import org.unishiasy.vehiclelog.data.isDue
import org.unishiasy.vehiclelog.data.progress
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

internal data class ReminderList(
    val rows: List<ReminderEntity>,
    val due: List<ReminderEntity>,
    val mileage: Long?,
    val thresholds: ReminderThresholds = ReminderThresholds(),
    val progressById: Map<String, ReminderProgress> = emptyMap(),
    val today: LocalDate? = null,
)

internal data class RemindersUiState(
    val vehicle: VehicleEntity? = null,
    val observedVehicleId: String? = null,
    val list: ReminderList? = null,
    val loadFailed: Boolean = false,
    val loadAttempt: Int = 0,
    val draft: ReminderDraft = ReminderDraft(),
    val showValidation: Boolean = false,
    val writing: Boolean = false,
    val message: ReminderMessage? = null,
    val actionId: UUID? = null,
    val lastCompletedForRecurring: ReminderEntity? = null,
    val thresholds: ReminderThresholds = ReminderThresholds(),
)

internal enum class ReminderMessage { Created, Updated, Completed, Canceled, Failed, NoActiveReminder }

internal class RemindersViewModel(
    private val repository: ReminderRepository,
    private val ledger: LedgerRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val savedStateHandle: SavedStateHandle? = null,
    private val reminderThresholds: StateFlow<ReminderThresholds> = MutableStateFlow(ReminderThresholds()),
    private val appLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.PERSIAN),
    private val calendarSystem: StateFlow<CalendarSystem> = MutableStateFlow(CalendarSystem.JALALI),
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        restoreInitialState(savedStateHandle).copy(thresholds = reminderThresholds.value),
    )
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            reminderThresholds.collect { thresholds ->
                updateState { it.copy(thresholds = thresholds) }
            }
        }
    }

    fun todayDate(): LocalDate = JalaliDates.captureDefaultDate(clock)

    fun open(vehicle: VehicleEntity) {
        updateState {
            it.copy(
                vehicle = vehicle,
                draft = ReminderDraft(),
                showValidation = false,
                message = null,
                actionId = null,
                lastCompletedForRecurring = null,
            )
        }
    }

    fun back() {
        if (!state.value.writing) updateState { it.copy(vehicle = null) }
    }

    fun clearMessage() {
        updateState { if (it.message != null) it.copy(message = null) else it }
    }

    fun clearVehicleState() {
        updateState {
            RemindersUiState(thresholds = it.thresholds)
        }
    }

    fun retry() {
        updateState { it.copy(loadAttempt = it.loadAttempt + 1) }
    }

    suspend fun observe(vehicleId: String) {
        updateState { current ->
            current.copy(
                observedVehicleId = vehicleId,
                list = current.list.takeIf { current.observedVehicleId == vehicleId },
                loadFailed = false,
            )
        }
        val dates = flow {
            while (true) {
                val now = clock.instant()
                emit(JalaliDates.captureDefaultDate(Clock.fixed(now, clock.zone)))
                // Recheck periodically to bound staleness after manual wall-clock changes.
                delay(millisUntilTehranMidnight(now).coerceAtMost(3_600_000))
            }
        }
        combine(
            repository.observeForVehicle(vehicleId),
            ledger.observeCurrentMileage(vehicleId),
            dates,
            reminderThresholds,
        ) { rows, mileage, today, thresholds ->
            val progressById = buildMap {
                for (row in rows) {
                    row.progress(today, mileage, thresholds)?.let { put(row.id, it) }
                }
            }
            ReminderList(
                rows = rows,
                due = rows.filter { it.isDue(today, mileage) },
                mileage = mileage,
                thresholds = thresholds,
                progressById = progressById,
                today = today,
            )
        }.catch { failure ->
            if (failure !is SQLiteException && failure !is IllegalStateException) throw failure
            updateState { it.copy(loadFailed = true) }
        }.collect { list ->
            updateState { it.copy(list = list, thresholds = list.thresholds, loadFailed = false) }
        }
    }

    fun edit(change: (ReminderDraft) -> ReminderDraft) {
        if (!state.value.writing) {
            updateState { it.copy(draft = change(it.draft), message = null, actionId = null) }
        }
    }

    fun startEditing(reminder: ReminderEntity) {
        if (state.value.writing || reminder.state != ReminderState.Active.key) return
        updateState {
            it.copy(
                draft = ReminderDraft.edit(reminder, calendarSystem.value, appLanguage.value),
                showValidation = false,
                message = null,
                actionId = null,
                lastCompletedForRecurring = null,
            )
        }
    }

    fun cancelEditing() {
        if (state.value.writing) return
        updateState {
            it.copy(
                draft = ReminderDraft(),
                showValidation = false,
                message = null,
                actionId = null,
            )
        }
    }

    fun preparePreset(
        title: String,
        months: Int?,
        intervalKm: Long?,
    ) {
        if (state.value.writing) return
        val baseKm = state.value.list?.mileage
        val threshold = when {
            months != null && intervalKm != null && baseKm != null -> ReminderThreshold.Both
            intervalKm != null && months == null -> ReminderThreshold.Mileage
            else -> ReminderThreshold.Date
        }
        val nextDate = months?.let { m ->
            AppCalendar.addMonths(todayDate().toString(), m, calendarSystem.value)
                ?.let { AppCalendar.formatDateInput(it, calendarSystem.value, appLanguage.value) }
        }.orEmpty()
        val nextKm = if (intervalKm != null && (threshold == ReminderThreshold.Mileage || threshold == ReminderThreshold.Both)) {
            val start = baseKm ?: 0L
            val target = if (start > Long.MAX_VALUE - intervalKm) Long.MAX_VALUE else start + intervalKm
            AppFormatters.formatDigits(target, appLanguage.value)
        } else {
            ""
        }
        updateState {
            it.copy(
                draft = ReminderDraft(
                    id = UUID.randomUUID(),
                    editing = false,
                    title = title,
                    threshold = threshold,
                    date = nextDate,
                    mileage = nextKm,
                    repeatEnabled = true,
                    repeatMonths = months ?: 6,
                    repeatKm = intervalKm ?: 5_000L,
                ),
                showValidation = false,
                message = null,
                actionId = null,
                lastCompletedForRecurring = null,
            )
        }
    }

    fun prepareRecurringNext(completed: ReminderEntity) {
        if (state.value.writing) return
        val nextDraft = if (completed.dueOn != null) {
            val baseDate = completed.dueOn.takeIf { JalaliDates.parseGregorian(it) != null } ?: todayDate().toString()
            val nextDate = AppCalendar.addMonths(baseDate, 6, calendarSystem.value)
                ?.let { AppCalendar.formatDateInput(it, calendarSystem.value, appLanguage.value) }.orEmpty()
            ReminderDraft(
                id = UUID.randomUUID(),
                editing = false,
                title = completed.title,
                threshold = ReminderThreshold.Date,
                date = nextDate,
            )
        } else {
            val baseKm = state.value.list?.mileage ?: completed.dueKilometers ?: 0L
            val nextKm = if (baseKm > Long.MAX_VALUE - 5_000L) Long.MAX_VALUE else baseKm + 5_000L
            ReminderDraft(
                id = UUID.randomUUID(),
                editing = false,
                title = completed.title,
                threshold = ReminderThreshold.Mileage,
                mileage = AppFormatters.formatDigits(nextKm, appLanguage.value),
            )
        }
        updateState {
            it.copy(
                draft = nextDraft,
                showValidation = false,
                message = null,
                actionId = null,
                lastCompletedForRecurring = null,
            )
        }
    }

    fun dismissRecurringPrompt() {
        updateState { it.copy(lastCompletedForRecurring = null) }
    }

    fun save() {
        val current = state.value
        val vehicle = current.vehicle ?: return
        if (current.writing) return
        val input = current.draft.input(calendarSystem.value)
        if (input == null) {
            updateState { it.copy(showValidation = true, message = null, actionId = null) }
            return
        }
        if (current.draft.editing) {
            write(ReminderMessage.Updated) { repository.update(vehicle.id, current.draft.id, input) }
        } else {
            write(ReminderMessage.Created) { repository.create(vehicle.id, current.draft.id, input) }
        }
    }

    fun finish(id: UUID, complete: Boolean) {
        val current = state.value
        val vehicle = current.vehicle ?: return
        val target = current.list?.rows?.firstOrNull { it.id == id.toString() }
        val autoRepeats = target != null && (target.repeatIntervalMonths != null || target.repeatIntervalKm != null)
        write(
            success = if (complete) ReminderMessage.Completed else ReminderMessage.Canceled,
            actionId = id,
            completedTarget = target.takeIf { complete && !autoRepeats },
        ) {
            if (complete) repository.complete(vehicle.id, id) else repository.cancel(vehicle.id, id)
        }
    }

    private fun write(
        success: ReminderMessage,
        actionId: UUID? = null,
        completedTarget: ReminderEntity? = null,
        operation: suspend () -> ReminderWriteResult,
    ) {
        if (state.value.writing) return
        updateState { it.copy(writing = true, message = null, actionId = actionId) }
        viewModelScope.launch {
            val result = try {
                operation()
            } catch (_: IllegalStateException) {
                ReminderWriteResult.StorageFailure
            }
            updateState {
                val saved = result == ReminderWriteResult.Saved
                val resetDraft = saved && (success == ReminderMessage.Created || success == ReminderMessage.Updated)
                val cancelActiveEdit = saved && actionId != null && it.draft.editing && it.draft.id == actionId
                it.copy(
                    writing = false,
                    message = when (result) {
                        ReminderWriteResult.Saved -> success
                        ReminderWriteResult.NoActiveReminder -> ReminderMessage.NoActiveReminder
                        else -> ReminderMessage.Failed
                    },
                    draft = if (resetDraft || cancelActiveEdit) ReminderDraft() else it.draft,
                    showValidation = it.showValidation && !(resetDraft || cancelActiveEdit),
                    lastCompletedForRecurring = if (saved && completedTarget != null) {
                        completedTarget
                    } else if (saved) {
                        null
                    } else {
                        it.lastCompletedForRecurring
                    },
                )
            }
        }
    }

    private inline fun updateState(transform: (RemindersUiState) -> RemindersUiState) {
        var nextState: RemindersUiState? = null
        mutableState.update { current ->
            transform(current).also { nextState = it }
        }
        nextState?.let(::persistState)
    }

    private fun persistState(state: RemindersUiState) {
        val handle = savedStateHandle ?: return
        val vehicle = state.vehicle
        handle[KEY_VEHICLE_PRESENT] = vehicle != null
        handle[KEY_VEHICLE_ID] = vehicle?.id
        handle[KEY_VEHICLE_KIND] = vehicle?.kind
        handle[KEY_VEHICLE_LABEL] = vehicle?.displayLabel
        handle[KEY_VEHICLE_CATALOG] = vehicle?.catalogKey
        handle[KEY_VEHICLE_YEAR] = vehicle?.productionYear
        handle[KEY_VEHICLE_CALENDAR] = vehicle?.productionYearCalendar
        handle[KEY_DRAFT_ID] = state.draft.id.toString()
        handle[KEY_DRAFT_EDITING] = state.draft.editing
        handle[KEY_DRAFT_TITLE] = state.draft.title
        handle[KEY_DRAFT_THRESHOLD] = state.draft.threshold.name
        handle[KEY_DRAFT_DATE] = state.draft.date
        handle[KEY_DRAFT_MILEAGE] = state.draft.mileage
        handle[KEY_DRAFT_REPEAT_ENABLED] = state.draft.repeatEnabled
        handle[KEY_DRAFT_REPEAT_MONTHS] = state.draft.repeatMonths
        handle[KEY_DRAFT_REPEAT_KM] = state.draft.repeatKm
        handle[KEY_SHOW_VALIDATION] = state.showValidation
    }

    companion object {
        private const val KEY_VEHICLE_PRESENT = "reminders_vm_vehicle_present"
        private const val KEY_VEHICLE_ID = "reminders_vm_vehicle_id"
        private const val KEY_VEHICLE_KIND = "reminders_vm_vehicle_kind"
        private const val KEY_VEHICLE_LABEL = "reminders_vm_vehicle_label"
        private const val KEY_VEHICLE_CATALOG = "reminders_vm_vehicle_catalog"
        private const val KEY_VEHICLE_YEAR = "reminders_vm_vehicle_year"
        private const val KEY_VEHICLE_CALENDAR = "reminders_vm_vehicle_calendar"
        private const val KEY_DRAFT_ID = "reminders_vm_draft_id"
        private const val KEY_DRAFT_EDITING = "reminders_vm_draft_editing"
        private const val KEY_DRAFT_TITLE = "reminders_vm_draft_title"
        private const val KEY_DRAFT_THRESHOLD = "reminders_vm_draft_threshold"
        private const val KEY_DRAFT_DATE = "reminders_vm_draft_date"
        private const val KEY_DRAFT_MILEAGE = "reminders_vm_draft_mileage"
        private const val KEY_DRAFT_REPEAT_ENABLED = "reminders_vm_draft_repeat_enabled"
        private const val KEY_DRAFT_REPEAT_MONTHS = "reminders_vm_draft_repeat_months"
        private const val KEY_DRAFT_REPEAT_KM = "reminders_vm_draft_repeat_km"
        private const val KEY_SHOW_VALIDATION = "reminders_vm_show_validation"

        private fun restoreInitialState(handle: SavedStateHandle?): RemindersUiState {
            if (handle == null) return RemindersUiState()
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
                    )
                } else null
            } else null
            val draftId = handle.get<String>(KEY_DRAFT_ID)?.let { raw ->
                runCatching { UUID.fromString(raw) }.getOrNull()
            } ?: UUID.randomUUID()
            val threshold = handle.get<String>(KEY_DRAFT_THRESHOLD)?.let { raw ->
                ReminderThreshold.entries.firstOrNull { it.name == raw }
            } ?: ReminderThreshold.Date
            val draft = ReminderDraft(
                id = draftId,
                editing = handle.get<Boolean>(KEY_DRAFT_EDITING) == true,
                title = handle.get<String>(KEY_DRAFT_TITLE).orEmpty(),
                threshold = threshold,
                date = handle.get<String>(KEY_DRAFT_DATE).orEmpty(),
                mileage = handle.get<String>(KEY_DRAFT_MILEAGE).orEmpty(),
                repeatEnabled = handle.get<Boolean>(KEY_DRAFT_REPEAT_ENABLED) == true,
                repeatMonths = handle.get<Int>(KEY_DRAFT_REPEAT_MONTHS) ?: 6,
                repeatKm = handle.get<Long>(KEY_DRAFT_REPEAT_KM) ?: 5_000L,
            )
            val showValidation = handle.get<Boolean>(KEY_SHOW_VALIDATION) == true
            return RemindersUiState(vehicle = vehicle, draft = draft, showValidation = showValidation)
        }
    }
}
