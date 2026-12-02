package com.carcoststats.app.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window width breakpoints aligned with Material 3 adaptive layout guidance:
 * - COMPACT: phones in portrait (< 600dp)
 * - MEDIUM: foldables / small tablets (600dp .. 839dp)
 * - EXPANDED: tablets / desktop windows (>= 840dp)
 */
enum class AdaptiveWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

fun adaptiveWidthClass(maxWidth: Dp): AdaptiveWidthClass = when {
    maxWidth >= 840.dp -> AdaptiveWidthClass.EXPANDED
    maxWidth >= 600.dp -> AdaptiveWidthClass.MEDIUM
    else -> AdaptiveWidthClass.COMPACT
}

fun adaptiveMaxContentWidth(widthClass: AdaptiveWidthClass): Dp = when (widthClass) {
    AdaptiveWidthClass.COMPACT -> 720.dp
    AdaptiveWidthClass.MEDIUM -> 840.dp
    AdaptiveWidthClass.EXPANDED -> 1160.dp
}

val LocalAdaptiveWidthClass = staticCompositionLocalOf { AdaptiveWidthClass.COMPACT }

/**
 * Renders [left] and [right] side-by-side on medium/expanded screens and stacked vertically
 * on compact screens, keeping card proportions balanced without stretched single-column rows.
 */
@Composable
fun AdaptiveTwoColumn(
    useTwoColumns: Boolean,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit
) {
    if (useTwoColumns) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            Box(modifier = Modifier.weight(1f)) { left() }
            Box(modifier = Modifier.weight(1f)) { right() }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            left()
            right()
        }
    }
}
