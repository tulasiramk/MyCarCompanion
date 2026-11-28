package com.carcoststats.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ReminderStage { NONE, ODO_SOON, WEEK, TOMORROW, TODAY, OVERDUE }

/** Most urgent stage across the date and odometer targets of a reminder. */
fun reminderStage(dueDate: String, dueOdometerKm: Int, currentOdoKm: Int, today: LocalDate = LocalDate.now()): ReminderStage {
    val daysLeft = runCatching {
        if (dueDate.isBlank()) null else ChronoUnit.DAYS.between(today, LocalDate.parse(dueDate))
    }.getOrNull()
    val odoLeft = if (dueOdometerKm > 0) dueOdometerKm - currentOdoKm else null

    val dateStage = when {
        daysLeft == null -> ReminderStage.NONE
        daysLeft < 0 -> ReminderStage.OVERDUE
        daysLeft == 0L -> ReminderStage.TODAY
        daysLeft == 1L -> ReminderStage.TOMORROW
        daysLeft <= 7L -> ReminderStage.WEEK
        else -> ReminderStage.NONE
    }
    val odoStage = when {
        odoLeft == null -> ReminderStage.NONE
        odoLeft <= 0 -> ReminderStage.OVERDUE
        odoLeft <= 500 -> ReminderStage.ODO_SOON
        else -> ReminderStage.NONE
    }
    return if (dateStage.ordinal >= odoStage.ordinal) dateStage else odoStage
}

fun expenseCategoryFor(type: ReminderType): ExpenseCategory = when (type) {
    ReminderType.SERVICE -> ExpenseCategory.SERVICE
    ReminderType.INSURANCE -> ExpenseCategory.INSURANCE
    ReminderType.TYRES -> ExpenseCategory.MAINTENANCE
    ReminderType.PUC, ReminderType.OTHER -> ExpenseCategory.OTHER
}

/** Next due date / odometer after a repeating reminder is marked done. Returns null when it does not repeat. */
fun nextDueAfterDone(item: ReminderItem, doneDate: String, doneOdoKm: Int): Pair<String, Int>? {
    if (item.repeatEveryKm <= 0 && item.repeatEveryMonths <= 0) return null
    val newDate = if (item.repeatEveryMonths > 0) {
        runCatching { LocalDate.parse(doneDate).plusMonths(item.repeatEveryMonths.toLong()).toString() }.getOrDefault("")
    } else ""
    val newOdo = if (item.repeatEveryKm > 0 && doneOdoKm > 0) doneOdoKm + item.repeatEveryKm else 0
    return newDate to newOdo
}
