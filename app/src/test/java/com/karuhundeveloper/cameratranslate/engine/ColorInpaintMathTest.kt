package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorInpaintMathTest {

    @Test
    fun `picks dark ink on bright white menu background`() {
        val samples = IntArray(20) { 0xFFF8F8F6.toInt() }
        val bg = ColorInpaintMath.estimateBackgroundArgb(samples)
        val ink = ColorInpaintMath.pickContrastInk(bg)
        assertEquals(ColorInpaintMath.INK_DARK_ARGB, ink)
    }

    @Test
    fun `picks light ink on dark game ui background and trims outliers`() {
        val samples = IntArray(20) { idx ->
            if (idx == 0) 0xFFFFFFFF.toInt() else 0xFF141820.toInt()
        }
        val bg = ColorInpaintMath.estimateBackgroundArgb(samples)
        val ink = ColorInpaintMath.pickContrastInk(bg)
        assertEquals(ColorInpaintMath.INK_LIGHT_ARGB, ink)
        val r = (bg shr 16) and 0xFF
        assertTrue(r < 40)
    }
}
