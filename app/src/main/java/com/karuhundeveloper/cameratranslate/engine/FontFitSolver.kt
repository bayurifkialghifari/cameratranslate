package com.karuhundeveloper.cameratranslate.engine

/**
 * Pure-Kotlin box-constrained typography fitter.
 * Performs binary search over font size + greedy word wrapping so translated text stays
 * legible and cleanly contained inside the original bounding box.
 */
object FontFitSolver {

    data class FitResult(
        val fontSizePx: Float,
        val lines: List<String>,
        val lineHeightPx: Float,
    )

    fun fit(
        text: String,
        boxWidthPx: Float,
        boxHeightPx: Float,
        minFontPx: Float = 11f,
        maxFontPx: Float = 48f,
        lineSpacingMultiplier: Float = 1.18f,
        charWidthRatio: Float = 0.54f,
    ): FitResult {
        val clean = text.trim()
        if (clean.isEmpty() || boxWidthPx <= 4f || boxHeightPx <= 4f) {
            return FitResult(minFontPx, emptyList(), minFontPx * lineSpacingMultiplier)
        }

        val effectiveMax = minOf(maxFontPx, boxHeightPx * 0.92f).coerceAtLeast(minFontPx)
        var lo = minFontPx
        var hi = effectiveMax
        var bestSize = minFontPx
        var bestLines = wrap(clean, boxWidthPx, minFontPx, charWidthRatio)

        repeat(10) {
            val mid = (lo + hi) * 0.5f
            val lines = wrap(clean, boxWidthPx, mid, charWidthRatio)
            val totalH = lines.size * mid * lineSpacingMultiplier
            val maxChars = lines.maxOfOrNull { it.length } ?: 0
            val estW = maxChars * mid * charWidthRatio

            if (totalH <= boxHeightPx * 1.04f && estW <= boxWidthPx * 1.06f) {
                bestSize = mid
                bestLines = lines
                lo = mid
            } else {
                hi = mid
            }
        }

        return FitResult(
            fontSizePx = bestSize,
            lines = bestLines,
            lineHeightPx = bestSize * lineSpacingMultiplier,
        )
    }

    internal fun wrap(
        text: String,
        boxWidthPx: Float,
        fontSizePx: Float,
        charWidthRatio: Float,
    ): List<String> {
        val maxChars = (boxWidthPx / (fontSizePx * charWidthRatio)).toInt().coerceAtLeast(1)
        val result = ArrayList<String>()

        for (paragraph in text.split('\n')) {
            val trimmed = paragraph.trim()
            if (trimmed.isEmpty()) continue
            val words = trimmed.split(Regex("\\s+"))
            val current = StringBuilder()

            for (word in words) {
                if (current.isEmpty()) {
                    if (word.length <= maxChars) {
                        current.append(word)
                    } else {
                        // Break long CJK or unspaced tokens deterministically.
                        var idx = 0
                        while (idx < word.length) {
                            val end = minOf(idx + maxChars, word.length)
                            if (end - idx < word.length && end == word.length) {
                                current.append(word.substring(idx, end))
                            } else {
                                result.add(word.substring(idx, end))
                            }
                            idx = end
                        }
                    }
                } else if (current.length + 1 + word.length <= maxChars) {
                    current.append(' ').append(word)
                } else {
                    result.add(current.toString())
                    current.setLength(0)
                    current.append(word.take(maxChars))
                    var idx = maxChars
                    while (idx < word.length) {
                        val end = minOf(idx + maxChars, word.length)
                        if (end == word.length) {
                            current.setLength(0)
                            current.append(word.substring(idx, end))
                        } else {
                            result.add(word.substring(idx, end))
                        }
                        idx = end
                    }
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }

        return result
    }
}
