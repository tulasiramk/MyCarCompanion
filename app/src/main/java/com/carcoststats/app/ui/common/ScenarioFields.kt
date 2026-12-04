package com.carcoststats.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.domain.depreciation.SCENARIO_ADJUST_MAX
import com.carcoststats.app.domain.depreciation.SCENARIO_ADJUST_MIN

/** Result of reading the three resale scenario fields: either the values or a message for the person. */
data class ScenarioParse(val values: Triple<Double, Double, Double>?, val error: String?)

/** "+5%", "0%" or "-5%": scenario adjustments are shown with their sign. */
fun formatSignedPercent(v: Double): String {
    val text = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    return if (v > 0.0) "+$text%" else "$text%"
}

/** Keeps digits, one decimal point and a leading sign, so negative adjustments can be typed. */
private fun signedFilter(raw: String): String {
    val sign = if (raw.startsWith("-")) "-" else if (raw.startsWith("+")) "+" else ""
    val rest = raw.removePrefix("-").removePrefix("+")
    var dot = false
    val body = rest.filter { ch ->
        if (ch.isDigit()) true else if (ch == '.' && !dot) { dot = true; true } else false
    }
    return sign + body
}

/** Reads Conservative / Average / Optimistic; they must be within ±50% and in ascending order. */
fun parseScenarioAdjustments(conservative: String, average: String, optimistic: String): ScenarioParse {
    val c = conservative.trim().toDoubleOrNull()
    val a = average.trim().toDoubleOrNull()
    val o = optimistic.trim().toDoubleOrNull()
    val range = SCENARIO_ADJUST_MIN..SCENARIO_ADJUST_MAX
    return when {
        c == null || a == null || o == null || c !in range || a !in range || o !in range ->
            ScenarioParse(null, "Resale scenarios must be numbers between -50 and +50 (%).")
        c > a || a > o ->
            ScenarioParse(null, "Resale scenarios must go from Conservative (lowest) to Average to Optimistic (highest).")
        else -> ScenarioParse(Triple(c, a, o), null)
    }
}

/** The three scenario inputs in one row (defaults -5 / 0 / +5). */
@Composable
fun ScenarioAdjustFields(
    conservative: String,
    average: String,
    optimistic: String,
    onConservative: (String) -> Unit,
    onAverage: (String) -> Unit,
    onOptimistic: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    @Composable
    fun field(label: String, value: String, onChange: (String) -> Unit, m: Modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(signedFilter(it)) },
            label = { Text(label, maxLines = 1) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            singleLine = true,
            modifier = m
        )
    }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        field("Conservative %", conservative, onConservative, Modifier.weight(1f))
        field("Average %", average, onAverage, Modifier.weight(1f))
        field("Optimistic %", optimistic, onOptimistic, Modifier.weight(1f))
    }
}
