package com.carcoststats.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoContrastTest {
    private fun solid(argb: Long, count: Int = 64) = IntArray(count) { argb.toInt() }

    @Test fun blackLogoNeedsBacking() = assertTrue(LogoContrast.needsLightBacking(solid(0xFF000000)))
    @Test fun darkNavyNeedsBacking() = assertTrue(LogoContrast.needsLightBacking(solid(0xFF001E50)))
    @Test fun darkGreyNeedsBacking() = assertTrue(LogoContrast.needsLightBacking(solid(0xFF222222)))
    @Test fun whiteLogoIsFine() = assertFalse(LogoContrast.needsLightBacking(solid(0xFFFFFFFF)))
    @Test fun brightRedIsFine() = assertFalse(LogoContrast.needsLightBacking(solid(0xFFEB0A1E)))
    @Test fun transparentIsIgnored() = assertFalse(LogoContrast.needsLightBacking(solid(0x00000000)))

    @Test fun transparentPixelsDoNotDiluteBlackArtwork() {
        val mixed = IntArray(100) { if (it < 90) 0x00FFFFFF else 0xFF000000.toInt() }
        assertTrue(LogoContrast.needsLightBacking(mixed))
    }

    @Test fun lightSurfaceNeverNeedsBackingForBlack() =
        assertFalse(LogoContrast.needsLightBacking(solid(0xFF000000), surfaceArgb = 0xFFFFFFFF.toInt()))

    @Test fun letterColorPicksReadableText() {
        assertEquals(0xFFFFFFFFL, LogoContrast.letterColor(0xFF002C5F.toInt()))   // Hyundai blue -> white
        assertEquals(0xFF1A1A1AL, LogoContrast.letterColor(0xFFEFDF00.toInt()))   // Renault yellow -> dark
        assertEquals(0xFF1A1A1AL, LogoContrast.letterColor(0xFFC9A227.toInt()))   // Chevrolet gold -> dark
    }

    @Test fun allBrandBadgesMeetWcagAaTextContrastAndDarkSurfaceCheck() {
        VehicleBrands.all.forEach { brand ->
            val bg = brand.colorHex.toInt()
            val fg = LogoContrast.letterColor(bg).toInt()
            val ratio = LogoContrast.contrastRatio(
                LogoContrast.relativeLuminance(bg),
                LogoContrast.relativeLuminance(fg)
            )
            assertTrue("${brand.display} badge text contrast $ratio < 4.5", ratio >= 4.5)
        }
        assertTrue(LogoContrast.needsBadgeBorderOnDark(0xFF001E50.toInt()))
        assertFalse(LogoContrast.needsBadgeBorderOnDark(0xFFEB0A1E.toInt()))
    }
}
