package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTextGrouperTest {

    @Test
    fun `merges adjacent vertical japanese columns right to left`() {
        val rightCol = OcrBlock("これは", NormRect(0.60f, 0.20f, 0.66f, 0.50f), isVertical = true)
        val leftCol = OcrBlock("テストです", NormRect(0.51f, 0.20f, 0.57f, 0.52f), isVertical = true)
        val distant = OcrBlock("Title", NormRect(0.10f, 0.80f, 0.40f, 0.85f), isVertical = false)

        val result = VerticalTextGrouper.groupVerticalColumns(listOf(leftCol, rightCol, distant))
        assertEquals(2, result.size)
        val merged = result.first { it.isVertical }
        assertEquals("これはテストです", merged.text)
        assertEquals(0.51f, merged.box.left, 0.001f)
        assertEquals(0.66f, merged.box.right, 0.001f)
    }

    @Test
    fun `detects cjk characters accurately`() {
        assertTrue(VerticalTextGrouper.containsCjk("日本語"))
        assertTrue(VerticalTextGrouper.containsCjk("안녕하세요"))
        assertTrue(VerticalTextGrouper.containsCjk("中文"))
        assertTrue(!VerticalTextGrouper.containsCjk("Hello World"))
    }
}
