package com.karuhundeveloper.cameratranslate.translate

import android.graphics.Bitmap
import android.os.SystemClock
import com.karuhundeveloper.cameratranslate.core.UiState
import com.karuhundeveloper.cameratranslate.engine.ColorInpaintMath
import com.karuhundeveloper.cameratranslate.engine.ConvertedValue
import com.karuhundeveloper.cameratranslate.engine.CurrencyConverter
import com.karuhundeveloper.cameratranslate.engine.FrameMetrics
import com.karuhundeveloper.cameratranslate.engine.IoUTracker
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.engine.TextCleaner
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import com.karuhundeveloper.cameratranslate.engine.UnitConverter
import com.karuhundeveloper.cameratranslate.engine.VerticalTextGrouper
import com.karuhundeveloper.cameratranslate.ocr.FramePreprocessor
import com.karuhundeveloper.cameratranslate.ocr.OcrEngine

/**
 * End-to-end 4-stage offline pipeline shared by Live CameraX and Floating Screen Translate:
 *   1) Optional Screen Mode de-moiré preprocessing
 *   2) Bundled offline OCR v2 (+ Manga Mode RTL vertical grouping)
 *   3) IoU Tracking (cache reuse + EMA box smoothing + hysteresis hold)
 *   4) On-device NMT + offline Currency/Unit conversion + border-ring color inpainting
 */
class TranslationPipeline(
    private val ocrEngine: OcrEngine,
    private val translator: TranslationEngine,
) {
    private val tracker = IoUTracker()
    private var lastTickWallMs = 0L
    private var lastMode: ScanMode? = null
    private var lastPair: String = ""

    fun resetTracker() {
        tracker.reset()
        lastTickWallMs = 0L
    }

    suspend fun process(
        frame: Bitmap,
        config: UiState,
        sampleInpaint: Boolean = true,
        reuseTracker: Boolean = true,
        isDigitalCapture: Boolean = false,
    ): Pair<List<TrackedBlock>, FrameMetrics> {
        val totalStart = SystemClock.elapsedRealtime()
        val pairKey = "${config.sourceLang.bcp47}->${config.targetLang.bcp47}"

        if (reuseTracker && (lastMode != config.mode || lastPair != pairKey)) {
            tracker.reset()
        }
        lastMode = config.mode
        lastPair = pairKey

        // Screen de-moiré blur is ONLY for photographing physical LCD/OLED displays with a camera.
        // Applying it to a crisp digital MediaProjection screenshot makes OCR worse.
        val ocrInput = if (config.mode == ScanMode.SCREEN && !isDigitalCapture) {
            FramePreprocessor.denoiseForScreen(frame)
        } else {
            frame
        }

        val ocrStart = SystemClock.elapsedRealtime()
        val rawBlocks = ocrEngine.recognize(ocrInput, config.sourceLang.script)
            .filterNot { TextCleaner.isNoiseBlock(it.text, it.box, isDigitalCapture) }
            .filter {
                TextCleaner.matchesSourceOrConvertible(
                    text = it.text,
                    sourceLang = config.sourceLang,
                    allowCurrency = config.autoCurrency,
                    allowUnits = config.autoUnits,
                )
            }
        val ocrMs = SystemClock.elapsedRealtime() - ocrStart

        if (ocrInput !== frame) {
            ocrInput.recycle()
        }

        val grouped = if (config.mode == ScanMode.MANGA) {
            VerticalTextGrouper.groupVerticalColumns(rawBlocks)
        } else {
            rawBlocks
        }

        val trStart = SystemClock.elapsedRealtime()
        val pairReady = translator.isPairReady(config.sourceLang, config.targetLang)
        var cacheHits = 0
        val finalized = ArrayList<TrackedBlock>(grouped.size + 4)
        val pendingById = HashMap<Long, Pair<String?, Int>>()

        val (matches, stale) = if (reuseTracker) {
            tracker.match(grouped)
        } else {
            grouped.mapIndexed { idx, b ->
                IoUTracker.Match(idx + 1L, b, b.box, null, null, null, false, null, null)
            } to emptyList()
        }

        for (m in matches) {
            val orig = m.raw.text
            val normalizedForNmt = TextCleaner.normalizeForNmt(orig, config.sourceLang)
            val translated: String
            val isTranslated: Boolean
            var display: String
            val conversions = ArrayList<ConvertedValue>()

            if (m.pendingText != null && m.pendingCount > 0) {
                pendingById[m.id] = m.pendingText to m.pendingCount
            }

            if (m.reuseTranslation != null && m.wasReusedTranslated && m.reuseDisplayText != null) {
                // Locked translation reused directly — prevents flicker & FX flipping across ticks.
                translated = m.reuseTranslation
                display = m.reuseDisplayText
                conversions.addAll(m.reuseConversions.orEmpty())
                isTranslated = true
                cacheHits++
            } else {
                if (pairReady && normalizedForNmt.isNotEmpty()) {
                    val res = translator.translateOffline(normalizedForNmt, config.sourceLang, config.targetLang)
                    if (res != null) {
                        translated = res
                        isTranslated = true
                    } else {
                        translated = normalizedForNmt
                        isTranslated = false
                    }
                } else {
                    translated = normalizedForNmt.ifEmpty { orig }
                    isTranslated = false
                }

                // Always run offline currency + unit conversion (works even before NMT pack download!)
                display = if (isTranslated) translated else orig

                if (config.autoCurrency) {
                    val (rewritten, fxFound) = CurrencyConverter.convertInline(
                        text = display,
                        targetCurrency = config.targetCurrency,
                        ratesPerUsd = config.ratesPerUsd,
                        preferCnyForYenSymbol = config.sourceLang == LangCode.ZH,
                    )
                    display = rewritten
                    conversions.addAll(fxFound)

                    // Also inspect original text if NMT stripped currency symbols (common with kanji 円/元/원).
                    if (fxFound.isEmpty() && display != orig) {
                        val (_, origFx) = CurrencyConverter.convertInline(
                            text = orig,
                            targetCurrency = config.targetCurrency,
                            ratesPerUsd = config.ratesPerUsd,
                            preferCnyForYenSymbol = config.sourceLang == LangCode.ZH,
                        )
                        if (origFx.isNotEmpty()) {
                            conversions.addAll(origFx)
                            val summary = origFx.joinToString(" · ") { it.converted }
                            display = "$display ($summary)"
                        }
                    }
                }

                if (config.autoUnits) {
                    val (rewritten, unitFound) = UnitConverter.convertInline(display)
                    display = rewritten
                    conversions.addAll(unitFound)
                }
            }

            val (bg, ink) = if (sampleInpaint) {
                val (rawBg, rawInk) = FramePreprocessor.sampleBoxColors(frame, m.smoothedBox)
                if (m.previousBgArgb != null) {
                    val smoothBg = ColorInpaintMath.smoothArgb(m.previousBgArgb, rawBg, 0.25f)
                    smoothBg to ColorInpaintMath.pickContrastInk(smoothBg)
                } else {
                    rawBg to rawInk
                }
            } else {
                ColorInpaintMath.DEFAULT_BG_ARGB to ColorInpaintMath.INK_LIGHT_ARGB
            }

            finalized.add(
                TrackedBlock(
                    id = m.id,
                    text = orig,
                    translatedText = translated,
                    displayText = display,
                    box = m.smoothedBox,
                    bgArgb = bg,
                    inkArgb = ink,
                    isTranslated = isTranslated,
                    isVertical = m.raw.isVertical,
                    conversions = conversions,
                    missedFrames = 0,
                ),
            )
        }

        if (reuseTracker) {
            finalized.addAll(stale)
        }
        // Final overlap guard guarantees no two translated cards ever stack on top of each other.
        val deduped = IoUTracker.suppressTrackedOverlaps(finalized)
        if (reuseTracker) {
            tracker.commit(deduped, pendingById)
        }

        val trMs = SystemClock.elapsedRealtime() - trStart
        val totalMs = SystemClock.elapsedRealtime() - totalStart
        val hz = if (lastTickWallMs > 0L) {
            val dt = (totalStart - lastTickWallMs).coerceAtLeast(1L)
            (1000f / dt).coerceAtMost(30f)
        } else {
            0f
        }
        lastTickWallMs = totalStart

        return deduped to FrameMetrics(
            lastOcrMs = ocrMs,
            lastTranslateMs = trMs,
            lastTotalMs = totalMs,
            analyzerHz = hz,
            trackedCount = deduped.size,
            cacheHits = cacheHits,
            modelReady = pairReady,
            imageWidth = frame.width,
            imageHeight = frame.height,
        )
    }
}
