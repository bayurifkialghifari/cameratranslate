package com.karuhundeveloper.cameratranslate.engine

import kotlin.math.max

/**
 * Pure-Kotlin coordinate mapper matching CameraX `PreviewView.ScaleType.FILL_CENTER`.
 *
 * Maps normalized [0..1] OCR coordinates from the upright analysis image (`imageW x imageH`)
 * directly into view/canvas pixel space (`viewW x viewH`), accounting for center-cropping
 * so AR overlays sit accurately on top of the real text on tall/narrow phone screens.
 */
object CoordMapper {

    data class ViewRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    ) {
        val width: Float get() = (right - left).coerceAtLeast(0f)
        val height: Float get() = (bottom - top).coerceAtLeast(0f)
        val centerX: Float get() = (left + right) * 0.5f
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    fun mapFillCenter(
        box: NormRect,
        imageW: Int,
        imageH: Int,
        viewW: Float,
        viewH: Float,
    ): ViewRect {
        if (imageW <= 0 || imageH <= 0 || viewW <= 0f || viewH <= 0f) {
            return ViewRect(box.left * viewW, box.top * viewH, box.right * viewW, box.bottom * viewH)
        }

        val scale = max(viewW / imageW.toFloat(), viewH / imageH.toFloat())
        val scaledW = imageW * scale
        val scaledH = imageH * scale
        val offsetX = (viewW - scaledW) * 0.5f
        val offsetY = (viewH - scaledH) * 0.5f

        return ViewRect(
            left = box.left * scaledW + offsetX,
            top = box.top * scaledH + offsetY,
            right = box.right * scaledW + offsetX,
            bottom = box.bottom * scaledH + offsetY,
        )
    }

    /**
     * Ensures horizontal translations placed over narrow vertical CJK speech bubbles have
     * enough horizontal width so sentences read naturally instead of wrapping 1 char per line.
     */
    fun expandForHorizontalText(
        rect: ViewRect,
        isVerticalSource: Boolean,
        minReadableWidthPx: Float,
        viewW: Float,
        viewH: Float,
        padX: Float,
        padY: Float,
    ): ViewRect {
        var l = rect.left - padX
        var t = rect.top - padY
        var r = rect.right + padX
        var b = rect.bottom + padY

        if (isVerticalSource) {
            val currentW = r - l
            if (currentW < minReadableWidthPx) {
                val targetW = minOf(minReadableWidthPx, viewW - 16f)
                val cx = (l + r) * 0.5f
                l = cx - targetW * 0.5f
                r = cx + targetW * 0.5f
            }
        }

        // Clamp cleanly inside screen bounds while preserving target width when shifting edges.
        if (l < 8f) {
            val shift = 8f - l
            l += shift
            r = minOf(viewW - 8f, r + shift)
        }
        if (r > viewW - 8f) {
            val shift = r - (viewW - 8f)
            r -= shift
            l = max(8f, l - shift)
        }
        t = t.coerceIn(8f, (viewH - 16f).coerceAtLeast(8f))
        b = b.coerceIn(t + 16f, (viewH - 8f).coerceAtLeast(t + 16f))
        return ViewRect(l, t, r, b)
    }
}
