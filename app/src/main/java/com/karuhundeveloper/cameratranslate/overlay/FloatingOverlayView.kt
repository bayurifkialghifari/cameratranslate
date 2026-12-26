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
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.engine.CoordMapper
import com.karuhundeveloper.cameratranslate.engine.FontFitSolver
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock

/**
 * Full-screen pass-through overlay View drawn inside WindowManager when the user taps
 * the Floating Screen Translate bubble.
 *
 * - Renders clean inpainted cards (single-line centered, multi-line left-aligned).
 * - Highlights converted price/unit boxes with a crisp Acid Volt border.
 * - Shows an honest amber warning banner when the offline NMT pack is not downloaded yet.
 * - Lets users tap any box to inspect & copy translated/original text, tap empty area to
 *   dismiss, or tap the missing-model banner to jump straight to Models & Offline FX.
 */
class FloatingOverlayView(
    context: Context,
    private val onDismiss: () -> Unit,
    private val onCopyText: (String) -> Unit,
    private val onOpenModels: () -> Unit,
) : View(context) {

    private var blocks: List<TrackedBlock> = emptyList()
    private var bannerText: String? = null
    private var isWarningBanner: Boolean = false
    private var inpaintEnabled: Boolean = true
    private var selectedBlock: TrackedBlock? = null

    private val density = context.resources.displayMetrics.density
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val subtleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.argb(65, 255, 255, 255)
    }
    private val voltStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        color = Color.argb(225, 200, 241, 53)
    }
    private val selectedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.8f * density
        color = Color.parseColor("#C8F135")
    }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bannerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }
    private val bannerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13f * density
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(242, 16, 17, 20)
    }
    private val cardTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 15f * density
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val cardSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 220, 222, 228)
        textSize = 12.5f * density
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val btnTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 13f * density
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val rect = RectF()
    private val bannerRect = RectF()
    private val copyBtnRect = RectF()
    private val closeBtnRect = RectF()
    private val inspectorRect = RectF()

    fun update(
        blocks: List<TrackedBlock>,
        inpaint: Boolean,
        statusBanner: String?,
        warningBanner: Boolean = false,
    ) {
        this.blocks = blocks
        this.inpaintEnabled = inpaint
        this.bannerText = statusBanner
        this.isWarningBanner = warningBanner
        this.selectedBlock = null
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val x = event.x
        val y = event.y

        // Inspector action buttons take priority
        val sel = selectedBlock
        if (sel != null && !inspectorRect.isEmpty) {
            if (copyBtnRect.contains(x, y)) {
                onCopyText(sel.displayText)
                selectedBlock = null
                invalidate()
                return true
            }
            if (closeBtnRect.contains(x, y)) {
                selectedBlock = null
                invalidate()
                return true
            }
            if (inspectorRect.contains(x, y)) return true
        }

        // Tapping amber "Model needed" banner opens Models & Offline FX
        if (isWarningBanner && !bannerRect.isEmpty && bannerRect.contains(x, y)) {
            onOpenModels()
            return true
        }

        // Tapping any translated box opens inspector card so user can read & copy cleanly
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 4f * density
        val hit = blocks.lastOrNull { b ->
            val l = b.box.left * w - pad
            val t = b.box.top * h - pad
            val r = b.box.right * w + pad
            val bt = b.box.bottom * h + pad
            x in l..r && y in t..bt
        }
        if (hit != null) {
            selectedBlock = hit
            invalidate()
            return true
        }

        onDismiss()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Very subtle dim vignette makes overlays pop without hiding underlying app context
        canvas.drawColor(Color.argb(36, 0, 0, 0))

        val padX = 4f * density
        val padY = 2.5f * density
        val minReadableW = 128f * density
        val radius = 7f * density

        for (block in blocks) {
            val expanded = CoordMapper.expandForHorizontalText(
                rect = CoordMapper.ViewRect(
                    block.box.left * w,
                    block.box.top * h,
                    block.box.right * w,
                    block.box.bottom * h,
                ),
                isVerticalSource = block.isVertical,
                minReadableWidthPx = minReadableW,
                viewW = w,
                viewH = h,
                padX = padX,
                padY = padY,
            )
            rect.set(expanded.left, expanded.top, expanded.right, expanded.bottom)
            if (rect.width() < 8f * density || rect.height() < 8f * density) continue

            val isSelected = selectedBlock?.id == block.id
            fillPaint.color = if (inpaintEnabled) {
                // Ensure solid enough opacity so source glyphs never bleed through
                Color.argb(238, Color.red(block.bgArgb), Color.green(block.bgArgb), Color.blue(block.bgArgb))
            } else {
                Color.argb(226, 16, 17, 20)
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            val stroke = when {
                isSelected -> selectedStrokePaint
                block.conversions.isNotEmpty() -> voltStrokePaint
                else -> subtleStrokePaint
            }
            canvas.drawRoundRect(rect, radius, radius, stroke)

            val fit = FontFitSolver.fit(
                text = block.displayText,
                boxWidthPx = (rect.width() - 8f * density).coerceAtLeast(10f),
                boxHeightPx = (rect.height() - 4f * density).coerceAtLeast(10f),
                minFontPx = 9.5f * density,
                maxFontPx = 22f * density,
            )
            textPaint.color = if (inpaintEnabled) block.inkArgb else Color.WHITE
            textPaint.textSize = fit.fontSizePx

            val totalH = fit.lines.size * fit.lineHeightPx
            var y = rect.centerY() - totalH * 0.5f + fit.fontSizePx * 0.85f
            val alignLeft = fit.lines.size >= 2 && rect.width() > 140f * density
            textPaint.textAlign = if (alignLeft) Paint.Align.LEFT else Paint.Align.CENTER
            val anchorX = if (alignLeft) rect.left + 6f * density else rect.centerX()

            for (line in fit.lines) {
                canvas.drawText(line, anchorX, y, textPaint)
                y += fit.lineHeightPx
            }
        }

        // Draw either Inspector Card (when a box is tapped) or Status/Warning Banner
        val sel = selectedBlock
        if (sel != null) {
            drawInspectorCard(canvas, w, h, sel)
            bannerRect.setEmpty()
        } else {
            inspectorRect.setEmpty()
            drawBanner(canvas, w, h)
        }
    }

    private fun drawBanner(canvas: Canvas, w: Float, h: Float) {
        val banner = bannerText
        if (banner.isNullOrBlank()) {
            bannerRect.setEmpty()
            return
        }
        val maxW = w - 32f * density
        val textW = bannerTextPaint.measureText(banner)
        val bw = (textW + 36f * density).coerceAtMost(maxW)
        val bh = 42f * density
        val bx = (w - bw) * 0.5f
        val by = h - 96f * density
        bannerRect.set(bx, by, bx + bw, by + bh)

        bannerBgPaint.color = if (isWarningBanner) Color.argb(242, 42, 33, 18) else Color.argb(232, 16, 17, 20)
        bannerStrokePaint.color = if (isWarningBanner) Color.parseColor("#F5BE69") else Color.argb(120, 200, 241, 53)
        bannerTextPaint.color = if (isWarningBanner) Color.parseColor("#FCE2B0") else Color.WHITE

        canvas.drawRoundRect(bannerRect, bh * 0.5f, bh * 0.5f, bannerBgPaint)
        canvas.drawRoundRect(bannerRect, bh * 0.5f, bh * 0.5f, bannerStrokePaint)
        canvas.drawText(banner, bannerRect.centerX(), bannerRect.centerY() + 4.5f * density, bannerTextPaint)
    }

    private fun drawInspectorCard(canvas: Canvas, w: Float, h: Float, block: TrackedBlock) {
        val margin = 16f * density
        val pad = 16f * density
        val cardW = w - margin * 2f
        val maxTextW = cardW - pad * 2f

        val translatedLines = wrapPreview(block.displayText, maxTextW, cardTitlePaint).take(4)
        val origLines = wrapPreview(block.text, maxTextW, cardSubPaint).take(2)
        val fxSummary = if (block.conversions.isNotEmpty()) {
            block.conversions.joinToString(" · ") { "${it.original} → ${it.converted}" }
        } else {
            null
        }

        val lineHTitle = 20f * density
        val lineHSub = 17f * density
        val btnH = 38f * density
        val fxH = if (fxSummary != null) 22f * density else 0f
        val cardH = pad * 2f +
            translatedLines.size * lineHTitle +
            8f * density +
            origLines.size * lineHSub +
            fxH +
            14f * density +
            btnH

        val left = margin
        val bottom = h - 48f * density
        val top = (bottom - cardH).coerceAtLeast(64f * density)
        inspectorRect.set(left, top, left + cardW, bottom)

        canvas.drawRoundRect(inspectorRect, 20f * density, 20f * density, cardBgPaint)
        bannerStrokePaint.color = Color.argb(120, 200, 241, 53)
        canvas.drawRoundRect(inspectorRect, 20f * density, 20f * density, bannerStrokePaint)

        var y = top + pad + 14f * density
        val tx = left + pad
        for (line in translatedLines) {
            canvas.drawText(line, tx, y, cardTitlePaint)
            y += lineHTitle
        }
        y += 4f * density
        for (line in origLines) {
            canvas.drawText(line, tx, y, cardSubPaint)
            y += lineHSub
        }
        if (fxSummary != null) {
            val prevColor = cardSubPaint.color
            cardSubPaint.color = Color.parseColor("#C8F135")
            canvas.drawText(fxSummary.take(64), tx, y + 6f * density, cardSubPaint)
            cardSubPaint.color = prevColor
        }

        val btnTop = bottom - pad - btnH
        val gap = 10f * density
        val closeW = 92f * density
        val copyW = cardW - pad * 2f - closeW - gap

        copyBtnRect.set(tx, btnTop, tx + copyW, btnTop + btnH)
        closeBtnRect.set(tx + copyW + gap, btnTop, tx + copyW + gap + closeW, btnTop + btnH)

        btnPaint.color = Color.parseColor("#C8F135")
        canvas.drawRoundRect(copyBtnRect, 12f * density, 12f * density, btnPaint)
        btnTextPaint.color = Color.parseColor("#101114")
        canvas.drawText(context.getString(R.string.copy), copyBtnRect.centerX(), copyBtnRect.centerY() + 4.5f * density, btnTextPaint)

        btnPaint.color = Color.parseColor("#262930")
        canvas.drawRoundRect(closeBtnRect, 12f * density, 12f * density, btnPaint)
        btnTextPaint.color = Color.WHITE
        canvas.drawText(context.getString(R.string.close), closeBtnRect.centerX(), closeBtnRect.centerY() + 4.5f * density, btnTextPaint)
    }

    private fun wrapPreview(text: String, maxWidth: Float, paint: TextPaint): List<String> {
        val clean = text.replace("\n", " ").trim()
        if (clean.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        var idx = 0
        while (idx < clean.length) {
            val count = paint.breakText(clean, idx, clean.length, true, maxWidth, null).coerceAtLeast(1)
            out.add(clean.substring(idx, idx + count).trim())
            idx += count
        }
        return out
    }
}
