package com.karuhundeveloper.cameratranslate.ocr

import android.graphics.Bitmap
import com.karuhundeveloper.cameratranslate.engine.ColorInpaintMath
import com.karuhundeveloper.cameratranslate.engine.NormRect

/**
 * Lightweight bitmap helpers:
 * 1) Screen Mode de-moiré preprocessor (fast separable 3-tap blur + mild contrast lift).
 * 2) Border-ring ARGB sampling for simple anti-flicker background inpainting.
 */
object FramePreprocessor {

    /**
     * Produces a softly smoothed, slightly higher-contrast copy suited for photographing
     * LCD/OLED monitors and TVs where subpixel RGB stripes trigger moiré artifacts in OCR.
     */
    fun denoiseForScreen(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)

        // Horizontal 3-tap smoothing [1, 2, 1] / 4 to break vertical LCD subpixel moiré.
        for (y in 0 until h) {
            val row = y * w
            temp[row] = pixels[row]
            temp[row + w - 1] = pixels[row + w - 1]
            for (x in 1 until w - 1) {
                val c0 = pixels[row + x - 1]
                val c1 = pixels[row + x]
                val c2 = pixels[row + x + 1]
                val r = (((c0 shr 16) and 0xFF) + 2 * ((c1 shr 16) and 0xFF) + ((c2 shr 16) and 0xFF)) shr 2
                val g = (((c0 shr 8) and 0xFF) + 2 * ((c1 shr 8) and 0xFF) + ((c2 shr 8) and 0xFF)) shr 2
                val b = ((c0 and 0xFF) + 2 * (c1 and 0xFF) + (c2 and 0xFF)) shr 2
                temp[row + x] = (0xFF shl 24) or (contrastLift(r) shl 16) or (contrastLift(g) shl 8) or contrastLift(b)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(temp, 0, w, 0, 0, w, h)
        return out
    }

    private fun contrastLift(v: Int): Int {
        // Gentle 1.15x contrast around mid-grey to make text pop on washed-out displays.
        return ((v - 128) * 1.15f + 128f).toInt().coerceIn(0, 255)
    }

    /**
     * Samples up to ~48 pixels along a thin outer border ring surrounding [box] and
     * computes a robust inpainting background color + contrast-safe ink color.
     */
    fun sampleBoxColors(bitmap: Bitmap, box: NormRect): Pair<Int, Int> {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 4 || h <= 4) {
            val bg = ColorInpaintMath.DEFAULT_BG_ARGB
            return bg to ColorInpaintMath.pickContrastInk(bg)
        }

        val padX = (box.width * w * 0.04f).toInt().coerceIn(2, 10)
        val padY = (box.height * h * 0.08f).toInt().coerceIn(2, 10)

        val l = ((box.left * w).toInt() - padX).coerceIn(0, w - 1)
        val r = ((box.right * w).toInt() + padX).coerceIn(0, w - 1)
        val t = ((box.top * h).toInt() - padY).coerceIn(0, h - 1)
        val b = ((box.bottom * h).toInt() + padY).coerceIn(0, h - 1)

        val samples = IntArray(48)
        var idx = 0
        val stepsX = 12
        val stepsY = 12

        for (i in 0 until stepsX) {
            val x = l + ((r - l) * i) / (stepsX - 1).coerceAtLeast(1)
            if (idx < samples.size) samples[idx++] = bitmap.getPixel(x, t)
            if (idx < samples.size) samples[idx++] = bitmap.getPixel(x, b)
        }
        for (i in 0 until stepsY) {
            val y = t + ((b - t) * i) / (stepsY - 1).coerceAtLeast(1)
            if (idx < samples.size) samples[idx++] = bitmap.getPixel(l, y)
            if (idx < samples.size) samples[idx++] = bitmap.getPixel(r, y)
        }

        val bg = ColorInpaintMath.estimateBackgroundArgb(samples.copyOf(idx))
        val ink = ColorInpaintMath.pickContrastInk(bg)
        return bg to ink
    }
}
