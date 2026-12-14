package org.unishiasy.vehiclelog.ui.settings

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.data.backup.BackupCapacityWarning
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.backup.BackupRepository

internal enum class BackupAction { Export, RescueExport, Restore }

internal data class BackupSettingsState(
    val open: Boolean = false,
    val action: BackupAction? = null,
    val working: Boolean = false,
    val outcome: BackupOutcome? = null,
    val capacityWarning: BackupCapacityWarning? = null,
)

internal class BackupSettingsViewModel(
    private val repository: BackupRepository,
    private val resolver: ContentResolver,
    private val savedStateHandle: SavedStateHandle? = null,
    private val onExportRecorded: () -> Unit = {},
) : ViewModel() {
    private val mutableState = MutableStateFlow(restoreInitialState(savedStateHandle))
    val state = mutableState.asStateFlow()

    fun open() {
        setState(BackupSettingsState(open = true))
        viewModelScope.launch {
            runCatching { repository.estimateCapacityWarning() }.getOrNull()?.let { warning ->
                mutableState.value = mutableState.value.copy(capacityWarning = warning)
            }
        }
    }

    fun back() {
        if (state.value.action == null) setState(BackupSettingsState())
    }

    fun startPicker(action: BackupAction): Boolean {
        if (!state.value.open || state.value.action != null) return false
        setState(state.value.copy(open = true, action = action, outcome = null))
        return true
    }

    fun startRestore(launch: () -> Unit) {
        if (!state.value.open || state.value.action != null) return
        viewModelScope.launch {
            if (!repository.isEmpty()) {
                finish(BackupOutcome.LedgerPopulated)
                return@launch
            }
            if (!startPicker(BackupAction.Restore)) return@launch
            try {
                launch()
            } catch (_: ActivityNotFoundException) {
                pickerUnavailable(BackupAction.Restore)
            } catch (_: SecurityException) {
                pickerUnavailable(BackupAction.Restore)
            }
        }
    }

    fun pickerUnavailable(action: BackupAction) {
        if (state.value.action == action && !state.value.working) finish(BackupOutcome.FileUnavailable)
    }

    fun selected(action: BackupAction, uri: Uri?) {
        if (state.value.action != action || state.value.working) return
        if (uri == null) {
            finish(BackupOutcome.Canceled)
            return
        }
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            finish(BackupOutcome.FileUnavailable)
            return
        }
        setState(state.value.copy(working = true))
        viewModelScope.launch {
            val outcome = when (action) {
                BackupAction.Export -> repository.export { resolver.openOutputStream(uri, "wt") }
                BackupAction.RescueExport -> repository.exportRescue { resolver.openOutputStream(uri, "wt") }
                BackupAction.Restore -> repository.restore { resolver.openInputStream(uri) }
            }
            if (outcome == BackupOutcome.Exported) {
                onExportRecorded()
            }
            finish(outcome)
        }
    }

    fun suggestedExportFilename(
        now: Instant = Instant.now(),
        suffix: String = UUID.randomUUID().toString().take(4),
        rescue: Boolean = false,
    ): String {
        val stamp = filenameFormatter.format(now.atZone(tehranZone))
        val safeSuffix = suffix.lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' }.ifEmpty { "0000" }
        return if (rescue) {
            "farmoon-rescue-$stamp-$safeSuffix.farmoon.gz"
        } else {
            "farmoon-backup-$stamp-$safeSuffix.json"
        }
    }

    private fun finish(outcome: BackupOutcome) {
        setState(BackupSettingsState(open = true, outcome = outcome, capacityWarning = state.value.capacityWarning))
    }

    private fun setState(next: BackupSettingsState) {
        mutableState.value = next
        savedStateHandle?.let { handle ->
            handle[KEY_OPEN] = next.open
            handle[KEY_ACTION] = next.action?.name
            handle[KEY_WORKING] = next.working
        }
    }

    companion object {
        private const val KEY_OPEN = "backup_vm_open"
        private const val KEY_ACTION = "backup_vm_action"
        private const val KEY_WORKING = "backup_vm_working"
        private val tehranZone: ZoneId = ZoneId.of("Asia/Tehran")
        private val filenameFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)

        private fun restoreInitialState(handle: SavedStateHandle?): BackupSettingsState {
            if (handle == null) return BackupSettingsState()
            val open = handle.get<Boolean>(KEY_OPEN) == true
            val wasWorking = handle.get<Boolean>(KEY_WORKING) == true
            if (wasWorking) {
                handle[KEY_WORKING] = false
                handle[KEY_ACTION] = null
                return BackupSettingsState(open = open, outcome = BackupOutcome.StorageFailure)
            }
            val action = handle.get<String>(KEY_ACTION)?.let { name ->
                BackupAction.entries.firstOrNull { it.name == name }
            }
            return BackupSettingsState(open = open, action = action)
        }
    }
}
