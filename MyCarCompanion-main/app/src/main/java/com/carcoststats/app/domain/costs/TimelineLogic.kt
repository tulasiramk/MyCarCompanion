package com.carcoststats.app.domain.costs

import java.time.LocalDate
import java.time.YearMonth
import com.carcoststats.app.data.catalogue.expenseGroupLabel
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.SortOrder
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.data.trips.Trip

/** What a timeline row is. [label] is the filter chip text. */
enum class TimelineKind(val label: String) {
    FUEL("Fuel"),
    COST("Expenses"),
    SERVICE("Maintenance"),
    DOCUMENT("Documents"),
    TRIP("Trips")
}

/**
 * One row of the all-logs timeline. [amount] is what was paid (null for rows that carry no money of their own,
 * like the start of a trip or a document expiry marker, so month totals never count anything twice).
 */
data class TimelineEntry(
    val kind: TimelineKind,
    val id: Long,
    val date: String,
    val title: String,
    val detail: String,
    val amount: Double?,
    val odometerKm: Int = 0,
    val liters: Double = 0.0,
    val hasReceipt: Boolean = false,
    val expenseCategory: ExpenseCategory? = null,
    val receiptUri: String = "",
    val billId: String = "",
    val needsReview: Boolean = false,
    val docStatus: DocStatus? = null,
    val daysRemaining: Long? = null
)

sealed interface TimelineDisplayItem {
    val key: String
    val date: String
    data class Single(val entry: TimelineEntry) : TimelineDisplayItem {
        override val key: String get() = "${entry.kind.name}-${entry.id}"
        override val date: String get() = entry.date
    }
    data class BillGroup(val billId: String, val entries: List<TimelineEntry>) : TimelineDisplayItem {
        override val key: String get() = "bill-$billId"
        override val date: String get() = entries.first().date
        val totalAmount: Double get() = entries.sumOf { it.amount ?: 0.0 }
        val receiptUri: String get() = entries.firstOrNull { it.receiptUri.isNotBlank() }?.receiptUri.orEmpty()
        val hasReceipt: Boolean get() = entries.any { it.hasReceipt }
        val odometerKm: Int get() = entries.firstOrNull { it.odometerKm > 0 }?.odometerKm ?: 0
        val needsReview: Boolean get() = entries.any { it.needsReview }
    }
}

object TimelineLogic {

    /**
     * Merges fuel, costs, service records, document expiry markers, and trips into one list, newest first.
     * A service record that has its own cost shows once, as a service row carrying that cost
     * (its linked expense is left out), so the same money is never listed twice.
     */
    fun build(
        fuel: List<FuelLog>,
        expenses: List<ExpenseLog>,
        records: List<MaintenanceRecord>,
        categoryNames: Map<Long, String>,
        trips: List<Trip>,
        documents: List<VehicleDocument> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): List<TimelineEntry> {
        val expenseById = expenses.associateBy { it.id }
        val linkedExpenseIds = records.map { it.expenseId }.filter { it > 0L && it in expenseById }.toSet()

        val rows = mutableListOf<TimelineEntry>()
        fuel.forEach { f ->
            rows += TimelineEntry(
                kind = TimelineKind.FUEL,
                id = f.id,
                date = f.date,
                title = if (f.isKwh) "Charge" else "Fuel",
                detail = f.station.trim(),
                amount = f.totalCost,
                odometerKm = f.odometerKm,
                liters = f.liters,
                hasReceipt = f.receiptUri.isNotBlank(),
                receiptUri = f.receiptUri
            )
        }
        expenses.filter { it.id !in linkedExpenseIds }.forEach { e ->
            rows += TimelineEntry(
                kind = TimelineKind.COST,
                id = e.id,
                date = e.date,
                title = e.title.ifBlank { e.category.label },
                detail = listOf(e.catalogueMainCategory.ifBlank { e.category.label }, e.vendor.trim())
                    .filter { it.isNotBlank() }.joinToString(" \u2022 "),
                amount = e.cost,
                odometerKm = e.odometerKm,
                hasReceipt = e.receiptUri.isNotBlank(),
                expenseCategory = e.category,
                receiptUri = e.receiptUri,
                billId = e.billId,
                needsReview = expenseGroupLabel(e) == ExpenseMigration.UNMAPPED_LABEL
            )
        }
        records.forEach { r ->
            val linked = expenseById[r.expenseId]
            rows += TimelineEntry(
                kind = TimelineKind.SERVICE,
                id = r.id,
                date = r.date,
                title = categoryNames[r.categoryId]?.ifBlank { null } ?: "Service",
                detail = r.notes.trim(),
                amount = linked?.cost,
                odometerKm = r.odometerKm,
                hasReceipt = linked?.receiptUri?.isNotBlank() == true,
                receiptUri = linked?.receiptUri.orEmpty()
            )
        }
        documents.filter { it.expiryDate.isNotBlank() }.forEach { d ->
            val st = documentStatus(d, today)
            val days = st.daysLeft
            val statusText = when (st.status) {
                DocStatus.EXPIRED -> if (days != null) "Expired ${-days}d ago" else "Expired"
                DocStatus.EXPIRING_SOON -> when (days) {
                    null -> "Expiring soon"
                    0L -> "Expires today"
                    1L -> "Expires tomorrow"
                    else -> "Expires in ${days}d"
                }
                DocStatus.VALID -> if (days != null) "Valid (${days}d left)" else "Valid"
                DocStatus.NO_EXPIRY -> ""
            }
            rows += TimelineEntry(
                kind = TimelineKind.DOCUMENT,
                id = d.id,
                date = d.expiryDate,
                title = d.title.ifBlank { d.type.label },
                detail = listOf(d.type.label, statusText).filter { it.isNotBlank() }.joinToString(" \u2022 "),
                amount = null,
                hasReceipt = d.hasFile,
                receiptUri = d.filePath,
                docStatus = st.status,
                daysRemaining = days
            )
        }
        trips.forEach { t ->
            rows += TimelineEntry(
                kind = TimelineKind.TRIP,
                id = t.id,
                date = t.startDate,
                title = t.name,
                detail = t.routeLabel,
                amount = null,
                odometerKm = t.startOdometerKm
            )
        }
        return rows.sortedWith(
            compareByDescending<TimelineEntry> { it.date }
                .thenBy { it.kind.ordinal }
                .thenByDescending { it.id }
        )
    }

    /** Keeps rows of the chosen kinds (empty set = all), inside the date range, matching text and toggles. */
    fun filter(
        entries: List<TimelineEntry>,
        kinds: Set<TimelineKind>,
        query: String,
        range: DateRange,
        today: LocalDate = LocalDate.now(),
        onlyWithReceipt: Boolean = false,
        onlyNeedsReview: Boolean = false
    ): List<TimelineEntry> = entries.filter { e ->
        (kinds.isEmpty() || e.kind in kinds) &&
            (!onlyWithReceipt || e.hasReceipt) &&
            (!onlyNeedsReview || e.needsReview) &&
            inDateRange(e.date, range, today) &&
            matchesQuery(query, e.title, e.detail, e.date, e.kind.label)
    }

    /** Sorts timeline entries according to [order]. */
    fun sort(entries: List<TimelineEntry>, order: SortOrder): List<TimelineEntry> = when (order) {
        SortOrder.NEWEST -> entries.sortedWith(
            compareByDescending<TimelineEntry> { it.date }
                .thenBy { it.kind.ordinal }
                .thenByDescending { it.id }
        )
        SortOrder.OLDEST -> entries.sortedWith(
            compareBy<TimelineEntry> { it.date }
                .thenBy { it.kind.ordinal }
                .thenBy { it.id }
        )
        SortOrder.HIGHEST_COST -> entries.sortedWith(
            compareByDescending<TimelineEntry> { it.amount ?: -1.0 }
                .thenByDescending { it.date }
                .thenBy { it.kind.ordinal }
                .thenByDescending { it.id }
        )
        SortOrder.LOWEST_COST -> entries.sortedWith(
            compareBy<TimelineEntry> { it.amount ?: Double.MAX_VALUE }
                .thenByDescending { it.date }
                .thenBy { it.kind.ordinal }
                .thenByDescending { it.id }
        )
    }

    /** Groups by month (key "2026-10") preserving entry order; only call when entries are date-sorted. */
    fun groupByMonth(entries: List<TimelineEntry>): List<Pair<String, List<TimelineEntry>>> =
        entries.groupBy { it.date.take(7) }.toList()

    /** Collapses entries sharing a non-blank [TimelineEntry.billId] (with 2+ lines) into [TimelineDisplayItem.BillGroup]. */
    fun groupBills(entries: List<TimelineEntry>): List<TimelineDisplayItem> {
        val counts = entries.mapNotNull { it.billId.takeIf { b -> b.isNotBlank() } }.groupingBy { it }.eachCount()
        val emittedBills = mutableSetOf<String>()
        val out = mutableListOf<TimelineDisplayItem>()
        entries.forEach { e ->
            val b = e.billId
            if (b.isNotBlank() && (counts[b] ?: 0) > 1) {
                if (emittedBills.add(b)) {
                    out += TimelineDisplayItem.BillGroup(b, entries.filter { it.billId == b })
                }
            } else {
                out += TimelineDisplayItem.Single(e)
            }
        }
        return out
    }

    /** Money in a group of rows; rows without an amount add nothing. */
    fun total(entries: List<TimelineEntry>): Double = entries.sumOf { it.amount ?: 0.0 }

    /** "2026-10-14" -> day number 14, or null if the date is not valid. */
    fun dayOf(date: String): Int? = runCatching { LocalDate.parse(date).dayOfMonth }.getOrNull()

    fun monthKeyIsValid(key: String): Boolean = runCatching { YearMonth.parse(key) }.isSuccess
}
