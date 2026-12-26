package com.karuhundeveloper.cameratranslate.engine

import kotlin.math.abs

/**
 * Manga / Comic vertical text grouper.
 *
 * Detects tall narrow columns (typical Japanese/Chinese/Korean speech bubbles) and merges
 * adjacent columns in traditional **right-to-left** reading order so the NMT engine receives
 * full coherent sentences instead of disjointed single-column fragments.
 */
object VerticalTextGrouper {

    fun groupVerticalColumns(blocks: List<OcrBlock>): List<OcrBlock> {
        if (blocks.size <= 1) return blocks

        val vertical = ArrayList<OcrBlock>()
        val horizontal = ArrayList<OcrBlock>()

        for (b in blocks) {
            val isTall = b.isVertical || (b.box.height > b.box.width * 1.45f && containsCjk(b.text))
            if (isTall) {
                vertical.add(b.copy(isVertical = true))
            } else {
                horizontal.add(b)
            }
        }

        if (vertical.size <= 1) return blocks

        // Sort right-to-left so Manga speech-bubble columns cluster naturally.
        val sorted = vertical.sortedByDescending { it.box.centerX }
        val visited = BooleanArray(sorted.size)
        val merged = ArrayList<OcrBlock>()

        for (i in sorted.indices) {
            if (visited[i]) continue
            visited[i] = true
            val cluster = ArrayList<OcrBlock>()
            cluster.add(sorted[i])

            var changed = true
            while (changed) {
                changed = false
                for (j in sorted.indices) {
                    if (visited[j]) continue
                    val candidate = sorted[j]
                    if (cluster.any { isAdjacentColumn(it.box, candidate.box) }) {
                        visited[j] = true
                        cluster.add(candidate)
                        changed = true
                    }
                }
            }

            if (cluster.size == 1) {
                merged.add(cluster[0])
            } else {
                val ordered = cluster.sortedByDescending { it.box.centerX }
                val combinedText = ordered.joinToString("") { it.text.replace("\n", "").trim() }
                var unionBox = ordered[0].box
                for (k in 1 until ordered.size) unionBox = unionBox.union(ordered[k].box)
                merged.add(OcrBlock(text = combinedText, box = unionBox, isVertical = true))
            }
        }

        return horizontal + merged
    }

    private fun isAdjacentColumn(a: NormRect, b: NormRect): Boolean {
        val avgWidth = (a.width + b.width) * 0.5f
        val horizontalGap = maxOf(0f, maxOf(a.left - b.right, b.left - a.right))
        val verticalOverlap = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
        val minHeight = minOf(a.height, b.height).coerceAtLeast(1e-4f)
        val verticalAligned = verticalOverlap / minHeight > 0.35f ||
            abs(a.top - b.top) < minHeight * 0.4f
        return horizontalGap <= avgWidth * 1.45f && verticalAligned
    }

    fun containsCjk(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code in 0x3040..0x30FF || // Hiragana + Katakana
                code in 0x4E00..0x9FFF || // CJK Unified Ideographs
                code in 0xAC00..0xD7AF || // Hangul Syllables
                code in 0x3130..0x318F    // Hangul Compat Jamo
            ) {
                return true
            }
        }
        return false
    }
}
