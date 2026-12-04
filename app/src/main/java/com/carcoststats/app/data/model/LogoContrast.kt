package com.carcoststats.app.data.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Contrast helpers for the maker logos (pure Kotlin, so they can be unit-tested on the JVM).
 * Many logos are black or very dark artwork on a transparent background: invisible on a dark theme.
 */
object LogoContrast {
    /** Surface colour the logos are judged against (the darkest surface the app or Android Auto draws). */
    const val DARK_SURFACE: Int = 0xFF121212.toInt()
    const val MIN_CONTRAST = 3.0

    private fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** WCAG relative luminance (0 = black, 1 = white) of an ARGB colour; alpha is ignored. */
    fun relativeLuminance(argb: Int): Double =
        0.2126 * channel((argb shr 16) and 0xFF) + 0.7152 * channel((argb shr 8) and 0xFF) + 0.0722 * channel(argb and 0xFF)

    fun contrastRatio(l1: Double, l2: Double): Double = (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)

    /**
     * True when the visible part of a logo (pixels with alpha above 128) is too dark to see on
     * [surfaceArgb]. Coloured logos such as a bright red one stay false; black, grey and dark navy are true.
     */
    fun needsLightBacking(pixels: IntArray, surfaceArgb: Int = DARK_SURFACE): Boolean {
        var sum = 0.0
        var n = 0
        for (p in pixels) {
            if (((p ushr 24) and 0xFF) > 128) {
                sum += relativeLuminance(p)
                n++
            }
        }
        if (n == 0) return false
        return contrastRatio(sum / n, relativeLuminance(surfaceArgb)) < MIN_CONTRAST
    }

    private const val WHITE = 0xFFFFFFFFL
    private const val NEAR_BLACK = 0xFF1A1A1AL

    /** White or near-black lettering, whichever reads better on [backgroundArgb]. */
    fun letterColor(backgroundArgb: Int): Long {
        val bg = relativeLuminance(backgroundArgb)
        val onWhite = contrastRatio(bg, 1.0)
        val onDark = contrastRatio(bg, relativeLuminance(NEAR_BLACK.toInt()))
        return if (onWhite >= onDark) WHITE else NEAR_BLACK
    }

    /** True when the badge fill itself is too dark against [DARK_SURFACE] and benefits from a light border. */
    fun needsBadgeBorderOnDark(backgroundArgb: Int, surfaceArgb: Int = DARK_SURFACE): Boolean =
        contrastRatio(relativeLuminance(backgroundArgb), relativeLuminance(surfaceArgb)) < MIN_CONTRAST
}
