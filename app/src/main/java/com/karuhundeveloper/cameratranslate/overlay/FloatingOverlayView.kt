package com.karuhundeveloper.cameratranslate.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import com.karuhundeveloper.cameratranslate.engine.FontFitSolver
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock

/**
 * Full-screen pass-through overlay View drawn inside WindowManager when the user taps
 * the Floating Screen Translate bubble. Renders inpainted translated cards + converted prices
 * directly over games, browsers, or e-books, and dismisses on tap.
 */
class FloatingOverlayView(
    context: Context,
    private val onDismiss: () -> Unit,
) : View(context) {

    private var blocks: List<TrackedBlock> = emptyList()
    private var bannerText: String? = null
    private var inpaintEnabled: Boolean = true

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.argb(190, 200, 241, 53)
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 19, 20, 22)
    }
    private val bannerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    fun update(blocks: List<TrackedBlock>, inpaint: Boolean, statusBanner: String?) {
        this.blocks = blocks
        this.inpaintEnabled = inpaint
        this.bannerText = statusBanner
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            onDismiss()
            return true
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = 6f
        for (block in blocks) {
            rect.set(
                (block.box.left * w - pad).coerceAtLeast(0f),
                (block.box.top * h - pad).coerceAtLeast(0f),
                (block.box.right * w + pad).coerceAtMost(w),
                (block.box.bottom * h + pad).coerceAtMost(h),
            )
            if (rect.width() < 8f || rect.height() < 8f) continue

            fillPaint.color = if (inpaintEnabled) {
                block.bgArgb
            } else {
                Color.argb(215, 19, 20, 22)
            }
            canvas.drawRoundRect(rect, 12f, 12f, fillPaint)
            canvas.drawRoundRect(rect, 12f, 12f, strokePaint)

            val fit = FontFitSolver.fit(
                text = block.displayText,
                boxWidthPx = (rect.width() - 12f).coerceAtLeast(12f),
                boxHeightPx = (rect.height() - 8f).coerceAtLeast(12f),
                minFontPx = 18f,
                maxFontPx = 56f,
            )
            textPaint.color = if (inpaintEnabled) block.inkArgb else Color.WHITE
            textPaint.textSize = fit.fontSizePx
            textPaint.textAlign = Paint.Align.CENTER

            val totalH = fit.lines.size * fit.lineHeightPx
            var y = rect.centerY() - totalH * 0.5f + fit.fontSizePx * 0.85f
            for (line in fit.lines) {
                canvas.drawText(line, rect.centerX(), y, textPaint)
                y += fit.lineHeightPx
            }
        }

        val banner = bannerText
        if (!banner.isNullOrBlank()) {
            val bw = (bannerTextPaint.measureText(banner) + 64f).coerceAtMost(w - 48f)
            val bh = 88f
            val bx = (w - bw) * 0.5f
            val by = h - 180f
            rect.set(bx, by, bx + bw, by + bh)
            canvas.drawRoundRect(rect, bh * 0.5f, bh * 0.5f, bannerBgPaint)
            canvas.drawText(banner, rect.centerX(), rect.centerY() + 12f, bannerTextPaint)
        }
    }
}
