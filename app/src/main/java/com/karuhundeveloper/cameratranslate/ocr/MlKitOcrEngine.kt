package com.karuhundeveloper.cameratranslate.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.karuhundeveloper.cameratranslate.engine.NormRect
import com.karuhundeveloper.cameratranslate.engine.OcrBlock
import com.karuhundeveloper.cameratranslate.engine.ScriptType
import kotlinx.coroutines.tasks.await
import java.util.EnumMap

/**
 * Bundled offline ML Kit Text Recognition v2 engine.
 * Models are statically packaged inside the APK, so Latin, Japanese, Korean, Chinese,
 * and Devanagari OCR work 100% offline immediately on first launch with zero downloads.
 */
class MlKitOcrEngine : OcrEngine {
    private val cache = EnumMap<ScriptType, TextRecognizer>(ScriptType::class.java)

    private fun recognizerFor(script: ScriptType): TextRecognizer = synchronized(cache) {
        cache.getOrPut(script) {
            when (script) {
                ScriptType.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                ScriptType.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                ScriptType.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                ScriptType.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                ScriptType.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            }
        }
    }

    override suspend fun recognize(bitmap: Bitmap, script: ScriptType): List<OcrBlock> {
        val w = bitmap.width.toFloat().coerceAtLeast(1f)
        val h = bitmap.height.toFloat().coerceAtLeast(1f)
        val image = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizerFor(script).process(image).await()

        val blocks = ArrayList<OcrBlock>(visionText.textBlocks.size)
        val isCjkScript = script == ScriptType.JAPANESE || script == ScriptType.CHINESE || script == ScriptType.KOREAN
        for (block in visionText.textBlocks) {
            val rect = block.boundingBox ?: continue
            val isBlockVertical = isCjkScript && block.lines.any { line ->
                val lr = line.boundingBox ?: return@any false
                lr.height() > lr.width() * 1.35f
            }

            // Reorder vertical CJK lines right-to-left (traditional manga speech-bubble order)
            // so sentences are coherent before NMT instead of scrambled left-to-right fragments.
            val text = if (isBlockVertical && block.lines.size >= 2) {
                block.lines
                    .sortedByDescending { it.boundingBox?.centerX() ?: 0 }
                    .joinToString("") { it.text.replace("\n", "").trim() }
            } else {
                block.text.trim()
            }
            if (text.isEmpty()) continue
            val norm = NormRect(
                left = rect.left / w,
                top = rect.top / h,
                right = rect.right / w,
                bottom = rect.bottom / h,
            ).clamped()
            if (norm.width < 0.01f || norm.height < 0.01f) continue
            blocks.add(
                OcrBlock(
                    text = text,
                    box = norm,
                    isVertical = isBlockVertical || norm.height > norm.width * 1.35f,
                ),
            )
        }
        return blocks
    }

    override fun close() {
        synchronized(cache) {
            cache.values.forEach { runCatching { it.close() } }
            cache.clear()
        }
    }
}
