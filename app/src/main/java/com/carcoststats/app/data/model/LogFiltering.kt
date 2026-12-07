package com.carcoststats.app.data.model

import com.carcoststats.app.data.catalogue.expenseGroupLabel
import java.time.LocalDate

enum class DateRange(val label: String) {
    ALL("All time"),
    DAYS_30("30 days"),
    MONTHS_3("3 months"),
    THIS_YEAR("This year"),
    LAST_YEAR("Last year")
}

enum class SortOrder {
    NEWEST,
    OLDEST,
    HIGHEST_COST,
    LOWEST_COST;

    val isDateSorted: Boolean
        get() = this == NEWEST || this == OLDEST
}

enum class CostSortOrder(val base: SortOrder?) {
    NEWEST(SortOrder.NEWEST),
    OLDEST(SortOrder.OLDEST),
    HIGHEST_COST(SortOrder.HIGHEST_COST),
    LOWEST_COST(SortOrder.LOWEST_COST),
    BY_CATEGORY(null);

    val isDateSorted: Boolean
        get() = this == NEWEST || this == OLDEST

    companion object {
        fun fromSortOrder(order: SortOrder): CostSortOrder = when (order) {
            SortOrder.NEWEST -> NEWEST
            SortOrder.OLDEST -> OLDEST
            SortOrder.HIGHEST_COST -> HIGHEST_COST
            SortOrder.LOWEST_COST -> LOWEST_COST
        }
    }
}

enum class FuelSortOrder(val base: SortOrder?) {
    NEWEST(SortOrder.NEWEST),
    OLDEST(SortOrder.OLDEST),
    HIGHEST_COST(SortOrder.HIGHEST_COST),
    LOWEST_COST(SortOrder.LOWEST_COST),
    PRICE_PER_LITRE(null);

    val isDateSorted: Boolean
        get() = this == NEWEST || this == OLDEST

    companion object {
        fun fromSortOrder(order: SortOrder): FuelSortOrder = when (order) {
            SortOrder.NEWEST -> NEWEST
            SortOrder.OLDEST -> OLDEST
            SortOrder.HIGHEST_COST -> HIGHEST_COST
            SortOrder.LOWEST_COST -> LOWEST_COST
        }
    }
}

data class CategorySpendChip(
    val label: String,
    val count: Int,
    val totalSpend: Double
)

fun costCategoryChips(
    logs: List<ExpenseLog>,
    categoryLabel: (ExpenseLog) -> String = ::expenseGroupLabel
): List<CategorySpendChip> = logs
    .groupBy(categoryLabel)
    .map { (label, items) ->
        CategorySpendChip(
            label = label,
            count = items.size,
            totalSpend = items.sumOf { it.cost }
        )
    }
    .sortedWith(
        compareByDescending<CategorySpendChip> { it.totalSpend }
            .thenByDescending { it.count }
            .thenBy { it.label }
    )

fun sortExpenses(logs: List<ExpenseLog>, order: SortOrder): List<ExpenseLog> =
    sortExpenses(logs, CostSortOrder.fromSortOrder(order))

fun sortExpenses(
    logs: List<ExpenseLog>,
    order: CostSortOrder,
    categoryLabel: (ExpenseLog) -> String = ::expenseGroupLabel
): List<ExpenseLog> = when (order) {
    CostSortOrder.NEWEST -> logs.sortedWith(
        compareByDescending<ExpenseLog> { it.date }
            .thenByDescending { it.id }
    )
    CostSortOrder.OLDEST -> logs.sortedWith(
        compareBy<ExpenseLog> { it.date }
            .thenBy { it.id }
    )
    CostSortOrder.HIGHEST_COST -> logs.sortedWith(
        compareByDescending<ExpenseLog> { it.cost }
            .thenByDescending { it.date }
            .thenByDescending { it.id }
    )
    CostSortOrder.LOWEST_COST -> logs.sortedWith(
        compareBy<ExpenseLog> { it.cost }
            .thenByDescending { it.date }
            .thenByDescending { it.id }
    )
    CostSortOrder.BY_CATEGORY -> logs.sortedWith(
        compareBy<ExpenseLog> { categoryLabel(it) }
            .thenByDescending { it.date }
            .thenByDescending { it.id }
    )
}

fun sortFuelLogs(logs: List<FuelLogWithEconomy>, order: SortOrder): List<FuelLogWithEconomy> =
    sortFuelLogs(logs, FuelSortOrder.fromSortOrder(order))

fun sortFuelLogs(logs: List<FuelLogWithEconomy>, order: FuelSortOrder): List<FuelLogWithEconomy> = when (order) {
    FuelSortOrder.NEWEST -> logs.sortedWith(
        compareByDescending<FuelLogWithEconomy> { it.log.date }
            .thenByDescending { it.log.odometerKm }
            .thenByDescending { it.log.id }
    )
    FuelSortOrder.OLDEST -> logs.sortedWith(
        compareBy<FuelLogWithEconomy> { it.log.date }
            .thenBy { it.log.odometerKm }
            .thenBy { it.log.id }
    )
    FuelSortOrder.HIGHEST_COST -> logs.sortedWith(
        compareByDescending<FuelLogWithEconomy> { it.log.totalCost }
            .thenByDescending { it.log.date }
            .thenByDescending { it.log.id }
    )
    FuelSortOrder.LOWEST_COST -> logs.sortedWith(
        compareBy<FuelLogWithEconomy> { it.log.totalCost }
            .thenByDescending { it.log.date }
            .thenByDescending { it.log.id }
    )
    FuelSortOrder.PRICE_PER_LITRE -> logs.sortedWith(
        compareByDescending<FuelLogWithEconomy> { it.log.pricePerLiter }
            .thenByDescending { it.log.date }
            .thenByDescending { it.log.id }
    )
}

fun inDateRange(isoDate: String, range: DateRange, today: LocalDate = LocalDate.now()): Boolean {
    if (range == DateRange.ALL) return true
    val d = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return false
    return when (range) {
        DateRange.ALL -> true
        DateRange.DAYS_30 -> !d.isBefore(today.minusDays(30)) && !d.isAfter(today)
        DateRange.MONTHS_3 -> !d.isBefore(today.minusMonths(3)) && !d.isAfter(today)
        DateRange.THIS_YEAR -> d.year == today.year
        DateRange.LAST_YEAR -> d.year == today.year - 1
    }
}

fun matchesQuery(query: String, vararg fields: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return fields.any { it.contains(q, ignoreCase = true) }
}
