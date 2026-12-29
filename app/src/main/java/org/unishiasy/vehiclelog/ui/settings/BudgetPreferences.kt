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
    private val _budgetsByVehicle = MutableStateFlow(readAll(KEY_PREFIX))
    val budgetsByVehicle: StateFlow<Map<String, Long>> = _budgetsByVehicle.asStateFlow()

    private val _incomeGoalsByVehicle = MutableStateFlow(readAll(INCOME_GOAL_KEY_PREFIX))
    val incomeGoalsByVehicle: StateFlow<Map<String, Long>> = _incomeGoalsByVehicle.asStateFlow()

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

    fun incomeGoalRialsFor(vehicleId: String): Long? = _incomeGoalsByVehicle.value[vehicleId]

    fun setIncomeGoalRials(vehicleId: String, rials: Long?) {
        val key = incomeGoalKeyFor(vehicleId)
        if (rials == null || rials <= 0L) {
            prefs.edit { remove(key) }
            _incomeGoalsByVehicle.value = _incomeGoalsByVehicle.value - vehicleId
        } else {
            prefs.edit { putLong(key, rials) }
            _incomeGoalsByVehicle.value = _incomeGoalsByVehicle.value + (vehicleId to rials)
        }
    }

    fun clearIncomeGoal(vehicleId: String) {
        setIncomeGoalRials(vehicleId, null)
    }

    fun clearAll() {
        prefs.edit { clear() }
        _budgetsByVehicle.value = emptyMap()
        _incomeGoalsByVehicle.value = emptyMap()
    }

    private fun readAll(prefix: String): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        for ((k, v) in prefs.all) {
            if (k.startsWith(prefix) && v is Long && v > 0L) {
                val id = k.removePrefix(prefix)
                if (id.isNotBlank()) result[id] = v
            }
        }
        return result
    }

    companion object {
        const val PREFS_NAME = "vehicle_log_budget"
        private const val KEY_PREFIX = "monthly_budget_rials:"
        private const val INCOME_GOAL_KEY_PREFIX = "monthly_income_goal_rials:"
        private fun keyFor(vehicleId: String): String = "$KEY_PREFIX$vehicleId"
        private fun incomeGoalKeyFor(vehicleId: String): String = "$INCOME_GOAL_KEY_PREFIX$vehicleId"
    }
}
