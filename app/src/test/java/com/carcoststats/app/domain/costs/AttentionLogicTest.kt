package com.carcoststats.app.domain.costs

import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.domain.costs.buildAttentionItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AttentionLogicTest {
    private val today = LocalDate.parse("2026-12-01")
    private val oil = MaintenanceCategory(1, "OIL_CHANGE", "Oil change", 10000, 12)

    private fun build(
        reminders: List<ReminderItem> = emptyList(),
        records: List<MaintenanceRecord> = emptyList(),
        docs: List<VehicleDocument> = emptyList(),
        insuranceDue: String = "",
        odo: Int = 25000
    ) = buildAttentionItems(
        reminders = reminders, categories = listOf(oil), intervals = emptyList(), records = records,
        documents = docs, insuranceNextDueDate = insuranceDue, currentOdoKm = odo, kmPerDay = null, today = today
    )

    @Test fun nothingDueGivesAnEmptyList() {
        assertTrue(build().isEmpty())
        // a reminder far in the future is not "attention" yet
        assertTrue(build(reminders = listOf(ReminderItem(title = "PUC", dueDate = "2027-06-01"))).isEmpty())
    }

    @Test fun everySourceIsMergedAndMostUrgentComesFirst() {
        val items = build(
            reminders = listOf(ReminderItem(title = "Tyre rotation", dueDate = "2026-12-05")),
            records = listOf(MaintenanceRecord(1, 1, 1, "2026-06-01", 12000)),          // oil due at 22,000 km, now 25,000
            docs = listOf(VehicleDocument(title = "PUC", type = DocumentType.PUC, expiryDate = "2026-11-28")),
            insuranceDue = "2026-12-20"
        )
        assertEquals(4, items.size)
        assertEquals(AttentionSeverity.OVERDUE, items[0].severity)
        assertTrue(items.take(2).all { it.severity == AttentionSeverity.OVERDUE })
        assertEquals(AttentionKind.INSURANCE, items.last().kind)                         // furthest away
        assertEquals(setOf(AttentionKind.REMINDER, AttentionKind.MAINTENANCE, AttentionKind.DOCUMENT, AttentionKind.INSURANCE), items.map { it.kind }.toSet())
    }

    @Test fun expiredDocumentIsWordedAndOverdue() {
        val d = build(docs = listOf(VehicleDocument(title = "RC", type = DocumentType.REGISTRATION, expiryDate = "2026-11-26"))).single()
        assertEquals(AttentionSeverity.OVERDUE, d.severity)
        assertEquals("Expired 5 days ago", d.detail)
        assertEquals(-5L, d.daysLeft)
    }

    @Test fun documentSeverityDependsOnHowSoon() {
        val soon = build(docs = listOf(VehicleDocument(title = "PUC", type = DocumentType.PUC, expiryDate = "2026-12-04", remindDaysBefore = 30))).single()
        assertEquals(AttentionSeverity.DUE_SOON, soon.severity)
        val later = build(docs = listOf(VehicleDocument(title = "PUC", type = DocumentType.PUC, expiryDate = "2026-12-25", remindDaysBefore = 30))).single()
        assertEquals(AttentionSeverity.UPCOMING, later.severity)
        assertEquals("Expires in 24 days", later.detail)
    }

    @Test fun insuranceIsNotListedTwiceWhenAReminderOrDocumentCoversIt() {
        // reminder already in its warning window -> only the reminder is shown
        val withReminder = build(
            reminders = listOf(ReminderItem(title = "Renew car insurance", type = ReminderType.INSURANCE, dueDate = "2026-12-04")),
            insuranceDue = "2026-12-10"
        )
        assertEquals(AttentionKind.REMINDER, withReminder.single().kind)

        // reminder exists but is not due for a while yet -> the renewal is still covered, so nothing doubles up
        val reminderNotYetDue = build(
            reminders = listOf(ReminderItem(title = "Renew car insurance", type = ReminderType.INSURANCE, dueDate = "2026-12-10")),
            insuranceDue = "2026-12-10"
        )
        assertTrue(reminderNotYetDue.isEmpty())

        val withDoc = build(
            docs = listOf(VehicleDocument(title = "Policy", type = DocumentType.INSURANCE, expiryDate = "2026-12-10")),
            insuranceDue = "2026-12-10"
        )
        assertEquals(AttentionKind.DOCUMENT, withDoc.single().kind)

        // an unrelated insurance reminder far from the renewal date does not hide the renewal
        val unrelated = build(
            reminders = listOf(ReminderItem(title = "Claim follow-up", type = ReminderType.INSURANCE, dueDate = "2027-06-01")),
            insuranceDue = "2026-12-10"
        )
        assertEquals(AttentionKind.INSURANCE, unrelated.single().kind)
    }

    @Test fun insuranceFarAwayIsIgnoredAndOverdueIsFlagged() {
        assertTrue(build(insuranceDue = "2027-03-01").isEmpty())
        val overdue = build(insuranceDue = "2026-11-30").single()
        assertEquals(AttentionSeverity.OVERDUE, overdue.severity)
        assertEquals("1 day overdue", overdue.detail)
    }

    @Test fun odometerOnlyReminderShowsKmAndHasNoDays() {
        val r = build(reminders = listOf(ReminderItem(title = "Brake pads", dueOdometerKm = 25300)), odo = 25000).single()
        assertEquals(AttentionSeverity.UPCOMING, r.severity)
        assertEquals(null, r.daysLeft)
        assertTrue(r.detail.contains("to go"))
    }

    @Test fun untrackedMaintenanceIsNotGuessed() {
        // no service logged yet -> nothing to say about the oil change
        assertTrue(build(records = emptyList()).isEmpty())
    }

    @Test fun groupAttentionBySeverityOrdersUrgencyAndOmitsEmpty() {
        val items = listOf(
            AttentionItem(AttentionKind.DOCUMENT, AttentionSeverity.UPCOMING, "RC", "Expires in 20 days", 20),
            AttentionItem(AttentionKind.REMINDER, AttentionSeverity.OVERDUE, "Service", "2 days overdue", -2)
        )
        val grouped = groupAttentionBySeverity(items)
        assertEquals(listOf(AttentionSeverity.OVERDUE, AttentionSeverity.UPCOMING), grouped.map { it.first })
        assertEquals("Service", grouped[0].second.single().title)
        assertEquals("RC", grouped[1].second.single().title)
    }
}
