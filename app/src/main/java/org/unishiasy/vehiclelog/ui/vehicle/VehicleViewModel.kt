package org.unishiasy.vehiclelog.ui.vehicle

import android.database.sqlite.SQLiteException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.data.VehicleInputError
import org.unishiasy.vehiclelog.data.VehicleRepository
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalog
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalogEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.ui.settings.AppLanguage

internal data class VehicleUiState(
    val vehicles: List<VehicleEntity>? = null,
    val listFailed: Boolean = false,
    val managingList: Boolean = false,
    val draft: VehicleDraft? = null,
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val pendingDeleteConfirmation: Boolean = false,
    val importingPhoto: Boolean = false,
    val photoError: Boolean = false,
    val saveResult: VehicleSaveResult? = null,
    val catalog: VehicleCatalog? = null,
)

internal data class VehicleDraft(
    val id: String? = null,
    val input: VehicleInput = VehicleInput(""),
    val autoFilledTankCapacity: String? = null,
)

internal class VehicleViewModel(
    private val repository: VehicleRepository,
    private val savedStateHandle: SavedStateHandle? = null,
    loadCatalog: suspend () -> VehicleCatalog? = { null },
    private val deleteManagedPhoto: (String) -> Unit = {},
    private val appLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.PERSIAN),
    private val onVehicleDeleted: (String) -> Unit = {},
    private val onVehicleCreatedWithOdometer: (suspend (vehicleId: String, kilometers: Long) -> Unit)? = null,
) : ViewModel() {
    private val mutableState = MutableStateFlow(restoreInitialState(savedStateHandle))
    val state = mutableState.asStateFlow()
    private val pendingDraftPhotos = mutableSetOf<String>().apply {
        savedStateHandle?.get<ArrayList<String>>(KEY_PENDING_PHOTOS)?.let(::addAll)
    }

    init {
        observeVehicles()
        viewModelScope.launch {
            val catalog = loadCatalog()?.takeUnless { it.isEmpty }
            updateState { it.copy(catalog = catalog) }
        }
    }

    fun retryList() {
        if (!mutableState.value.listFailed) return
        updateState { it.copy(listFailed = false) }
        observeVehicles()
    }

    private fun observeVehicles() {
        viewModelScope.launch {
            repository.observeAll()
                .catch { failure ->
                    when (failure) {
                        is CancellationException -> throw failure
                        is SQLiteException, is IllegalStateException ->
                            updateState { it.copy(listFailed = true) }
                        else -> throw failure
                    }
                }
                .collect { vehicles -> updateState { it.copy(vehicles = vehicles) } }
        }
    }

    fun openManagement() {
        updateState { it.copy(managingList = true, saveResult = null) }
    }

    fun closeManagement() {
        val current = mutableState.value
        if (current.saving || current.importingPhoto) return
        cleanupPendingDraftPhotos()
        updateState { it.copy(managingList = false, draft = null, photoError = false, saveResult = null) }
    }

    fun clearSaveResult() {
        updateState { if (it.draft == null) it.copy(saveResult = null) else it }
    }

    fun addVehicle() {
        val current = mutableState.value
        if (current.saving || current.importingPhoto) return
        cleanupPendingDraftPhotos()
        updateState { it.copy(draft = VehicleDraft(), photoError = false, saveResult = null) }
    }

    fun editVehicle(vehicle: VehicleEntity) {
        val current = mutableState.value
        if (current.saving || current.importingPhoto) return
        cleanupPendingDraftPhotos()
        val tankText = vehicle.tankCapacityMl?.let {
            java.math.BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString()
        }.orEmpty()
        val catalogTankText = vehicle.catalogKey?.let { key ->
            current.catalog?.byKey(key)?.tankCapacityLiters?.let {
                java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
            }
        }
        val input = VehicleInput(
            displayLabel = vehicle.displayLabel,
            catalogKey = vehicle.catalogKey,
            productionYear = vehicle.productionYear?.toLocaleYear(appLanguage.value),
            productionYearCalendar = vehicle.productionYearCalendar,
            photoUri = vehicle.photoUri,
            tankCapacityLiters = tankText,
            isBiFuel = vehicle.isBiFuel,
        )
        updateState {
            it.copy(
                draft = VehicleDraft(
                    id = vehicle.id,
                    input = input,
                    autoFilledTankCapacity = tankText.takeIf { it.isNotBlank() && (catalogTankText == null || it == catalogTankText) },
                ),
                photoError = false,
                saveResult = null,
            )
        }
    }

    fun changeInput(change: (VehicleInput) -> VehicleInput) {
        updateState { current ->
            val draft = current.draft
            if (draft == null || current.saving || current.importingPhoto) current
            else {
                val updatedInput = change(draft.input)
                val updatedAutoFill = if (updatedInput.tankCapacityLiters != draft.input.tankCapacityLiters) {
                    null
                } else {
                    draft.autoFilledTankCapacity
                }
                current.copy(
                    draft = draft.copy(input = updatedInput, autoFilledTankCapacity = updatedAutoFill),
                    saveResult = null,
                )
            }
        }
    }

    fun selectCatalogEntry(entry: VehicleCatalogEntry) {
        updateState { current ->
            val draft = current.draft
            if (draft == null || current.saving || current.importingPhoto || current.catalog == null) return@updateState current

            val currentTank = draft.input.tankCapacityLiters
            val shouldUpdateTank = currentTank.isBlank() ||
                (draft.autoFilledTankCapacity != null && currentTank == draft.autoFilledTankCapacity)
            val newCatalogTank = entry.tankCapacityLiters?.let {
                java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
            }.orEmpty()
            val tankText = if (shouldUpdateTank) newCatalogTank else currentTank
            val nextAutoFill = if (shouldUpdateTank) {
                newCatalogTank.takeIf { it.isNotBlank() }
            } else {
                draft.autoFilledTankCapacity
            }
            val input = draft.input.copy(
                displayLabel = entry.shortDisplayLabel,
                catalogKey = entry.key,
                tankCapacityLiters = tankText,
            )
            val result = current.saveResult.takeUnless {
                it == VehicleSaveResult.InvalidInput(VehicleInputError.BlankDisplayLabel)
            }
            current.copy(
                draft = draft.copy(input = input, autoFilledTankCapacity = nextAutoFill),
                saveResult = result,
            )
        }
    }

    fun importDraftPhoto(import: suspend () -> String?) {
        val current = mutableState.value
        val draftId = current.draft?.id
        if (current.draft == null || current.saving || current.importingPhoto) return
        updateState { it.copy(importingPhoto = true, photoError = false) }
        viewModelScope.launch {
            val imported = try {
                import()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            val latest = mutableState.value
            val stillSameDraft = latest.draft != null && latest.draft.id == draftId && !latest.saving
            if (imported == null) {
                updateState { it.copy(importingPhoto = false, photoError = stillSameDraft) }
                return@launch
            }
            if (!stillSameDraft) {
                if (org.unishiasy.vehiclelog.data.VehiclePhotoStorage.isManagedPhotoUri(imported)) {
                    deleteManagedPhoto(imported)
                }
                updateState { it.copy(importingPhoto = false) }
                return@launch
            }
            updateState { it.copy(importingPhoto = false, photoError = false) }
            setDraftPhoto(imported)
        }
    }

    fun setDraftPhoto(photoUri: String?) {
        val current = mutableState.value
        val draft = current.draft
        if (draft == null || current.saving || current.importingPhoto) {
            if (photoUri != null && org.unishiasy.vehiclelog.data.VehiclePhotoStorage.isManagedPhotoUri(photoUri)) {
                deleteManagedPhoto(photoUri)
            }
            return
        }
        val previous = draft.input.photoUri
        if (previous != null && previous != photoUri && pendingDraftPhotos.remove(previous)) {
            deleteManagedPhoto(previous)
        }
        if (photoUri != null && org.unishiasy.vehiclelog.data.VehiclePhotoStorage.isManagedPhotoUri(photoUri)) {
            pendingDraftPhotos.add(photoUri)
        }
        savedStateHandle?.set(KEY_PENDING_PHOTOS, ArrayList(pendingDraftPhotos))
        updateState { st ->
            val activeDraft = st.draft ?: return@updateState st
            st.copy(
                draft = activeDraft.copy(input = activeDraft.input.copy(photoUri = photoUri)),
                photoError = false,
                saveResult = null,
            )
        }
    }

    fun cancel() {
        val current = mutableState.value
        if (current.saving || current.deleting || current.importingPhoto) return
        cleanupPendingDraftPhotos()
        updateState { it.copy(draft = null, pendingDeleteConfirmation = false, photoError = false, saveResult = null) }
    }

    fun requestDeleteDraftVehicle() {
        val current = mutableState.value
        if (current.draft?.id == null || current.saving || current.deleting || current.importingPhoto) return
        updateState { it.copy(pendingDeleteConfirmation = true) }
    }

    fun cancelDeleteDraftVehicle() {
        if (mutableState.value.deleting) return
        updateState { it.copy(pendingDeleteConfirmation = false) }
    }

    fun confirmDeleteDraftVehicle() {
        val current = mutableState.value
        val vehicleId = current.draft?.id ?: return
        if (current.saving || current.deleting || current.importingPhoto) return
        updateState { it.copy(deleting = true, pendingDeleteConfirmation = false, saveResult = null) }
        viewModelScope.launch {
            val result = repository.delete(vehicleId)
            val deleted = result is VehicleSaveResult.Deleted
            if (deleted) {
                cleanupPendingDraftPhotos()
                onVehicleDeleted(vehicleId)
            }
            updateState {
                it.copy(
                    draft = if (deleted) null else it.draft,
                    deleting = false,
                    pendingDeleteConfirmation = false,
                    photoError = if (deleted) false else it.photoError,
                    saveResult = result,
                )
            }
        }
    }

    private fun cleanupPendingDraftPhotos(keepUri: String? = null) {
        val toDelete = pendingDraftPhotos.filter { it != keepUri }
        pendingDraftPhotos.clear()
        savedStateHandle?.set(KEY_PENDING_PHOTOS, ArrayList<String>())
        toDelete.forEach(deleteManagedPhoto)
    }

    fun save() {
        val current = mutableState.value
        val draft = current.draft ?: return
        if (current.saving || current.importingPhoto) return
        updateState { it.copy(saving = true, saveResult = null) }
        viewModelScope.launch {
            val result = if (draft.id == null) repository.create(draft.input)
            else repository.update(draft.id, draft.input)
            val saved = result is VehicleSaveResult.Created || result is VehicleSaveResult.Updated
            if (saved) {
                cleanupPendingDraftPhotos(keepUri = draft.input.photoUri)
                if (result is VehicleSaveResult.Created && onVehicleCreatedWithOdometer != null) {
                    val digits = draft.input.initialOdometerKm.trim()
                        .replace(",", "")
                        .replace("٬", "")
                        .replace(" ", "")
                        .map { ch ->
                            when (ch) {
                                in '۰'..'۹' -> '0' + (ch - '۰')
                                in '٠'..'٩' -> '0' + (ch - '٠')
                                else -> ch
                            }
                        }.joinToString("")
                    val km = digits.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toLongOrNull()
                    if (km != null && km >= 0L) {
                        runCatching { onVehicleCreatedWithOdometer(result.id, km) }
                    }
                }
            }
            updateState {
                it.copy(
                    draft = if (saved) null else draft,
                    saving = false,
                    photoError = if (saved) false else it.photoError,
                    saveResult = result,
                )
            }
        }
    }

    private inline fun updateState(transform: (VehicleUiState) -> VehicleUiState) {
        var nextState: VehicleUiState? = null
        mutableState.update { current ->
            transform(current).also { nextState = it }
        }
        nextState?.let(::persistState)
    }

    private fun persistState(state: VehicleUiState) {
        val handle = savedStateHandle ?: return
        handle[KEY_MANAGING] = state.managingList
        val draft = state.draft
        handle[KEY_DRAFT_PRESENT] = draft != null
        handle[KEY_DRAFT_ID] = draft?.id
        handle[KEY_DRAFT_LABEL] = draft?.input?.displayLabel
        handle[KEY_DRAFT_CATALOG_KEY] = draft?.input?.catalogKey
        handle[KEY_DRAFT_YEAR] = draft?.input?.productionYear
        handle[KEY_DRAFT_CALENDAR] = draft?.input?.productionYearCalendar
        handle[KEY_DRAFT_PHOTO] = draft?.input?.photoUri
        handle[KEY_DRAFT_CAPACITY] = draft?.input?.tankCapacityLiters
        handle[KEY_DRAFT_AUTO_FILLED_CAPACITY] = draft?.autoFilledTankCapacity
        handle[KEY_DRAFT_IS_BI_FUEL] = draft?.input?.isBiFuel
        handle[KEY_DRAFT_INITIAL_ODOMETER] = draft?.input?.initialOdometerKm
    }

    companion object {
        private const val KEY_MANAGING = "vehicle_vm_managing"
        private const val KEY_DRAFT_PRESENT = "vehicle_vm_draft_present"
        private const val KEY_DRAFT_ID = "vehicle_vm_draft_id"
        private const val KEY_DRAFT_LABEL = "vehicle_vm_draft_label"
        private const val KEY_DRAFT_CATALOG_KEY = "vehicle_vm_draft_catalog_key"
        private const val KEY_DRAFT_YEAR = "vehicle_vm_draft_year"
        private const val KEY_DRAFT_PHOTO = "vehicle_vm_draft_photo"
        private const val KEY_DRAFT_CAPACITY = "vehicle_vm_draft_capacity"
        private const val KEY_DRAFT_AUTO_FILLED_CAPACITY = "vehicle_vm_draft_auto_filled_capacity"
        private const val KEY_DRAFT_IS_BI_FUEL = "vehicle_vm_draft_is_bi_fuel"
        private const val KEY_DRAFT_INITIAL_ODOMETER = "vehicle_vm_draft_initial_odometer"
        private const val KEY_DRAFT_CALENDAR = "vehicle_vm_draft_calendar"
        private const val KEY_PENDING_PHOTOS = "vehicle_vm_pending_photos"

        private fun restoreInitialState(handle: SavedStateHandle?): VehicleUiState {
            if (handle == null) return VehicleUiState()
            val managing = handle.get<Boolean>(KEY_MANAGING) == true
            val draft = if (handle.get<Boolean>(KEY_DRAFT_PRESENT) == true) {
                VehicleDraft(
                    id = handle.get<String>(KEY_DRAFT_ID),
                    input = VehicleInput(
                        displayLabel = handle.get<String>(KEY_DRAFT_LABEL).orEmpty(),
                        catalogKey = handle.get<String>(KEY_DRAFT_CATALOG_KEY),
                        productionYear = handle.get<String>(KEY_DRAFT_YEAR),
                        productionYearCalendar = handle.get<String>(KEY_DRAFT_CALENDAR),
                        photoUri = handle.get<String>(KEY_DRAFT_PHOTO),
                        tankCapacityLiters = handle.get<String>(KEY_DRAFT_CAPACITY).orEmpty(),
                        isBiFuel = handle.get<Boolean>(KEY_DRAFT_IS_BI_FUEL) == true,
                        initialOdometerKm = handle.get<String>(KEY_DRAFT_INITIAL_ODOMETER).orEmpty(),
                    ),
                    autoFilledTankCapacity = handle.get<String>(KEY_DRAFT_AUTO_FILLED_CAPACITY),
                )
            } else null
            return VehicleUiState(managingList = managing, draft = draft)
        }
    }
}

internal fun Int.toLocaleYear(language: org.unishiasy.vehiclelog.ui.settings.AppLanguage): String {
    val padded = toString().padStart(4, '0')
    return when (language) {
        org.unishiasy.vehiclelog.ui.settings.AppLanguage.PERSIAN -> padded.map { '۰' + (it - '0') }.joinToString("")
        org.unishiasy.vehiclelog.ui.settings.AppLanguage.ENGLISH -> padded
    }
}

internal fun Int.toPersianYear(): String = toLocaleYear(org.unishiasy.vehiclelog.ui.settings.AppLanguage.PERSIAN)
