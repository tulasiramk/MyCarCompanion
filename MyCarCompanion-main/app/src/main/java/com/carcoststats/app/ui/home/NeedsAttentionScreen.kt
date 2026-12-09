package com.carcoststats.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.domain.costs.groupAttentionBySeverity
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.semanticColors

@Composable
fun NeedsAttentionScreen(
    state: CarCostDataState,
    onOpenAttention: (AttentionKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val attention = remember(state) { state.attentionItems() }
    val groups = remember(attention) { groupAttentionBySeverity(attention) }
    val sem = MaterialTheme.semanticColors

    if (groups.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = sem.healthy,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    stringResource(R.string.attention_all_clear),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(horizontal = AppSpacing.ScreenHorizontal),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
        ) {
            groups.forEach { (severity, items) ->
                val tone = when (severity) {
                    AttentionSeverity.OVERDUE -> SemanticTone.CRITICAL
                    AttentionSeverity.DUE_SOON -> SemanticTone.WARNING
                    AttentionSeverity.UPCOMING -> SemanticTone.ACCENT
                }
                item(key = "hdr-${severity.name}") {
                    val groupTitle = when (severity) {
                        AttentionSeverity.OVERDUE -> stringResource(R.string.home_overdue)
                        AttentionSeverity.DUE_SOON -> stringResource(R.string.home_due_soon)
                        AttentionSeverity.UPCOMING -> stringResource(R.string.timeline_upcoming)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(text = "$groupTitle (${items.size})", tone = tone)
                    }
                }
                items(items, key = { "${severity.name}-${it.kind.name}-${it.title}-${it.detail}" }) { item ->
                    val badgeBg = when (severity) {
                        AttentionSeverity.OVERDUE -> sem.criticalContainer
                        AttentionSeverity.DUE_SOON -> sem.warningContainer
                        AttentionSeverity.UPCOMING -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val badgeTint = when (severity) {
                        AttentionSeverity.OVERDUE -> sem.critical
                        AttentionSeverity.DUE_SOON -> sem.warning
                        AttentionSeverity.UPCOMING -> MaterialTheme.colorScheme.primary
                    }
                    val kindLabel = stringResource(
                        when (item.kind) {
                            AttentionKind.REMINDER -> R.string.attention_kind_reminder
                            AttentionKind.MAINTENANCE -> R.string.attention_kind_maintenance
                            AttentionKind.DOCUMENT -> R.string.attention_kind_document
                            AttentionKind.INSURANCE -> R.string.attention_kind_insurance
                        }
                    )
                    FlatCard(modifier = Modifier.fillMaxWidth().clickable { onOpenAttention(item.kind) }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    kindIcon(item.kind),
                                    contentDescription = kindLabel,
                                    tint = badgeTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val subtitle = listOf(kindLabel, item.detail).filter { it.isNotBlank() }.joinToString(" \u2022 ")
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun kindIcon(kind: AttentionKind): ImageVector = when (kind) {
    AttentionKind.REMINDER -> Icons.Default.NotificationsActive
    AttentionKind.MAINTENANCE -> Icons.Default.Build
    AttentionKind.DOCUMENT -> Icons.Default.Description
    AttentionKind.INSURANCE -> Icons.Default.VerifiedUser
}
