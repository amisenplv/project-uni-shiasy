package org.unishiasy.vehiclelog.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.unishiasy.vehiclelog.data.local.ActiveReminderContext
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleDatabase
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem

enum class ReminderWriteResult {
    Saved,
    InvalidInput,
    NoActiveReminder,
    ConstraintViolation,
    StorageFailure,
}

class ReminderRepository internal constructor(
    database: VehicleDatabase,
    private val ledgerRepository: LedgerRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val onDateCreated: () -> Unit = {},
    private val finishWithCleanup: suspend (UUID, suspend () -> Int) -> Int = { _, finish -> finish() },
    private val updateWithCleanup: suspend (UUID, suspend () -> Int) -> Int = { _, update -> update() },
    private val calendarProvider: () -> CalendarSystem = { CalendarSystem.JALALI },
) {
    private val dao = database.reminderDao()

    fun observeForVehicle(vehicleId: String): Flow<List<ReminderEntity>> = dao.observeForVehicle(vehicleId)

    internal suspend fun activeDateReminders(): List<ReminderEntity> = dao.activeDateReminders()

    internal suspend fun activeRemindersWithContext(): List<ActiveReminderContext> = dao.activeRemindersWithContext()

    // Recollect on resume or a Tehran date change to refresh date-only due status.
    fun observeDue(vehicleId: String): Flow<List<ReminderEntity>> =
        combine(observeForVehicle(vehicleId), ledgerRepository.observeCurrentMileage(vehicleId)) { reminders, mileage ->
            val today = JalaliDates.captureDefaultDate(clock)
            reminders.filter { it.isDue(today, mileage) }
        }

    suspend fun create(vehicleId: String, id: UUID, input: ReminderInput): ReminderWriteResult {
        if (!input.isValid()) return ReminderWriteResult.InvalidInput
        val result = write {
            dao.insert(
                ReminderEntity(
                    id = id.toString(),
                    vehicleId = vehicleId,
                    title = input.title.trim(),
                    dueOn = input.dueOn,
                    dueKilometers = input.dueKilometers,
                    state = ReminderState.Active.key,
                    repeatIntervalMonths = input.repeatIntervalMonths,
                    repeatIntervalKm = input.repeatIntervalKm,
                ),
            )
            ReminderWriteResult.Saved
        }
        if (result == ReminderWriteResult.Saved) onDateCreated()
        return result
    }

    suspend fun update(vehicleId: String, id: UUID, input: ReminderInput): ReminderWriteResult {
        if (!input.isValid()) return ReminderWriteResult.InvalidInput
        val result = write {
            val changed = updateWithCleanup(id) {
                dao.updateActive(
                    vehicleId = vehicleId,
                    id = id.toString(),
                    title = input.title.trim(),
                    dueOn = input.dueOn,
                    dueKilometers = input.dueKilometers,
                    repeatIntervalMonths = input.repeatIntervalMonths,
                    repeatIntervalKm = input.repeatIntervalKm,
                )
            }
            if (changed == 1) ReminderWriteResult.Saved
            else ReminderWriteResult.NoActiveReminder
        }
        if (result == ReminderWriteResult.Saved) onDateCreated()
        return result
    }

    suspend fun complete(vehicleId: String, id: UUID): ReminderWriteResult {
        val existing = dao.findById(vehicleId, id.toString())
        val result = finish(vehicleId, id, ReminderState.Completed)
        if (result == ReminderWriteResult.Saved && existing != null &&
            (existing.repeatIntervalMonths != null || existing.repeatIntervalKm != null)
        ) {
            val today = JalaliDates.captureDefaultDate(clock)
            val nextDueOn = existing.repeatIntervalMonths?.takeIf { it > 0 }?.let { months ->
                AppCalendar.addMonths(today.toString(), months, calendarProvider())
                    ?: today.plusMonths(months.toLong()).toString()
            }
            val currentMileage = if (existing.repeatIntervalKm != null) {
                ledgerRepository.observeCurrentMileage(vehicleId).first()
            } else {
                null
            }
            val nextDueKm = existing.repeatIntervalKm?.takeIf { it > 0L }?.let { intervalKm ->
                (currentMileage ?: existing.dueKilometers ?: 0L) + intervalKm
            }
            if (nextDueOn != null || nextDueKm != null) {
                val nextInput = ReminderInput(
                    title = existing.title,
                    dueOn = nextDueOn,
                    dueKilometers = nextDueKm,
                    repeatIntervalMonths = existing.repeatIntervalMonths,
                    repeatIntervalKm = existing.repeatIntervalKm,
                )
                if (nextInput.isValid()) {
                    create(vehicleId, UUID.randomUUID(), nextInput)
                }
            }
        }
        return result
    }

    suspend fun cancel(vehicleId: String, id: UUID): ReminderWriteResult =
        finish(vehicleId, id, ReminderState.Canceled)

    private suspend fun finish(vehicleId: String, id: UUID, state: ReminderState): ReminderWriteResult = write {
        val changed = finishWithCleanup(id) { dao.finish(vehicleId, id.toString(), state.key) }
        if (changed == 1) ReminderWriteResult.Saved
        else ReminderWriteResult.NoActiveReminder
    }

    private suspend fun write(operation: suspend () -> ReminderWriteResult): ReminderWriteResult = try {
        operation()
    } catch (_: SQLiteConstraintException) {
        ReminderWriteResult.ConstraintViolation
    } catch (_: SQLiteException) {
        ReminderWriteResult.StorageFailure
    }
}
