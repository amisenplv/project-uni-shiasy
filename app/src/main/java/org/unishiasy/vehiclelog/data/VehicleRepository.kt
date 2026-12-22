package org.unishiasy.vehiclelog.data

import android.database.sqlite.SQLiteException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.data.local.VehicleDao
import org.unishiasy.vehiclelog.data.local.VehicleEntity

sealed interface VehicleSaveResult {
    data class Created(val id: String) : VehicleSaveResult
    data class Updated(val id: String) : VehicleSaveResult
    data class Deleted(val id: String) : VehicleSaveResult
    data class InvalidInput(val reason: VehicleInputError) : VehicleSaveResult
    data object NotFound : VehicleSaveResult
    data object StorageFailure : VehicleSaveResult
}

internal data class VehicleDeletionData(
    val deleted: Boolean,
    val photoUri: String? = null,
    val reminderIds: List<String> = emptyList(),
)

class VehicleRepository internal constructor(
    private val dao: VehicleDao,
    private val onManagedPhotoObsolete: (String) -> Unit = {},
    private val deleteTransaction: (suspend (String) -> VehicleDeletionData)? = null,
    private val onVehicleRemindersDeleted: suspend (List<String>) -> Unit = {},
) {
    fun observeAll(): Flow<List<VehicleEntity>> = dao.observeAll()

    suspend fun findById(id: String): VehicleEntity? = dao.findById(id)

    suspend fun create(input: VehicleInput): VehicleSaveResult =
        save(UUID.randomUUID().toString(), input) { vehicle ->
            dao.insert(vehicle)
            VehicleSaveResult.Created(vehicle.id)
        }

    suspend fun update(id: String, input: VehicleInput): VehicleSaveResult =
        save(id, input) { vehicle ->
            val previousPhoto = dao.findById(id)?.photoUri
            if (dao.update(vehicle) == 0) {
                VehicleSaveResult.NotFound
            } else {
                if (previousPhoto != null &&
                    previousPhoto != vehicle.photoUri &&
                    VehiclePhotoStorage.isManagedPhotoUri(previousPhoto)
                ) {
                    withContext(Dispatchers.IO) { onManagedPhotoObsolete(previousPhoto) }
                }
                VehicleSaveResult.Updated(vehicle.id)
            }
        }

    suspend fun delete(id: String): VehicleSaveResult {
        val tx = deleteTransaction ?: return VehicleSaveResult.StorageFailure
        val deletion = try {
            tx(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            return VehicleSaveResult.StorageFailure
        } catch (_: IllegalStateException) {
            return VehicleSaveResult.StorageFailure
        }
        if (!deletion.deleted) return VehicleSaveResult.NotFound
        if (deletion.reminderIds.isNotEmpty()) {
            runCatching { onVehicleRemindersDeleted(deletion.reminderIds) }
        }
        deletion.photoUri?.takeIf { VehiclePhotoStorage.isManagedPhotoUri(it) }?.let { uri ->
            withContext(Dispatchers.IO) { onManagedPhotoObsolete(uri) }
        }
        return VehicleSaveResult.Deleted(id)
    }

    private suspend fun save(
        id: String,
        input: VehicleInput,
        write: suspend (VehicleEntity) -> VehicleSaveResult,
    ): VehicleSaveResult = when (val validation = validateVehicleInput(id, input)) {
        is VehicleInputValidation.Invalid -> VehicleSaveResult.InvalidInput(validation.reason)
        is VehicleInputValidation.Valid -> try {
            write(validation.vehicle)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SQLiteException) {
            VehicleSaveResult.StorageFailure
        } catch (_: IllegalStateException) {
            VehicleSaveResult.StorageFailure
        }
    }
}
