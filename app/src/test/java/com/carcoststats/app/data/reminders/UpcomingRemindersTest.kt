package com.carcoststats.app.data.reminders

import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.data.reminders.upcomingReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UpcomingRemindersTest {
    private val today = LocalDate.parse("2026-11-28")

    private fun r(title: String, date: String = "", odo: Int = 0) =
        ReminderItem(title = title, dueDate = date, dueOdometerKm = odo)

    @Test
    fun farAwayRemindersAreExcluded() {
        val list = upcomingReminders(listOf(r("Later", "2027-03-01")), 10_000, today)
        assertTrue(list.isEmpty())
    }

    @Test
    fun overdueComesFirstThenEarliestDue() {
        val list = upcomingReminders(
            listOf(
                r("Week", "2026-12-03"),
                r("Overdue", "2026-11-01"),
                r("Tomorrow", "2026-11-29")
            ),
            10_000, today
        )
        assertEquals(listOf("Overdue", "Tomorrow", "Week"), list.map { it.item.title })
        assertEquals(ReminderStage.OVERDUE, list.first().stage)
    }

    @Test
    fun odometerTargetWithin500KmIsIncluded() {
        val list = upcomingReminders(listOf(r("Oil", odo = 10_300)), 10_000, today)
        assertEquals(1, list.size)
        assertEquals(ReminderStage.ODO_SOON, list[0].stage)
    }

    @Test
    fun limitIsApplied() {
        val many = (1..6).map { r("R$it", "2026-11-0$it") }
        assertEquals(3, upcomingReminders(many, 0, today).size)
        assertEquals(5, upcomingReminders(many, 0, today, limit = 5).size)
    }

    @Test
    fun snoozeExtendsFutureDateAndPushesOverdueFromToday() {
        val future = r("Service", "2026-12-01")
        assertEquals("2026-12-02", snoozeReminder(future, 1, today).dueDate)
        assertEquals("2026-12-08", snoozeReminder(future, 7, today).dueDate)

        val overdue = r("Overdue", "2026-11-10")
        assertEquals("2026-11-29", snoozeReminder(overdue, 1, today).dueDate)
        assertEquals("2026-12-05", snoozeReminder(overdue, 7, today).dueDate)
    }

    @Test
    fun repeatLogicComputesNextDateAndOdometer() {
        val nonRepeat = ReminderItem(title = "Once", dueDate = "2026-11-28")
        assertEquals(null, nextDueAfterDone(nonRepeat, "2026-11-28", 15000))

        val repeating = ReminderItem(
            title = "Service",
            dueDate = "2026-11-28",
            dueOdometerKm = 10000,
            repeatEveryKm = 10000,
            repeatEveryMonths = 12
        )
        val next = nextDueAfterDone(repeating, "2026-11-28", 15200)!!
        assertEquals("2027-11-28", next.first)
        assertEquals(25200, next.second)
    }
}
