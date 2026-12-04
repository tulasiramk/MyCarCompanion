package com.carcoststats.app.domain.costs

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Calendar maths for auto-counting EMIs. The first EMI due date fixes the due day for every month;
 * a day that a month does not have (e.g. the 31st in April) falls on that month's last day.
 * Pure and free of Android classes so it can be unit-tested.
 */
object EmiSchedule {

    /** Due date of the EMI with the given zero-based [index] (0 = the first EMI). */
    fun dueDate(firstDue: LocalDate, index: Int): LocalDate {
        val ym = YearMonth.from(firstDue).plusMonths(index.toLong())
        return ym.atDay(minOf(firstDue.dayOfMonth, ym.lengthOfMonth()))
    }

    /**
     * Number of EMIs whose due date has arrived by [today] (a due date counts on the day itself),
     * capped at [totalMonths] when that is known (> 0).
     */
    fun countPaid(firstDue: LocalDate, today: LocalDate, totalMonths: Int): Int {
        if (today.isBefore(firstDue)) return 0
        val monthsApart = ChronoUnit.MONTHS.between(YearMonth.from(firstDue), YearMonth.from(today)).toInt()
        val count = if (!today.isBefore(dueDate(firstDue, monthsApart))) monthsApart + 1 else monthsApart
        return if (totalMonths > 0) count.coerceAtMost(totalMonths) else count
    }

    /** The next EMI due on or after [today], or null once the whole tenure has been paid. */
    fun nextDue(firstDue: LocalDate, today: LocalDate, totalMonths: Int): LocalDate? {
        val paid = countPaid(firstDue, today, totalMonths)
        if (totalMonths > 0 && paid >= totalMonths) return null
        return dueDate(firstDue, paid)
    }
}
