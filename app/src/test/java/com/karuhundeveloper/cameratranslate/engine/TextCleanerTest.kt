package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCleanerTest {

    @Test
    fun `joins japanese lines without extra spaces`() {
        val raw = "今日の\nおすすめラーメンは\n¥1,200です"
        assertEquals("今日のおすすめラーメンは¥1,200です", TextCleaner.normalizeForNmt(raw, LangCode.JA))
    }

    @Test
    fun `joins english lines and dehyphenates wrapped words`() {
        val raw = "Instant off-\nline camera\ntranslation"
        assertEquals("Instant offline camera translation", TextCleaner.normalizeForNmt(raw, LangCode.EN))
    }

    @Test
    fun `filters status bar chrome on digital screenshots`() {
        assertTrue(TextCleaner.isNoiseBlock("3:18 PM", NormRect(0.05f, 0.01f, 0.2f, 0.03f), isDigitalScreen = true))
        assertTrue(TextCleaner.isNoiseBlock("6.0KB/s", NormRect(0.2f, 0.01f, 0.35f, 0.03f), isDigitalScreen = true))
        assertTrue(TextCleaner.isNoiseBlock("•", NormRect(0.4f, 0.4f, 0.42f, 0.42f), isDigitalScreen = true))
        assertTrue(TextCleaner.isNoiseBlock("O", NormRect(0.4f, 0.4f, 0.42f, 0.42f), isDigitalScreen = true))
    }

    @Test
    fun `keeps real prices and single kanji buttons`() {
        assertFalse(TextCleaner.isNoiseBlock("¥1,200", NormRect(0.2f, 0.4f, 0.4f, 0.45f), isDigitalScreen = true))
        assertFalse(TextCleaner.isNoiseBlock("開", NormRect(0.5f, 0.5f, 0.53f, 0.53f), isDigitalScreen = true))
        assertFalse(TextCleaner.isNoiseBlock("Settings", NormRect(0.1f, 0.2f, 0.4f, 0.25f), isDigitalScreen = true))
    }

    @Test
    fun `skips english ui clutter when source language is japanese`() {
        assertFalse(TextCleaner.matchesSourceOrConvertible("Reddit", LangCode.JA, true, true))
        assertFalse(TextCleaner.matchesSourceOrConvertible("Share", LangCode.JA, true, true))
        assertFalse(TextCleaner.matchesSourceOrConvertible("12/26/2026", LangCode.JA, true, true))
        assertTrue(TextCleaner.matchesSourceOrConvertible("ワシもよく", LangCode.JA, true, true))
        assertTrue(TextCleaner.matchesSourceOrConvertible("¥1,200", LangCode.JA, true, true))
        assertTrue(TextCleaner.matchesSourceOrConvertible("Reddit", LangCode.EN, true, true))
    }
}
