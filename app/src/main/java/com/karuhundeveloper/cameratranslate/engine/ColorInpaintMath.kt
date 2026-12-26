package com.karuhundeveloper.cameratranslate.engine

import kotlin.math.pow

/**
 * Pure-Kotlin simple inpainting color estimator.
 * Computes a robust background RGB color from border-ring samples around a bounding box
 * (trimmed mean to ignore outlier glyph pixels touching the border) and picks a contrast-safe
 * ink color (near-black vs near-white) using WCAG relative luminance.
 */
object ColorInpaintMath {

    const val DEFAULT_BG_ARGB: Int = 0xEE181A1F.toInt()
    const val INK_DARK_ARGB: Int = 0xFF111318.toInt()
    const val INK_LIGHT_ARGB: Int = 0xFFFAFAF8.toInt()

    /**
     * Estimates the dominant background ARGB color from a list of ARGB edge samples.
     * Drops the darkest/brightest 15% of samples by luminance so ink strokes crossing the
     * border do not muddy the patch color.
     */
    fun estimateBackgroundArgb(samples: IntArray, alphaByte: Int = 0xEA): Int {
        if (samples.isEmpty()) return DEFAULT_BG_ARGB

        val sorted = samples.sortedBy { luminance((it shr 16) and 0xFF, (it shr 8) and 0xFF, it and 0xFF) }
        val trim = (sorted.size * 0.15f).toInt()
        val from = trim.coerceAtMost(sorted.lastIndex)
        val to = (sorted.size - trim).coerceAtLeast(from + 1)

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0
        for (i in from until to) {
            val c = sorted[i]
            sumR += (c shr 16) and 0xFF
            sumG += (c shr 8) and 0xFF
            sumB += c and 0xFF
            count++
        }
        if (count == 0) return DEFAULT_BG_ARGB
        val r = (sumR / count).toInt().coerceIn(0, 255)
        val g = (sumG / count).toInt().coerceIn(0, 255)
        val b = (sumB / count).toInt().coerceIn(0, 255)
        val a = alphaByte.coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** Picks either crisp dark ink or crisp light ink based on higher WCAG contrast ratio. */
    fun pickContrastInk(bgArgb: Int): Int {
        val lumBg = luminance((bgArgb shr 16) and 0xFF, (bgArgb shr 8) and 0xFF, bgArgb and 0xFF)
        val contrastDark = contrastRatio(lumBg, luminance(0x11, 0x13, 0x18))
        val contrastLight = contrastRatio(lumBg, luminance(0xFA, 0xFA, 0xF8))
        return if (contrastDark >= contrastLight) INK_DARK_ARGB else INK_LIGHT_ARGB
    }

    fun contrastRatio(l1: Double, l2: Double): Double {
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    fun luminance(r: Int, g: Int, b: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    /** Exponentially blends previous and current background RGB to stop color shimmer. */
    fun smoothArgb(prev: Int, current: Int, alpha: Float = 0.35f): Int {
        val a = alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        val pr = (prev shr 16) and 0xFF
        val pg = (prev shr 8) and 0xFF
        val pb = prev and 0xFF
        val pa = (prev ushr 24) and 0xFF
        val cr = (current shr 16) and 0xFF
        val cg = (current shr 8) and 0xFF
        val cb = current and 0xFF
        val ca = (current ushr 24) and 0xFF
        val r = (pr * inv + cr * a).toInt().coerceIn(0, 255)
        val g = (pg * inv + cg * a).toInt().coerceIn(0, 255)
        val b = (pb * inv + cb * a).toInt().coerceIn(0, 255)
        val oa = (pa * inv + ca * a).toInt().coerceIn(0, 255)
        return (oa shl 24) or (r shl 16) or (g shl 8) or b
    }
}
