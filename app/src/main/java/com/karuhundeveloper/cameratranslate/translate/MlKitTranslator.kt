package com.karuhundeveloper.cameratranslate.translate

import android.util.LruCache
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ModelState
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

/**
 * On-device ML Kit NMT translator (~30 MB per language pack).
 * Strictly NEVER triggers silent network downloads during translation: callers must
 * explicitly invoke [downloadModel] from the UI.
 */
class MlKitTranslator : TranslationEngine {

    private val modelManager = RemoteModelManager.getInstance()
    private val translators = ConcurrentHashMap<String, Translator>()
    private val phraseCache = LruCache<String, String>(400)
    private val readyCache = ConcurrentHashMap<String, Boolean>()

    override suspend fun refreshModelStates(codes: List<LangCode>): Map<String, ModelState> {
        val result = LinkedHashMap<String, ModelState>()
        val downloaded = runCatching {
            modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
                .map { it.language }
                .toSet()
        }.getOrDefault(emptySet())

        for (code in codes) {
            val ready = code == LangCode.EN || downloaded.contains(code.bcp47)
            readyCache[code.bcp47] = ready
            result[code.bcp47] = if (ready) ModelState.READY else ModelState.MISSING
        }
        return result
    }

    override suspend fun isPairReady(source: LangCode, target: LangCode): Boolean {
        if (source == target) return true
        // Re-check whenever cached state is not READY so a separate Service/Activity sees
        // newly downloaded offline packs immediately without restarting.
        val srcOk = source == LangCode.EN || (readyCache[source.bcp47] == true) || checkSingle(source)
        val dstOk = target == LangCode.EN || (readyCache[target.bcp47] == true) || checkSingle(target)
        return srcOk && dstOk
    }

    private suspend fun checkSingle(lang: LangCode): Boolean {
        if (lang == LangCode.EN) return true
        val mlCode = toMlKitCode(lang) ?: return false
        val model = TranslateRemoteModel.Builder(mlCode).build()
        val ok = runCatching { modelManager.isModelDownloaded(model).await() }.getOrDefault(false)
        readyCache[lang.bcp47] = ok
        return ok
    }

    override suspend fun downloadModel(lang: LangCode): Result<Unit> = runCatching {
        if (lang == LangCode.EN) return@runCatching
        val mlCode = toMlKitCode(lang) ?: error("Unsupported language: ${lang.bcp47}")
        val model = TranslateRemoteModel.Builder(mlCode).build()
        val conditions = DownloadConditions.Builder().build()
        modelManager.download(model, conditions).await()
        readyCache[lang.bcp47] = true
    }

    override suspend fun deleteModel(lang: LangCode): Result<Unit> = runCatching {
        if (lang == LangCode.EN) return@runCatching
        val mlCode = toMlKitCode(lang) ?: return@runCatching
        val model = TranslateRemoteModel.Builder(mlCode).build()
        modelManager.deleteDownloadedModel(model).await()
        readyCache[lang.bcp47] = false
        translators.entries.removeIf { (k, tr) ->
            val hit = k.startsWith("${lang.bcp47}->") || k.endsWith("->${lang.bcp47}")
            if (hit) runCatching { tr.close() }
            hit
        }
    }

    override suspend fun translateOffline(text: String, source: LangCode, target: LangCode): String? {
        val clean = text.trim()
        if (clean.isEmpty()) return ""
        if (source == target) return clean

        val cacheKey = "${source.bcp47}->${target.bcp47}|$clean"
        phraseCache.get(cacheKey)?.let { return it }

        if (!isPairReady(source, target)) return null

        val srcCode = toMlKitCode(source) ?: return null
        val dstCode = toMlKitCode(target) ?: return null
        val key = "${source.bcp47}->${target.bcp47}"

        val translator = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(srcCode)
                    .setTargetLanguage(dstCode)
                    .build(),
            )
        }

        val translated = runCatching { translator.translate(clean).await() }.getOrNull() ?: return null
        phraseCache.put(cacheKey, translated)
        return translated
    }

    private fun toMlKitCode(lang: LangCode): String? = TranslateLanguage.fromLanguageTag(lang.bcp47)

    override fun close() {
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
        phraseCache.evictAll()
    }
}
