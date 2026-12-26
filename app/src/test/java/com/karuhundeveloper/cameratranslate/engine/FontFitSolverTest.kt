package com.karuhundeveloper.cameratranslate.engine

import org.junit.Assert.assertTrue
import org.junit.Test

class FontFitSolverTest {

    @Test
    fun `shrinks font and wraps text to fit compact bounding box`() {
        val shortFit = FontFitSolver.fit("Rp125k", boxWidthPx = 300f, boxHeightPx = 80f)
        val longFit = FontFitSolver.fit(
            "Ramen kuah pedas spesial dengan telur rebus setengah matang Rp125.000",
            boxWidthPx = 300f,
            boxHeightPx = 80f,
        )
        assertTrue(shortFit.fontSizePx > longFit.fontSizePx)
        assertTrue(longFit.lines.size >= 2)
    }

    @Test
    fun `handles empty string safely`() {
        val empty = FontFitSolver.fit("   ", boxWidthPx = 100f, boxHeightPx = 40f)
        assertTrue(empty.lines.isEmpty())
    }
}
