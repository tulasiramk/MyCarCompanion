package com.carcoststats.app.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.FuelSortOrder
import com.carcoststats.app.data.model.SortOrder

@Composable
fun LogFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    range: DateRange,
    onRangeChange: (DateRange) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    searchExpanded: Boolean = true,
    filtersExpanded: Boolean = true,
    onToggleFilters: (() -> Unit)? = null,
    activeFilterCount: Int = if (range != DateRange.ALL) 1 else 0,
    sortControl: (@Composable () -> Unit)? = null,
    extraFilterContent: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (searchExpanded || query.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(placeholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.common_clear_search))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (onToggleFilters != null || sortControl != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleFilters != null) {
                    FilterChip(
                        selected = filtersExpanded || activeFilterCount > 0,
                        onClick = onToggleFilters,
                        leadingIcon = {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                if (filtersExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = {
                            Text(
                                if (activeFilterCount > 0) stringResource(R.string.filter_filters_count, activeFilterCount)
                                else stringResource(R.string.filter_filters)
                            )
                        }
                    )
                } else {
                    Box(modifier = Modifier.weight(1f))
                }
                sortControl?.invoke()
            }
        }
        AnimatedVisibility(visible = filtersExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                extraFilterContent?.invoke()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateRange.entries.forEach { r ->
                        FilterChip(selected = range == r, onClick = { onRangeChange(r) }, label = { Text(r.displayLabel()) })
                    }
                }
            }
        }
    }
}

@Composable
fun <T> SortMenuButton(
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(R.string.sort_label)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(labelOf(option)) },
                    trailingIcon = {
                        if (option == selected) {
                            Icon(Icons.Default.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun DateRange.displayLabel(): String = stringResource(
    when (this) {
        DateRange.ALL -> R.string.range_all_time
        DateRange.DAYS_30 -> R.string.range_30_days
        DateRange.MONTHS_3 -> R.string.range_3_months
        DateRange.THIS_YEAR -> R.string.range_this_year
        DateRange.LAST_YEAR -> R.string.range_last_year
    }
)

@Composable
fun SortOrder.displayLabel(): String = stringResource(
    when (this) {
        SortOrder.NEWEST -> R.string.sort_newest
        SortOrder.OLDEST -> R.string.sort_oldest
        SortOrder.HIGHEST_COST -> R.string.sort_highest_cost
        SortOrder.LOWEST_COST -> R.string.sort_lowest_cost
    }
)

@Composable
fun CostSortOrder.displayLabel(): String = when (this) {
    CostSortOrder.BY_CATEGORY -> stringResource(R.string.sort_by_category)
    else -> base!!.displayLabel()
}

@Composable
fun FuelSortOrder.displayLabel(): String = when (this) {
    FuelSortOrder.PRICE_PER_LITRE -> {
        val unit = DisplayUnits.fuelType.quantityUnit
        if (unit == "L") stringResource(R.string.sort_price_per_litre)
        else stringResource(R.string.sort_price_per_unit, unit)
    }
    else -> base!!.displayLabel()
}
