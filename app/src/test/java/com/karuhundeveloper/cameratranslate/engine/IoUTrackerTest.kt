package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IoUTrackerTest {

    @Test
    fun `matches slightly shifted box and reuses cached translation`() {
        val tracker = IoUTracker()
        val firstBox = NormRect(0.10f, 0.20f, 0.50f, 0.30f)
        val (m1, s1) = tracker.match(listOf(OcrBlock("ラーメン ¥1,200", firstBox)))
        assertEquals(1, m1.size)
        assertTrue(s1.isEmpty())
        assertNull(m1[0].reuseTranslation)

        tracker.commit(
            listOf(
                TrackedBlock(
                    id = m1[0].id,
                    text = "ラーメン ¥1,200",
                    translatedText = "Ramen ¥1,200",
                    displayText = "Ramen Rp126.200",
                    box = firstBox,
                    bgArgb = 0xFFFFFFFF.toInt(),
                    inkArgb = 0xFF111318.toInt(),
                    isTranslated = true,
                    isVertical = false,
                    conversions = emptyList(),
                ),
            ),
        )

        val shiftedBox = NormRect(0.11f, 0.205f, 0.51f, 0.305f)
        val (m2, _) = tracker.match(listOf(OcrBlock("ラーメン ¥1,200", shiftedBox)))
        assertEquals(m1[0].id, m2[0].id)
        assertNotNull(m2[0].reuseTranslation)
        assertEquals("Ramen ¥1,200", m2[0].reuseTranslation)
        assertTrue(m2[0].wasReusedTranslated)
        // Smoothed box stays between previous and shifted position.
        assertTrue(m2[0].smoothedBox.left in 0.10f..0.11f)
    }

    @Test
    fun `retains unseen track briefly for anti-flicker hysteresis`() {
        val tracker = IoUTracker(maxMissedFrames = 2)
        val box = NormRect(0.2f, 0.2f, 0.6f, 0.3f)
        tracker.commit(
            listOf(
                TrackedBlock(
                    id = 7L,
                    text = "Hello",
                    translatedText = "Halo",
                    displayText = "Halo",
                    box = box,
                    bgArgb = 0xFF000000.toInt(),
                    inkArgb = 0xFFFFFFFF.toInt(),
                    isTranslated = true,
                    isVertical = false,
                    conversions = emptyList(),
                    missedFrames = 0,
                ),
            ),
        )

        // Missed frame 1 -> retained
        val (_, stale1) = tracker.match(emptyList())
        assertEquals(1, stale1.size)
        assertEquals(1, stale1[0].missedFrames)
        tracker.commit(stale1)

        // Missed frame 2 -> retained
        val (_, stale2) = tracker.match(emptyList())
        assertEquals(1, stale2.size)
        assertEquals(2, stale2[0].missedFrames)
        tracker.commit(stale2)

        // Missed frame 3 -> dropped
        val (_, stale3) = tracker.match(emptyList())
        assertTrue(stale3.isEmpty())
    }
}
