package com.carcoststats.app.data.reminders

import com.carcoststats.app.data.model.ReminderItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReminderSortTest {
    private val today = LocalDate.parse("2026-12-07")

    private fun r(title: String, date: String = "", odo: Int = 0, id: Long = 0L) =
        ReminderItem(id = id, title = title, dueDate = date, dueOdometerKm = odo)

    private fun titles(list: List<ReminderItem>, odo: Int = 10_000) =
        sortRemindersByUrgency(list, odo, today).map { it.title }

    @Test
    fun overdueDatedBeatsKmOnlyThatIsNotDue() {
        val result = titles(listOf(r("KmOnlyFar", odo = 20_000), r("OverdueDate", date = "2026-11-01")))
        assertEquals(listOf("OverdueDate", "KmOnlyFar"), result)
    }

    @Test
    fun stagesAreOrderedMostUrgentFirst() {
        val result = titles(
            listOf(
                r("Later", date = "2027-03-01"),
                r("Week", date = "2026-12-10"),
                r("Tomorrow", date = "2026-12-08"),
                r("Today", date = "2026-12-07"),
                r("Overdue", date = "2026-12-01")
            )
        )
        assertEquals(listOf("Overdue", "Today", "Tomorrow", "Week", "Later"), result)
    }

    @Test
    fun kmOnlyRemindersSortByKmLeftAndComeBeforeNoTarget() {
        val result = titles(
            listOf(
                r("NoTarget"),
                r("FarKm", odo = 30_000),
                r("NearKm", odo = 15_000)
            )
        )
        assertEquals(listOf("NearKm", "FarKm", "NoTarget"), result)
    }

    @Test
    fun overdueByOdometerIsFirst() {
        val result = titles(listOf(r("DateLater", date = "2027-01-01"), r("OdoPassed", odo = 9_000)))
        assertEquals(listOf("OdoPassed", "DateLater"), result)
    }

    @Test
    fun invalidDateIsTreatedAsNoDate() {
        val result = titles(listOf(r("Bad", date = "not-a-date"), r("Good", date = "2027-02-01")))
        assertEquals(listOf("Good", "Bad"), result)
    }
}
