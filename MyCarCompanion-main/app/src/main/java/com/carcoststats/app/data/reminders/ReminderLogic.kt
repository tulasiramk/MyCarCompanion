package com.carcoststats.app.data.reminders

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType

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

/**
 * Orders reminders by urgency: overdue first, then due today, tomorrow, this week, near-odometer,
 * and finally everything else. Within a stage, the earliest due date comes first, then the fewest
 * kilometres left. Reminders with no date and no odometer target go last. Km-only reminders no
 * longer jump to the top just because their date is blank.
 */
fun sortRemindersByUrgency(
    reminders: List<ReminderItem>,
    currentOdoKm: Int,
    today: LocalDate = LocalDate.now()
): List<ReminderItem> = reminders.sortedWith(
    compareByDescending<ReminderItem> { reminderStage(it.dueDate, it.dueOdometerKm, currentOdoKm, today).ordinal }
        .thenBy { r ->
            if (r.dueDate.isBlank() || runCatching { LocalDate.parse(r.dueDate) }.isFailure) "9999-12-31" else r.dueDate
        }
        .thenBy { r -> if (r.dueOdometerKm > 0) r.dueOdometerKm - currentOdoKm else Int.MAX_VALUE }
        .thenBy { it.title.lowercase() }
        .thenByDescending { it.id }
)

fun expenseCategoryFor(type: ReminderType): ExpenseCategory = when (type) {
    ReminderType.SERVICE -> ExpenseCategory.SERVICE
    ReminderType.INSURANCE -> ExpenseCategory.INSURANCE
    ReminderType.TYRES, ReminderType.BATTERY -> ExpenseCategory.MAINTENANCE
    ReminderType.PUC, ReminderType.OTHER -> ExpenseCategory.OTHER
    ReminderType.CHALLAN -> ExpenseCategory.OTHER
}

/** Next due date / odometer after a repeating reminder is marked done. Returns null when it does not repeat. */
fun nextDueAfterDone(item: ReminderItem, doneDate: String, doneOdoKm: Int): Pair<String, Int>? {
    if (item.repeatEveryKm <= 0 && item.repeatEveryMonths <= 0) return null
    val newDate = if (item.repeatEveryMonths > 0) {
        runCatching { LocalDate.parse(doneDate).plusMonths(item.repeatEveryMonths.toLong()).toString() }.getOrDefault("")
    } else ""
    // With no odometer reading, step on from the previous target so a km-only reminder never ends up with
    // neither a date nor an odometer target (which would silently stop it from ever firing).
    val base = if (doneOdoKm > 0) doneOdoKm else item.dueOdometerKm
    val newOdo = if (item.repeatEveryKm > 0 && base > 0) base + item.repeatEveryKm else 0
    return newDate to newOdo
}

/** A reminder that needs attention soon, paired with how urgent it is. */
data class UpcomingReminder(val item: ReminderItem, val stage: ReminderStage)

/**
 * Reminders that are overdue or due soon (date within a week, or odometer within 500 km),
 * most urgent first, then earliest due date. Used by the dashboard "Coming up" card.
 */
fun upcomingReminders(
    reminders: List<ReminderItem>,
    currentOdoKm: Int,
    today: LocalDate = LocalDate.now(),
    limit: Int = 3
): List<UpcomingReminder> =
    reminders
        .map { UpcomingReminder(it, reminderStage(it.dueDate, it.dueOdometerKm, currentOdoKm, today)) }
        .filter { it.stage != ReminderStage.NONE }
        .sortedWith(
            compareByDescending<UpcomingReminder> { it.stage.ordinal }
                .thenBy { it.item.dueDate.ifBlank { "9999-12-31" } }
        )
        .take(limit)

fun reminderStageLabel(stage: ReminderStage): String = when (stage) {
    ReminderStage.OVERDUE -> "Overdue"
    ReminderStage.TODAY -> "Due today"
    ReminderStage.TOMORROW -> "Due tomorrow"
    ReminderStage.WEEK -> "Due this week"
    ReminderStage.ODO_SOON -> "Due within 500 km"
    ReminderStage.NONE -> ""
}

/**
 * Computes the new due date when snoozing a reminder by [daysToAdd].
 * If the existing due date is in the future relative to [today], extends from that date;
 * if overdue or blank, snoozes from [today].
 */
fun snoozedDueDate(currentDueDate: String, daysToAdd: Long, today: LocalDate = LocalDate.now()): String {
    val base = runCatching {
        if (currentDueDate.isBlank()) today
        else {
            val parsed = LocalDate.parse(currentDueDate)
            if (parsed.isAfter(today)) parsed else today
        }
    }.getOrDefault(today)
    return base.plusDays(daysToAdd.coerceAtLeast(1L)).toString()
}

/** Returns a copy of [item] snoozed by [daysToAdd] days. */
fun snoozeReminder(item: ReminderItem, daysToAdd: Long, today: LocalDate = LocalDate.now()): ReminderItem =
    item.copy(dueDate = snoozedDueDate(item.dueDate, daysToAdd, today))
