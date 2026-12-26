package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IoUTrackerTest {

    @Test
    fun `locks translation through minor ocr punctuation and char jitter`() {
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
                    conversions = listOf(ConvertedValue("¥1,200", "Rp126.200", true)),
                ),
            ),
        )

        // Slight box shift + punctuation/whitespace OCR wobble -> MUST keep locked translation & FX!
        val shiftedBox = NormRect(0.11f, 0.205f, 0.51f, 0.305f)
        val (m2, _) = tracker.match(listOf(OcrBlock("ラーメン¥1.200.", shiftedBox)))
        assertEquals(m1[0].id, m2[0].id)
        assertEquals("Ramen ¥1,200", m2[0].reuseTranslation)
        assertEquals("Ramen Rp126.200", m2[0].reuseDisplayText)
        assertEquals(1, m2[0].reuseConversions?.size)
        assertTrue(m2[0].wasReusedTranslated)
    }

    @Test
    fun `requires confirmation frames before switching to genuinely different text`() {
        val tracker = IoUTracker(switchConfirmFrames = 2)
        val box = NormRect(0.1f, 0.2f, 0.6f, 0.3f)
        tracker.commit(
            listOf(
                TrackedBlock(
                    id = 1L,
                    text = "Welcome to Tokyo",
                    translatedText = "Selamat datang di Tokyo",
                    displayText = "Selamat datang di Tokyo",
                    box = box,
                    bgArgb = 0xFFFFFFFF.toInt(),
                    inkArgb = 0xFF111318.toInt(),
                    isTranslated = true,
                    isVertical = false,
                    conversions = emptyList(),
                ),
            ),
        )

        // Single glitch frame -> holds previous translation & marks pending
        val (m1, _) = tracker.match(listOf(OcrBlock("Order fried noodles", box)))
        assertTrue(m1[0].wasReusedTranslated)
        assertEquals("Selamat datang di Tokyo", m1[0].reuseDisplayText)
        assertNotNull(m1[0].pendingText)
        tracker.commit(
            listOf(
                TrackedBlock(1L, m1[0].raw.text, "Selamat datang di Tokyo", "Selamat datang di Tokyo", box, 0, 0, true, false, emptyList()),
            ),
            mapOf(1L to (m1[0].pendingText to m1[0].pendingCount)),
        )

        // Second consecutive confirmation frame -> switches cleanly
        val (m2, _) = tracker.match(listOf(OcrBlock("Order fried noodles", box)))
        assertTrue(!m2[0].wasReusedTranslated)
        assertNull(m2[0].reuseTranslation)
    }

    @Test
    fun `preserves displayText and conversions during hysteresis hold`() {
        val tracker = IoUTracker(maxMissedFrames = 2)
        val box = NormRect(0.2f, 0.2f, 0.6f, 0.3f)
        val fx = listOf(ConvertedValue("¥1,000", "Rp105.000", true))
        tracker.commit(
            listOf(
                TrackedBlock(
                    id = 7L,
                    text = "¥1,000",
                    translatedText = "¥1,000",
                    displayText = "Rp105.000",
                    box = box,
                    bgArgb = 0xFF000000.toInt(),
                    inkArgb = 0xFFFFFFFF.toInt(),
                    isTranslated = true,
                    isVertical = false,
                    conversions = fx,
                    missedFrames = 0,
                ),
            ),
        )

        val (_, stale1) = tracker.match(emptyList())
        assertEquals(1, stale1.size)
        assertEquals("Rp105.000", stale1[0].displayText)
        assertEquals(1, stale1[0].conversions.size)
        tracker.commit(stale1)

        val (_, stale2) = tracker.match(emptyList())
        assertEquals(1, stale2.size)
        assertEquals("Rp105.000", stale2[0].displayText)
        tracker.commit(stale2)

        val (_, stale3) = tracker.match(emptyList())
        assertTrue(stale3.isEmpty())
    }

    @Test
    fun `prevents small nested fragment from spawning duplicate box over big bubble`() {
        val tracker = IoUTracker()
        val bigBox = NormRect(0.60f, 0.20f, 0.85f, 0.55f)
        tracker.commit(
            listOf(
                TrackedBlock(
                    id = 10L,
                    text = "うむ ま 当時はそれこそ蛮族みたいな",
                    translatedText = "Well, at that time they were like barbarians",
                    displayText = "Well, at that time they were like barbarians",
                    box = bigBox,
                    bgArgb = 0xFFFFFFFF.toInt(),
                    inkArgb = 0xFF111318.toInt(),
                    isTranslated = true,
                    isVertical = true,
                    conversions = emptyList(),
                ),
            ),
        )

        val tinySubBox = NormRect(0.66f, 0.26f, 0.72f, 0.44f)
        val (matches, stale) = tracker.match(listOf(OcrBlock("蛮族", tinySubBox, isVertical = true)))
        assertEquals(1, matches.size)
        assertTrue(stale.isEmpty())
        assertEquals(10L, matches[0].id)
        assertEquals(bigBox, matches[0].smoothedBox)
        assertEquals("Well, at that time they were like barbarians", matches[0].reuseDisplayText)
    }

    @Test
    fun `suppresses overlapping stale track when larger active box takes over`() {
        val tracker = IoUTracker()
        val smallOld = NormRect(0.20f, 0.30f, 0.30f, 0.45f)
        tracker.commit(
            listOf(
                TrackedBlock(1L, "ワシ", "I", "I", smallOld, 0, 0, true, true, emptyList()),
            ),
        )

        val bigNew = NormRect(0.18f, 0.25f, 0.40f, 0.55f)
        val (matches, stale) = tracker.match(listOf(OcrBlock("ワシもよく乱暴されたものじゃ", bigNew, isVertical = true)))
        assertEquals(1, matches.size)
        assertTrue("Stale track overlapping active box must be dropped", stale.isEmpty())
    }

    @Test
    fun `suppresses duplicate nested ocr boxes within same frame`() {
        val big = OcrBlock("Full speech bubble text", NormRect(0.10f, 0.10f, 0.40f, 0.40f))
        val inner = OcrBlock("bubble", NormRect(0.15f, 0.18f, 0.28f, 0.26f))
        val separate = OcrBlock("Other bubble", NormRect(0.60f, 0.50f, 0.85f, 0.70f))

        val clean = IoUTracker.suppressOverlaps(listOf(inner, big, separate))
        assertEquals(2, clean.size)
        assertTrue(clean.any { it.text == "Full speech bubble text" })
        assertTrue(clean.any { it.text == "Other bubble" })
    }
}
