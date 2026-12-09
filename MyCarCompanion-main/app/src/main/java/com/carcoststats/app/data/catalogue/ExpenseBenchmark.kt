package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.model.ExpenseLog

/** How one expense compares with what the person usually pays for the same kind of thing. */
data class CostBenchmark(val typical: Double, val percentDiff: Double)

/**
 * Compares [log] with the average of the person's other expenses in the same category, matching the
 * title too when at least [minSamples] earlier entries share it (an oil change vs other oil changes).
 * Returns null with too little history or when the difference is under [thresholdPercent], so the
 * app only speaks up when it is worth noticing. Claims and zero-cost entries are ignored.
 */
fun costBenchmark(
    log: ExpenseLog,
    all: List<ExpenseLog>,
    minSamples: Int = 3,
    thresholdPercent: Double = 15.0
): CostBenchmark? {
    if (log.cost <= 0) return null
    val others = all.filter { it.id != log.id && it.category == log.category && it.cost > 0 }
    val sameTitle = others.filter { it.title.trim().equals(log.title.trim(), ignoreCase = true) }
    val pool = if (sameTitle.size >= minSamples) sameTitle else others
    if (pool.size < minSamples) return null
    val typical = pool.sumOf { it.cost } / pool.size
    if (typical <= 0) return null
    val diff = (log.cost - typical) / typical * 100.0
    return if (kotlin.math.abs(diff) >= thresholdPercent) CostBenchmark(typical, diff) else null
}
