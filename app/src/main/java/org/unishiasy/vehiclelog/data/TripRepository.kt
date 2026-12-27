package org.unishiasy.vehiclelog.data

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase

val TRIP_PURPOSE_KEYS: List<String> = listOf("work", "personal", "intercity")

class TripRepository internal constructor(
    private val database: VehicleDatabase,
) {
    private val dao = database.tripDao()

    fun observeForVehicle(vehicleId: String): Flow<List<TripEntity>> = dao.observeForVehicle(vehicleId)

    suspend fun upsert(trip: TripEntity): Boolean = try {
        dao.upsert(trip)
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SQLiteException) {
        false
    } catch (_: IllegalStateException) {
        false
    }

    suspend fun delete(id: String): Boolean = try {
        dao.deleteById(id) > 0
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SQLiteException) {
        false
    } catch (_: IllegalStateException) {
        false
    }
}
