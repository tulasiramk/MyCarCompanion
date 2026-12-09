package com.carcoststats.app.ui.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.carcoststats.app.R
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.trips.tripChoices

/**
 * "Trip" chips shown on every add-entry form: No trip, then the ongoing and most recent trips.
 * Draws nothing when there are no trips, so people who never use trips never see it.
 * [selectedTripId] 0 means no trip.
 */
@Composable
fun TripChipRow(
    trips: List<Trip>,
    selectedTripId: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (trips.isEmpty()) return
    val choices = remember(trips, selectedTripId) {
        val base = tripChoices(trips, 4)
        // A chosen trip that is not among the recent ones must still be visible and selected
        if (selectedTripId > 0L && base.none { it.id == selectedTripId }) {
            trips.firstOrNull { it.id == selectedTripId }?.let { listOf(it) + base.take(3) } ?: base
        } else base
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.common_part_of_trip), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = selectedTripId == 0L, onClick = { onSelect(0L) }, label = { Text(stringResource(R.string.common_no_trip)) })
            choices.forEach { t ->
                FilterChip(
                    selected = selectedTripId == t.id,
                    onClick = { onSelect(t.id) },
                    label = { Text(if (t.endDate.isBlank()) stringResource(R.string.common_trip_ongoing, t.name) else t.name, maxLines = 1) }
                )
            }
        }
    }
}
