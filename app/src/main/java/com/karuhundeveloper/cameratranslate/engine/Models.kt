package com.karuhundeveloper.cameratranslate.engine

/**
 * Axis-aligned rectangle in normalized [0..1] image coordinates so OCR boxes stay
 * independent of camera resolution, preview aspect ratio, and overlay canvas size.
 */
data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val area: Float get() = width * height
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun clamped(): NormRect = NormRect(
        left = left.coerceIn(0f, 1f),
        top = top.coerceIn(0f, 1f),
        right = right.coerceIn(0f, 1f),
        bottom = bottom.coerceIn(0f, 1f),
    )

    fun iou(other: NormRect): Float {
        val il = maxOf(left, other.left)
        val it = maxOf(top, other.top)
        val ir = minOf(right, other.right)
        val ib = minOf(bottom, other.bottom)
        val iw = (ir - il).coerceAtLeast(0f)
        val ih = (ib - it).coerceAtLeast(0f)
        val intersection = iw * ih
        val union = area + other.area - intersection
        return if (union <= 1e-6f) 0f else (intersection / union).coerceIn(0f, 1f)
    }

    /** Intersection divided by the smaller box's area (catches small fragments inside big bubbles). */
    fun ioMin(other: NormRect): Float {
        val il = maxOf(left, other.left)
        val it = maxOf(top, other.top)
        val ir = minOf(right, other.right)
        val ib = minOf(bottom, other.bottom)
        val iw = (ir - il).coerceAtLeast(0f)
        val ih = (ib - it).coerceAtLeast(0f)
        val intersection = iw * ih
        val minArea = minOf(area, other.area)
        return if (minArea <= 1e-6f) 0f else (intersection / minArea).coerceIn(0f, 1f)
    }

    fun union(other: NormRect): NormRect = NormRect(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom),
    )

    fun lerp(target: NormRect, alpha: Float): NormRect {
        val a = alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        return NormRect(
            left = left * inv + target.left * a,
            top = top * inv + target.top * a,
            right = right * inv + target.right * a,
            bottom = bottom * inv + target.bottom * a,
        )
    }
}

enum class ScanMode {
    STANDARD,
    MANGA,
    SCREEN,
}

enum class ScriptType {
    LATIN,
    JAPANESE,
    KOREAN,
    CHINESE,
    DEVANAGARI,
}

enum class LangCode(
    val bcp47: String,
    val displayShort: String,
    val script: ScriptType,
) {
    JA("ja", "JA", ScriptType.JAPANESE),
    EN("en", "EN", ScriptType.LATIN),
    ID("id", "ID", ScriptType.LATIN),
    KO("ko", "KO", ScriptType.KOREAN),
    ZH("zh", "ZH", ScriptType.CHINESE),
    HI("hi", "HI", ScriptType.DEVANAGARI),
    FR("fr", "FR", ScriptType.LATIN),
    DE("de", "DE", ScriptType.LATIN),
    ES("es", "ES", ScriptType.LATIN),
    TH("th", "TH", ScriptType.LATIN),
    VI("vi", "VI", ScriptType.LATIN),
    ;

    companion object {
        fun fromCode(code: String?): LangCode =
            entries.firstOrNull { it.bcp47.equals(code, ignoreCase = true) } ?: JA
    }
}

/** Raw text block returned by an OcrEngine (before tracking, translation, or conversion). */
data class OcrBlock(
    val text: String,
    val box: NormRect,
    val isVertical: Boolean = false,
)

/** A locally converted price or physical measurement discovered inside an OCR block. */
data class ConvertedValue(
    val original: String,
    val converted: String,
    val isCurrency: Boolean,
)

/** Fully processed AR overlay block ready for anti-flicker rendering. */
data class TrackedBlock(
    val id: Long,
    val text: String,
    val translatedText: String,
    val displayText: String,
    val box: NormRect,
    val bgArgb: Int,
    val inkArgb: Int,
    val isTranslated: Boolean,
    val isVertical: Boolean,
    val conversions: List<ConvertedValue>,
    val missedFrames: Int = 0,
)

/** Honest per-frame pipeline telemetry measured directly from live frames. */
data class FrameMetrics(
    val lastOcrMs: Long = 0L,
    val lastTranslateMs: Long = 0L,
    val lastTotalMs: Long = 0L,
    val analyzerHz: Float = 0f,
    val trackedCount: Int = 0,
    val cacheHits: Int = 0,
    val modelReady: Boolean = true,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
)

enum class ModelState {
    UNKNOWN,
    MISSING,
    DOWNLOADING,
    READY,
}
