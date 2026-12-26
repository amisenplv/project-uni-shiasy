package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Per-vehicle monthly expense cap stored locally in legacy integer rials.
 * Zero DB schema impact and stays strictly on-device.
 */
class BudgetPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _budgetsByVehicle = MutableStateFlow(readAll())
    val budgetsByVehicle: StateFlow<Map<String, Long>> = _budgetsByVehicle.asStateFlow()

    fun budgetRialsFor(vehicleId: String): Long? = _budgetsByVehicle.value[vehicleId]

    fun setBudgetRials(vehicleId: String, rials: Long?) {
        val key = keyFor(vehicleId)
        if (rials == null || rials <= 0L) {
            prefs.edit { remove(key) }
            _budgetsByVehicle.value = _budgetsByVehicle.value - vehicleId
        } else {
            prefs.edit { putLong(key, rials) }
            _budgetsByVehicle.value = _budgetsByVehicle.value + (vehicleId to rials)
        }
    }

    fun clearBudget(vehicleId: String) {
        setBudgetRials(vehicleId, null)
    }

    private fun readAll(): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        for ((k, v) in prefs.all) {
            if (k.startsWith(KEY_PREFIX) && v is Long && v > 0L) {
                val id = k.removePrefix(KEY_PREFIX)
                if (id.isNotBlank()) result[id] = v
            }
        }
        return result
    }

    companion object {
        const val PREFS_NAME = "vehicle_log_budget"
        private const val KEY_PREFIX = "monthly_budget_rials:"
        private fun keyFor(vehicleId: String): String = "$KEY_PREFIX$vehicleId"
    }
}
