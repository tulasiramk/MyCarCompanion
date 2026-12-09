package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.domain.costs.buildAutoSummaryRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AutoSummaryTest {
    private val today = LocalDate.parse("2026-11-29")
    private val oil = MaintenanceCategory(1, "OIL_CHANGE", "Oil change", 10000, 12)

    private fun state(
        docs: List<VehicleDocument> = emptyList(),
        records: List<MaintenanceRecord> = emptyList(),
        trips: List<Trip> = emptyList(),
        reminders: List<ReminderItem> = emptyList()
    ) = CarCostDataState(
        hasVehicles = true,
        carProfile = CarProfile(name = "Creta", registrationNumber = "KL07AB1234"),
        maintenanceCategories = listOf(oil),
        maintenanceRecords = records,
        documents = docs,
        trips = trips,
        reminders = reminders
    )

    private fun doc(title: String, expiry: String, number: String = "") =
        VehicleDocument(id = title.hashCode().toLong(), title = title, type = DocumentType.INSURANCE, number = number, expiryDate = expiry)

    @Test fun noVehicleGivesASinglePromptToUsePhone() {
        val rows = buildAutoSummaryRows(CarCostDataState(), today)
        assertEquals(1, rows.size)
        assertTrue(rows[0].detail.contains("phone"))
    }

    @Test fun rowsNeverExceedTheCarsListLimit() {
        val s = state(
            docs = listOf(doc("Insurance", "2026-12-10")),
            records = listOf(MaintenanceRecord(1, 1, 1, "2026-06-01", 20000)),
            trips = listOf(Trip(1, 1, "Goa", "2026-10-01")),
            reminders = listOf(ReminderItem(title = "Tyres", dueDate = "2026-12-01"))
        )
        assertEquals(4, buildAutoSummaryRows(s, today, limit = 4).size)
        assertTrue(buildAutoSummaryRows(s, today, limit = 100).size >= 6)
        assertEquals(1, buildAutoSummaryRows(s, today, limit = 0).size)      // never an empty list
    }

    @Test fun mostUsefulRowsComeFirstSoTruncationKeepsThem() {
        val s = state(
            docs = listOf(doc("Insurance", "2026-12-10")),
            records = listOf(MaintenanceRecord(1, 1, 1, "2026-06-01", 20000))
        )
        val titles = buildAutoSummaryRows(s, today, limit = 3).map { it.title }
        assertTrue(titles[0].startsWith("Odometer"))
        assertEquals("Service: Oil change", titles[1])
        assertEquals("Document: Insurance", titles[2])
    }

    @Test fun firstRowCountsEverythingThatNeedsAttention() {
        val none = buildAutoSummaryRows(state(), today, 20).first()
        assertFalse(none.detail.contains("attention"))
        val one = buildAutoSummaryRows(state(docs = listOf(doc("RC", "2026-11-26"))), today, 20).first()
        assertTrue(one.detail.endsWith("1 need attention"))
        val two = buildAutoSummaryRows(
            state(docs = listOf(doc("RC", "2026-11-26")), reminders = listOf(ReminderItem(title = "Tyres", dueDate = "2026-11-28"))),
            today, 20
        ).first()
        assertTrue(two.detail.endsWith("2 need attention"))
    }

    @Test fun documentNumbersAreNeverShownOnTheCarScreen() {
        val s = state(docs = listOf(doc("Insurance", "2026-12-10", number = "POLICY-998877")))
        val text = buildAutoSummaryRows(s, today, limit = 20).joinToString(" ") { it.title + " " + it.detail }
        assertFalse(text.contains("998877"))
    }

    @Test fun expiredAndExpiringDocumentsAreWordedClearly() {
        val soon = buildAutoSummaryRows(state(docs = listOf(doc("PUC", "2026-12-04"))), today, 20).first { it.title.startsWith("Document") }
        assertEquals("Expires in 5 days", soon.detail)
        val expired = buildAutoSummaryRows(state(docs = listOf(doc("RC", "2026-11-26"))), today, 20).first { it.title.startsWith("Document") }
        assertEquals("Expired 3 days ago", expired.detail)
    }

    @Test fun moreThanOneDocumentNeedingAttentionIsCounted() {
        val s = state(docs = listOf(doc("A", "2026-11-20"), doc("B", "2026-12-01"), doc("C", "2030-01-01")))
        val row = buildAutoSummaryRows(s, today, 20).first { it.title.startsWith("Document") }
        assertTrue(row.detail.endsWith("+1 more"))
    }

    @Test fun allValidDocumentsGiveAReassuringSingleLine() {
        val row = buildAutoSummaryRows(state(docs = listOf(doc("A", "2030-01-01"), doc("B", "2031-01-01"))), today, 20).first { it.title == "Documents" }
        assertEquals("All 2 valid", row.detail)
    }

    @Test fun documentsWithoutExpiryProduceNoRow() {
        val rows = buildAutoSummaryRows(state(docs = listOf(doc("Invoice", ""))), today, 20)
        assertTrue(rows.none { it.title.startsWith("Document") })
    }

    @Test fun serviceRowOnlyAppearsOnceAServiceWasLogged() {
        assertTrue(buildAutoSummaryRows(state(), today, 20).none { it.title.startsWith("Service") })
        val withRecord = state(records = listOf(MaintenanceRecord(1, 1, 1, "2026-06-01", 20000)))
        assertTrue(buildAutoSummaryRows(withRecord, today, 20).any { it.title == "Service: Oil change" })
    }

    @Test fun overdueServiceIsSaidPlainly() {
        val s = state(records = listOf(MaintenanceRecord(1, 1, 1, "2025-01-01", 20000)))
        val row = buildAutoSummaryRows(s, today, 20).first { it.title.startsWith("Service") }
        assertTrue(row.detail.contains("overdue"))
    }

    @Test fun latestTripIsSummarised() {
        val s = state(trips = listOf(Trip(1, 1, "Goa", "2026-10-01")))
        val row = buildAutoSummaryRows(s, today, 20).first { it.title.startsWith("Trip") }
        assertEquals("Trip: Goa", row.title)
        assertTrue(row.detail.contains("ongoing"))
    }
}
