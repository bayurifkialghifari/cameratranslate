package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordMapperTest {

    @Test
    fun `maps 3_4 portrait image to 9_20 phone screen with center crop`() {
        // Analysis frame is 720x960 (0.75 aspect); screen is 1080x2400 (0.45 aspect).
        // Height fills 2400 (scale = 2.5), so scaledW = 1800, offsetX = -360.
        val center = NormRect(0.5f, 0.5f, 0.5f, 0.5f)
        val mapped = CoordMapper.mapFillCenter(center, imageW = 720, imageH = 960, viewW = 1080f, viewH = 2400f)
        assertEquals(540f, mapped.centerX, 0.5f)
        assertEquals(1200f, mapped.centerY, 0.5f)

        // Right edge of real bubble at x=0.75 maps to 0.75*1800 - 360 = 990 (NOT naive 0.75*1080 = 810!)
        val rightBubble = NormRect(0.70f, 0.25f, 0.78f, 0.55f)
        val rbMapped = CoordMapper.mapFillCenter(rightBubble, 720, 960, 1080f, 2400f)
        assertEquals(900f, rbMapped.left, 0.5f)
        assertEquals(1044f, rbMapped.right, 0.5f)
    }

    @Test
    fun `expands skinny vertical manga bubble width so english wraps naturally`() {
        val skinny = CoordMapper.ViewRect(800f, 400f, 880f, 900f)
        val expanded = CoordMapper.expandForHorizontalText(
            rect = skinny,
            isVerticalSource = true,
            minReadableWidthPx = 300f,
            viewW = 1080f,
            viewH = 2400f,
            padX = 8f,
            padY = 6f,
        )
        assertTrue(expanded.width >= 299f)
        assertTrue(expanded.right <= 1072f)
        assertTrue(expanded.left >= 8f)
    }
}
