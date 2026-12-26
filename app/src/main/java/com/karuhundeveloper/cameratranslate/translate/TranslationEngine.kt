package com.karuhundeveloper.cameratranslate.translate

import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ModelState

/**
 * Thin NMT abstraction so ML Kit On-Device Translation can be replaced with
 * quantized MarianMT / NLLB ONNX Runtime in a future pure open-source flavor.
 */
interface TranslationEngine {
    suspend fun refreshModelStates(codes: List<LangCode>): Map<String, ModelState>
    suspend fun isPairReady(source: LangCode, target: LangCode): Boolean
    suspend fun downloadModel(lang: LangCode): Result<Unit>
    suspend fun deleteModel(lang: LangCode): Result<Unit>
    suspend fun translateOffline(text: String, source: LangCode, target: LangCode): String?
    fun close()
}
