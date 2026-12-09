package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog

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

data class BudgetOverview(
    val monthlyTotalBudget: Double,
    val fuelBudget: Double,
    val fuelSpent: Double,
    val expensesBudget: Double,
    val expensesSpent: Double,
    val subcategoryStatuses: List<CategoryBudgetStatus>
) {
    val totalSpent: Double get() = fuelSpent + expensesSpent
    val fuelFraction: Float get() = if (fuelBudget > 0.0) (fuelSpent / fuelBudget).toFloat() else 0f
    val expensesFraction: Float get() = if (expensesBudget > 0.0) (expensesSpent / expensesBudget).toFloat() else 0f
}

data class NewVehicleBudgetPlan(
    val enabled: Boolean = false,
    val vehiclePrice: Double = 0.0,
    val downPayment: Double = 0.0,
    val monthlyEmi: Double = 0.0,
    val monthlyFuel: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val horizonMonths: Int = 12
)

data class NewVehicleBudgetSummary(
    val upfrontNeeded: Double,
    val monthlySavingsForDownPayment: Double,
    val monthlyOwnershipSpend: Double,
    val totalMonthlyTarget: Double
)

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

fun computeBudgetOverview(
    fuelLogs: List<FuelLog>,
    expenses: List<ExpenseLog>,
    monthlyTotalBudget: Double,
    fuelBudget: Double,
    expensesBudget: Double,
    subcategoryBudgets: Map<ExpenseCategory, Double>,
    monthPrefix: String
): BudgetOverview {
    val fuelSpent = fuelLogs.filter { it.date.startsWith(monthPrefix) }.sumOf { it.totalCost }
    val monthExpenses = expenses.filter { it.date.startsWith(monthPrefix) }
    val expensesSpent = monthExpenses.sumOf { it.cost }
    val subStatuses = ExpenseCategory.entries.map { cat ->
        CategoryBudgetStatus(
            category = cat,
            budget = subcategoryBudgets[cat] ?: 0.0,
            spent = monthExpenses.filter { it.category == cat }.sumOf { it.cost }
        )
    }
    return BudgetOverview(
        monthlyTotalBudget = monthlyTotalBudget,
        fuelBudget = fuelBudget,
        fuelSpent = fuelSpent,
        expensesBudget = expensesBudget,
        expensesSpent = expensesSpent,
        subcategoryStatuses = subStatuses
    )
}

fun planNewVehicleBudget(plan: NewVehicleBudgetPlan): NewVehicleBudgetSummary {
    val upfront = plan.downPayment.coerceAtLeast(0.0)
    val months = plan.horizonMonths.coerceAtLeast(1)
    val monthlySavings = upfront / months
    val monthlyOwnership = plan.monthlyEmi.coerceAtLeast(0.0) +
        plan.monthlyFuel.coerceAtLeast(0.0) +
        plan.monthlyExpenses.coerceAtLeast(0.0)
    return NewVehicleBudgetSummary(
        upfrontNeeded = upfront,
        monthlySavingsForDownPayment = monthlySavings,
        monthlyOwnershipSpend = monthlyOwnership,
        totalMonthlyTarget = monthlyOwnership + monthlySavings
    )
}
