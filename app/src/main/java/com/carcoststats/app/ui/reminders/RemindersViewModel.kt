package com.carcoststats.app.ui.reminders

import com.carcoststats.app.R
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.reminders.expenseCategoryFor
import com.carcoststats.app.data.reminders.nextDueAfterDone
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.launch

class RemindersViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

    fun addReminder(
        title: String,
        type: ReminderType,
        dueDate: String,
        dueOdometerKm: Int,
        notes: String,
        repeatEveryKm: Int = 0,
        repeatEveryMonths: Int = 0
    ) {
        viewModelScope.launch {
            repository.addReminder(
                ReminderItem(
                    title = title,
                    type = type,
                    dueDate = dueDate,
                    dueOdometerKm = dueOdometerKm,
                    notes = notes,
                    repeatEveryKm = repeatEveryKm,
                    repeatEveryMonths = repeatEveryMonths
                )
            )
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun updateReminder(item: ReminderItem) {
        viewModelScope.launch {
            repository.updateReminder(item)
            AppEventBus.afterDataChange(appContext)
        }
    }

    /**
     * Marks a reminder done: optionally logs the cost as an expense, then either schedules the next
     * due date/odometer (when the reminder repeats) or removes it.
     */
    fun completeReminder(item: ReminderItem, doneDate: String, doneOdometerKm: Int, cost: Double) {
        viewModelScope.launch {
            if (cost > 0.0) {
                repository.addExpenseLog(
                    ExpenseLog(
                        date = doneDate,
                        odometerKm = doneOdometerKm,
                        category = expenseCategoryFor(item.type),
                        title = item.title,
                        cost = cost
                    )
                )
            }
            val next = nextDueAfterDone(item, doneDate, doneOdometerKm)
            if (next != null) {
                repository.updateReminder(item.copy(dueDate = next.first, dueOdometerKm = next.second))
            } else {
                repository.deleteReminder(item.id)
            }
            AppEventBus.afterDataChange(appContext)
        }
    }

    // ---------------- Depreciation ----------------


    fun deleteReminder(id: Long) {
        val removed = repository.state.value.reminders.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteReminder(id)
            AppEventBus.afterDataChange(appContext)
            if (removed != null) {
                AppEventBus.emitUndo(
                    UndoEvent(R.string.undo_reminder_deleted) {
                        repository.addReminder(removed)
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

}
