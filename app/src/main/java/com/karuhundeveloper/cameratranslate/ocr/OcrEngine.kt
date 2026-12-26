package com.karuhundeveloper.cameratranslate.ocr

import android.graphics.Bitmap
import com.karuhundeveloper.cameratranslate.engine.OcrBlock
import com.karuhundeveloper.cameratranslate.engine.ScriptType

/**
 * Thin OCR abstraction so ML Kit Text Recognition v2 can be swapped for an open-source
 * PaddleOCR + NCNN / ONNX Runtime backend on strict non-GMS builds without touching
 * tracking, conversion, or UI layers.
 */
interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap, script: ScriptType): List<OcrBlock>
    fun close()
}
