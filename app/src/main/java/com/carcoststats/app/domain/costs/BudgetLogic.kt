package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog

data class CategoryBudgetStatus(
    val category: ExpenseCategory,
    val budget: Double,
    val spent: Double
) {
    val fraction: Float
        get() = if (budget > 0.0) (spent / budget).toFloat() else 0f

    val overBudget: Boolean
        get() = budget > 0.0 && spent > budget
}

fun computeCategoryBudgets(
    expenses: List<ExpenseLog>,
    budgets: Map<ExpenseCategory, Double>,
    monthPrefix: String
): List<CategoryBudgetStatus> = budgets
    .filter { it.value > 0.0 }
    .map { (cat, budget) ->
        val spent = expenses
            .filter { it.category == cat && it.date.startsWith(monthPrefix) }
            .sumOf { it.cost }
        CategoryBudgetStatus(category = cat, budget = budget, spent = spent)
    }
    .sortedByDescending { it.fraction }
