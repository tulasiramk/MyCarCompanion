package com.carcoststats.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.VehicleCostStandard
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary

private enum class CellKind {
    INCLUDED, EXCLUDED, OPTIONAL, OPTIONAL_INCLUDED, CASH_FLOW, DEDUCT, IN_DEPRECIATION
}

private data class ClassificationRow(
    val category: String,
    val running: CellKind,
    val netOwnership: CellKind,
    val tco: CellKind,
    val trueCost: CellKind
)

private val GUIDE_ROWS = listOf(
    ClassificationRow("Fuel", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Maintenance", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Periodic Service", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Repairs", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Spare Parts", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Purchase Cost", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.EXCLUDED, CellKind.EXCLUDED),
    ClassificationRow("Depreciation", CellKind.EXCLUDED, CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Loan Principal", CellKind.EXCLUDED, CellKind.CASH_FLOW, CellKind.EXCLUDED, CellKind.EXCLUDED),
    ClassificationRow("Loan Interest", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Insurance", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Road Tax", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Registration", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Parking", CellKind.OPTIONAL, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Tolls", CellKind.OPTIONAL, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Accessories", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Resale Value", CellKind.EXCLUDED, CellKind.DEDUCT, CellKind.IN_DEPRECIATION, CellKind.IN_DEPRECIATION),
    ClassificationRow("Opportunity Cost of Capital", CellKind.EXCLUDED, CellKind.EXCLUDED, CellKind.EXCLUDED, CellKind.OPTIONAL_INCLUDED)
)

@Composable
fun CostClassificationGuideCard(modifier: Modifier = Modifier) {
    var showDefinitions by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Cost Classification Guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "How every expense is grouped across the four standard cost metrics without double-counting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Collapsible explanation of the four financial metrics
            Surface(
                onClick = { showDefinitions = !showDefinitions },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Metric definitions & formulas",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            if (showDefinitions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showDefinitions) "Collapse" else "Expand"
                        )
                    }
                    if (showDefinitions) {
                        VehicleCostStandard.DEFINITIONS.forEach { def ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(def.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(def.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(def.formula, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }

            // Comparison table: fixed Expense Category column + horizontally scrollable metric columns
            Row(modifier = Modifier.fillMaxWidth()) {
                // Sticky left column: Expense Category
                Column(modifier = Modifier.width(142.dp)) {
                    TableHeaderCell("Expense Category", TextAlign.Start)
                    HorizontalDivider()
                    GUIDE_ROWS.forEachIndexed { idx, row ->
                        val rowBg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                row.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }

                // Horizontally scrollable metric columns
                Row(modifier = Modifier.weight(1f).horizontalScroll(scrollState)) {
                    Column {
                        Row {
                            TableHeaderCell("Running Cost", TextAlign.Center, Modifier.width(104.dp))
                            TableHeaderCell("Net Ownership Cost", TextAlign.Center, Modifier.width(126.dp))
                            TableHeaderCell("TCO", TextAlign.Center, Modifier.width(128.dp))
                            TableHeaderCell("True Cost", TextAlign.Center, Modifier.width(128.dp))
                        }
                        HorizontalDivider()
                        GUIDE_ROWS.forEachIndexed { idx, row ->
                            val rowBg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent
                            Row(modifier = Modifier.background(rowBg)) {
                                GuideStatusCell(row.running, Modifier.width(104.dp))
                                GuideStatusCell(row.netOwnership, Modifier.width(126.dp))
                                GuideStatusCell(row.tco, Modifier.width(128.dp))
                                GuideStatusCell(row.trueCost, Modifier.width(128.dp))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, align: TextAlign, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            textAlign = align,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GuideStatusCell(kind: CellKind, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        when (kind) {
            CellKind.INCLUDED -> Text(
                "✓",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TealSecondary
            )
            CellKind.EXCLUDED -> Text(
                "–",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
            CellKind.OPTIONAL -> PillText("Optional", AmberAccent)
            CellKind.OPTIONAL_INCLUDED -> PillText("Optional ✓", AmberAccent)
            CellKind.CASH_FLOW -> PillText("Cash Flow Only", MaterialTheme.colorScheme.primary)
            CellKind.DEDUCT -> PillText("Deduct", MaterialTheme.colorScheme.error)
            CellKind.IN_DEPRECIATION -> Text(
                "In Depreciation",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PillText(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            textAlign = TextAlign.Center
        )
    }
}
