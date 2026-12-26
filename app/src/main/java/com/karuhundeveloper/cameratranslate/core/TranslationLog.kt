package com.karuhundeveloper.cameratranslate.core

import com.karuhundeveloper.cameratranslate.engine.ConvertedValue
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode

data class TranslationEntry(
    val id: Long,
    val timestampMs: Long,
    val sourceLang: LangCode,
    val targetLang: LangCode,
    val mode: ScanMode,
    val original: String,
    val translated: String,
    val conversions: List<ConvertedValue>,
    val fromBubble: Boolean = false,
)

/**
 * Memory-only ring buffer for session captures/inspections.
 * Privacy rule: never written to disk; automatically cleared when the app process exits.
 */
class TranslationLog(private val maxEntries: Int = 50) {
    private val items = ArrayDeque<TranslationEntry>(maxEntries)
    private var nextId = 1L

    @Synchronized
    fun add(
        sourceLang: LangCode,
        targetLang: LangCode,
        mode: ScanMode,
        original: String,
        translated: String,
        conversions: List<ConvertedValue>,
        fromBubble: Boolean = false,
    ): List<TranslationEntry> {
        val cleanOrig = original.trim()
        if (cleanOrig.isEmpty()) return snapshot()
        // Deduplicate back-to-back identical inspections.
        if (items.firstOrNull()?.original == cleanOrig) return snapshot()
        if (items.size >= maxEntries) items.removeLast()
        items.addFirst(
            TranslationEntry(
                id = nextId++,
                timestampMs = System.currentTimeMillis(),
                sourceLang = sourceLang,
                targetLang = targetLang,
                mode = mode,
                original = cleanOrig,
                translated = translated.trim(),
                conversions = conversions,
                fromBubble = fromBubble,
            ),
        )
        return snapshot()
    }

    @Synchronized
    fun snapshot(): List<TranslationEntry> = items.toList()

    @Synchronized
    fun clear(): List<TranslationEntry> {
        items.clear()
        return emptyList()
    }
}
