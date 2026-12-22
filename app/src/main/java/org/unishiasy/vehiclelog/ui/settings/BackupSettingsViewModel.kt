package org.unishiasy.vehiclelog.ui.settings

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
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
import org.unishiasy.vehiclelog.data.export.ShareExportHelper
import org.unishiasy.vehiclelog.data.openTruncatedOutputStream

internal enum class BackupAction { Export, RescueExport, ShareExport, ShareRescueExport, Restore, Wipe }

internal data class BackupSettingsState(
    val open: Boolean = false,
    val action: BackupAction? = null,
    val working: Boolean = false,
    val pendingWipeConfirmation: Boolean = false,
    val outcome: BackupOutcome? = null,
    val shareError: Boolean = false,
    val capacityWarning: BackupCapacityWarning? = null,
)

internal class BackupSettingsViewModel(
    private val repository: BackupRepository,
    private val resolver: ContentResolver,
    private val savedStateHandle: SavedStateHandle? = null,
    private val onExportRecorded: () -> Unit = {},
    private val onAfterWipe: () -> Unit = {},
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
                BackupAction.Export -> repository.export { resolver.openTruncatedOutputStream(uri) }
                BackupAction.RescueExport -> repository.exportRescue { resolver.openTruncatedOutputStream(uri) }
                BackupAction.Restore -> repository.restore { resolver.openInputStream(uri) }
                BackupAction.ShareExport, BackupAction.ShareRescueExport, BackupAction.Wipe -> return@launch
            }
            if (outcome == BackupOutcome.Exported) {
                onExportRecorded()
            }
            finish(outcome)
        }
    }

    /**
     * Exports a backup (or rescue gzip) to cacheDir/shared-exports/ and invokes [onReady]
     * to launch ACTION_SEND. Intentionally does NOT call [onExportRecorded] because Android
     * cannot confirm whether the target app saved or transmitted the shared file.
     */
    fun shareBackup(
        context: android.content.Context,
        rescue: Boolean,
        onReady: (File, String) -> Boolean,
    ) {
        if (!state.value.open || state.value.action != null) return
        val action = if (rescue) BackupAction.ShareRescueExport else BackupAction.ShareExport
        val mimeType = if (rescue) "application/gzip" else "application/json"
        val filename = suggestedExportFilename(rescue = rescue)
        setState(state.value.copy(open = true, action = action, working = true, outcome = null, shareError = false))
        viewModelScope.launch {
            val file = ShareExportHelper.createTempFile(context, filename)
            if (file == null) {
                finish(BackupOutcome.FileUnavailable)
                return@launch
            }
            val outcome = if (rescue) {
                repository.exportRescue { ShareExportHelper.openTempOutputStream(file) }
            } else {
                repository.export { ShareExportHelper.openTempOutputStream(file) }
            }
            if (outcome != BackupOutcome.Exported) {
                runCatching { file.delete() }
                finish(outcome)
                return@launch
            }
            val launched = onReady(file, mimeType)
            if (!launched) {
                runCatching { file.delete() }
                setState(
                    BackupSettingsState(
                        open = true,
                        shareError = true,
                        capacityWarning = state.value.capacityWarning,
                    ),
                )
            } else {
                setState(
                    BackupSettingsState(
                        open = true,
                        capacityWarning = state.value.capacityWarning,
                    ),
                )
            }
        }
    }

    fun requestWipeConfirmation() {
        if (!state.value.open || state.value.action != null) return
        mutableState.value = state.value.copy(pendingWipeConfirmation = true, outcome = null, shareError = false)
    }

    fun cancelWipeConfirmation() {
        if (state.value.working) return
        mutableState.value = state.value.copy(pendingWipeConfirmation = false)
    }

    fun confirmWipeAllLocalData() {
        if (!state.value.open || state.value.action != null) return
        setState(
            state.value.copy(
                action = BackupAction.Wipe,
                working = true,
                pendingWipeConfirmation = false,
                outcome = null,
                shareError = false,
            ),
        )
        viewModelScope.launch {
            val outcome = repository.wipeAllLocalData(onAfterDbWipe = onAfterWipe)
            setState(
                BackupSettingsState(
                    open = true,
                    outcome = outcome,
                    capacityWarning = BackupCapacityWarning(nearLimit = false, estimatedBytes = 0L, estimatedJsonValues = 0L),
                ),
            )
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
