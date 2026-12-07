package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.catalogue.BillLine
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.catalogue.EntrySuggest
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.SortOrder
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.catalogue.QUICK_ENTRY_CHIPS
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.domain.costs.TimelineDisplayItem
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.TimelineLogic
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.documents.VehicleDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimelineAndBillTest {
    private fun chip(label: String) = EntrySuggest.choiceFromChip(QUICK_ENTRY_CHIPS.first { it.label == label })!!
    private fun exp(id: Long, date: String, cost: Double, title: String = "Wash") =
        ExpenseLog(id = id, date = date, odometerKm = 100, category = ExpenseCategory.SERVICE, title = title, cost = cost)

    // ---- timeline ----

    @Test fun timelineMergesEverythingNewestFirst() {
        val rows = TimelineLogic.build(
            fuel = listOf(FuelLog(id = 1, date = "2026-10-05", odometerKm = 1000, liters = 30.0, totalCost = 3000.0, station = "HP")),
            expenses = listOf(exp(1, "2026-10-07", 500.0, "Toll")),
            records = listOf(MaintenanceRecord(id = 1, categoryId = 9, date = "2026-10-06", odometerKm = 1010)),
            categoryNames = mapOf(9L to "Oil change"),
            trips = listOf(Trip(id = 1, name = "Goa", startDate = "2026-10-01", fromPlace = "Pune", toPlace = "Goa"))
        )
        assertEquals(listOf("2026-10-07", "2026-10-06", "2026-10-05", "2026-10-01"), rows.map { it.date })
        assertEquals(listOf(TimelineKind.COST, TimelineKind.SERVICE, TimelineKind.FUEL, TimelineKind.TRIP), rows.map { it.kind })
        assertEquals("Oil change", rows[1].title)
        assertEquals("Pune \u2192 Goa", rows[3].detail)
        assertNull(rows[3].amount)
    }

    @Test fun serviceWithItsOwnCostIsListedOnceWithThatCost() {
        val rows = TimelineLogic.build(
            fuel = emptyList(),
            expenses = listOf(exp(5, "2026-10-06", 2500.0, "Oil change"), exp(6, "2026-10-06", 100.0, "Wash")),
            records = listOf(MaintenanceRecord(id = 1, categoryId = 9, date = "2026-10-06", expenseId = 5)),
            categoryNames = mapOf(9L to "Oil change"),
            trips = emptyList()
        )
        assertEquals(2, rows.size)
        assertEquals(2600.0, TimelineLogic.total(rows), 0.001)          // no double counting
        val service = rows.first { it.kind == TimelineKind.SERVICE }
        assertEquals(2500.0, service.amount!!, 0.001)
        assertEquals(1, rows.count { it.kind == TimelineKind.COST })
    }

    @Test fun serviceWithMissingLinkedExpenseStillShows() {
        val rows = TimelineLogic.build(emptyList(), emptyList(), listOf(MaintenanceRecord(id = 1, categoryId = 1, date = "2026-01-01", expenseId = 99)), emptyMap(), emptyList())
        assertEquals(1, rows.size)
        assertEquals("Service", rows[0].title)
        assertNull(rows[0].amount)
    }

    @Test fun filteringByKindSearchAndRange() {
        val today = LocalDate.of(2026, 10, 20)
        val rows = TimelineLogic.build(
            listOf(FuelLog(id = 1, date = "2026-10-05", odometerKm = 1, liters = 1.0, totalCost = 10.0)),
            listOf(exp(1, "2026-10-07", 5.0, "Toll"), exp(2, "2025-01-01", 7.0, "Old toll")),
            emptyList(), emptyMap(), emptyList()
        )
        assertEquals(3, TimelineLogic.filter(rows, emptySet(), "", DateRange.ALL, today).size)
        assertEquals(1, TimelineLogic.filter(rows, setOf(TimelineKind.FUEL), "", DateRange.ALL, today).size)
        assertEquals(2, TimelineLogic.filter(rows, emptySet(), "toll", DateRange.ALL, today).size)
        assertEquals(1, TimelineLogic.filter(rows, emptySet(), "toll", DateRange.DAYS_30, today).size)
    }

    @Test fun monthsGroupNewestFirst() {
        val rows = TimelineLogic.build(
            emptyList(), listOf(exp(1, "2026-10-07", 5.0), exp(2, "2026-09-30", 7.0), exp(3, "2026-10-01", 1.0)),
            emptyList(), emptyMap(), emptyList()
        )
        val groups = TimelineLogic.groupByMonth(rows)
        assertEquals(listOf("2026-10", "2026-09"), groups.map { it.first })
        assertEquals(2, groups[0].second.size)
        assertEquals(14, TimelineLogic.dayOf("2026-10-14"))
        assertNull(TimelineLogic.dayOf("bad"))
    }

    // ---- multi-item bill ----

    @Test fun billWithSeveralItemsSharesDateOdoReceiptAndTrip() {
        val r = EntrySuggest.buildBill(
            lines = listOf(BillLine("", "1200", chip("Service")), BillLine("Wiper blades", "300")),
            date = "2026-10-02", odometerText = "45100", fallbackOdometer = 45000, vendor = " Garage ",
            receiptUri = "receipts/a.jpg", insuranceEndDate = "", tripId = 3L
        )
        assertNull(r.error)
        assertEquals(2, r.expenses.size)
        assertEquals(1200.0, r.expenses[0].cost, 0.001)
        assertTrue(r.expenses.all { it.odometerKm == 45100 && it.vendor == "Garage" && it.receiptUri == "receipts/a.jpg" && it.tripId == 3L })
        assertEquals("Wiper blades", r.expenses[1].title)
    }

    @Test fun billOdometerFallsBackToLastKnown() {
        val r = EntrySuggest.buildBill(listOf(BillLine("", "50", chip("Parking"))), "2026-10-02", " ", 777, "", "", "", 0L)
        assertEquals(777, r.expenses.single().odometerKm)
    }

    @Test fun billValidation() {
        fun build(vararg lines: BillLine, date: String = "2026-10-02") =
            EntrySuggest.buildBill(lines.toList(), date, "", 0, "", "", "", 0L)
        assertEquals("Pick or type what it was for.", build(BillLine("", "50")).error)
        assertEquals("Enter the amount.", build(BillLine("Toll", "")).error)
        assertEquals("Enter the amount.", build(BillLine("Toll", "0")).error)
        assertNotNull(build(BillLine("Toll", "10"), BillLine("", "")).expenses.singleOrNull())      // empty extra row ignored
        assertNotNull(build(BillLine("Toll", "10"), BillLine("Tea", "")).error)                    // half-filled extra row
        assertNotNull(build(BillLine("Toll", "10"), BillLine("", "5")).error)
        assertEquals("Pick a valid date.", build(BillLine("Toll", "10"), date = "nope").error)
    }

    @Test fun insuranceBillNeedsADueDateOnOrAfterStart() {
        val ins = BillLine("", "15000", chip("Insurance"))
        fun build(end: String) = EntrySuggest.buildBill(listOf(ins), "2026-03-15", "", 0, "", "", end, 0L)
        assertEquals("Pick the insurance due date.", build("").error)
        assertEquals("Pick the insurance due date.", build("garbage").error)
        assertEquals("Insurance due date must be on or after the start date.", build("2026-03-14").error)
        val ok = build("2027-03-14")
        assertNull(ok.error)
        assertEquals("2027-03-14", ok.expenses.single().insuranceEndDate)
        assertEquals("2027-03-15", EntrySuggest.defaultInsuranceEnd("2026-03-15"))
        assertEquals("", EntrySuggest.defaultInsuranceEnd("nope"))
    }

    @Test fun onlyTheInsuranceLineCarriesTheDueDate() {
        val r = EntrySuggest.buildBill(
            listOf(BillLine("", "100", chip("Parking")), BillLine("", "15000", chip("Insurance"))),
            "2026-03-15", "", 0, "", "", "2027-03-14", 0L
        )
        assertEquals("", r.expenses[0].insuranceEndDate)
        assertEquals("2027-03-14", r.expenses[1].insuranceEndDate)
    }

    @Test fun billWithNoLinesIsAnError() {
        assertNotNull(EntrySuggest.buildBill(emptyList(), "2026-10-02", "", 0, "", "", "", 0L).error)
    }

    @Test fun multiItemBillAssignsSharedBillIdAndPreservesTotal() {
        val r = EntrySuggest.buildBill(
            lines = listOf(BillLine("", "1200", chip("Service")), BillLine("Wheel alignment", "450")),
            date = "2026-10-02", odometerText = "45100", fallbackOdometer = 45000, vendor = "Workshop",
            receiptUri = "", insuranceEndDate = "", tripId = 0L
        )
        assertNull(r.error)
        assertEquals(2, r.expenses.size)
        val bid = r.expenses[0].billId
        assertTrue(bid.isNotBlank())
        assertEquals(bid, r.expenses[1].billId)
        assertEquals(1650.0, r.expenses.sumOf { it.cost }, 0.001)
    }

    @Test fun timelineGroupsMultiItemBillsAndComputesBillTotal() {
        val e1 = exp(1, "2026-10-07", 1200.0, "Service").copy(billId = "bill-1")
        val e2 = exp(2, "2026-10-07", 450.0, "Alignment").copy(billId = "bill-1")
        val e3 = exp(3, "2026-10-06", 100.0, "Toll")
        val rows = TimelineLogic.build(emptyList(), listOf(e1, e2, e3), emptyList(), emptyMap(), emptyList())
        val grouped = TimelineLogic.groupBills(rows)
        assertEquals(2, grouped.size)
        val bill = grouped[0] as TimelineDisplayItem.BillGroup
        assertEquals("bill-1", bill.billId)
        assertEquals(2, bill.entries.size)
        assertEquals(1650.0, bill.totalAmount, 0.001)
    }

    @Test fun timelineProjectsDocumentExpiryMarkers() {
        val today = LocalDate.of(2026, 10, 20)
        val docs = listOf(
            VehicleDocument(id = 1, type = DocumentType.PUC, title = "PUC", expiryDate = "2026-10-15", remindDaysBefore = 15),
            VehicleDocument(id = 2, type = DocumentType.INSURANCE, title = "Policy", expiryDate = "2026-10-25", remindDaysBefore = 30),
            VehicleDocument(id = 3, type = DocumentType.OTHER, title = "Manual", expiryDate = "")
        )
        val rows = TimelineLogic.build(emptyList(), emptyList(), emptyList(), emptyMap(), emptyList(), docs, today)
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.kind == TimelineKind.DOCUMENT && it.amount == null })
        assertEquals(DocStatus.EXPIRING_SOON, rows[0].docStatus)
        assertEquals(DocStatus.EXPIRED, rows[1].docStatus)
    }

    @Test fun timelineFiltersByReceiptAndNeedsReview() {
        val today = LocalDate.of(2026, 10, 20)
        val fuelWithReceipt = FuelLog(id = 1, date = "2026-10-05", odometerKm = 100, liters = 10.0, totalCost = 1000.0, receiptUri = "receipts/f.jpg")
        val unmappedCost = exp(1, "2026-10-07", 200.0, "Mystery")
        val rows = TimelineLogic.build(listOf(fuelWithReceipt), listOf(unmappedCost), emptyList(), emptyMap(), emptyList(), emptyList(), today)
        assertEquals(1, TimelineLogic.filter(rows, emptySet(), "", DateRange.ALL, today, onlyWithReceipt = true).size)
        assertEquals(1, TimelineLogic.filter(rows, emptySet(), "", DateRange.ALL, today, onlyNeedsReview = true).size)
    }

    @Test fun timelineSortAndMonthGrouping() {
        val rows = TimelineLogic.build(
            fuel = listOf(FuelLog(id = 1, date = "2026-09-10", odometerKm = 100, liters = 10.0, totalCost = 1000.0)),
            expenses = listOf(exp(2, "2026-10-05", 200.0, "Toll"), exp(3, "2026-10-01", 2500.0, "Service")),
            records = emptyList(),
            categoryNames = emptyMap(),
            trips = listOf(Trip(id = 4, name = "Goa", startDate = "2026-10-08"))
        )
        val oldest = TimelineLogic.sort(rows, SortOrder.OLDEST)
        assertEquals(listOf("2026-09-10", "2026-10-01", "2026-10-05", "2026-10-08"), oldest.map { it.date })
        assertEquals(listOf("2026-09", "2026-10"), TimelineLogic.groupByMonth(oldest).map { it.first })

        val highest = TimelineLogic.sort(rows, SortOrder.HIGHEST_COST)
        assertEquals(listOf(2500.0, 1000.0, 200.0, null), highest.map { it.amount })

        val lowest = TimelineLogic.sort(rows, SortOrder.LOWEST_COST)
        assertEquals(listOf(200.0, 1000.0, 2500.0, null), lowest.map { it.amount })
    }
}
