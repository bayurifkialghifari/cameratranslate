package com.karuhundeveloper.cameratranslate.engine

/**
 * Pure-Kotlin OCR post-processing helpers to improve NMT translation quality and keep
 * overlays free of status-bar / icon noise.
 */
object TextCleaner {

    private val PURE_PUNCT_OR_SYMBOLS = Regex("""^[\p{P}\p{S}\s]+$""")
    private val CLOCK_PATTERN = Regex("""^\d{1,2}:\d{2}(?:\s?[APap][Mm])?$""")
    private val BATTERY_PATTERN = Regex("""^\d{1,3}%$""")
    private val SPEED_PATTERN = Regex("""^\d+(?:\.\d+)?\s?(?:KB|MB|GB|B)/s$""", RegexOption.IGNORE_CASE)

    /**
     * Joins soft OCR line breaks cleanly before sending text to on-device NMT so sentences
     * are translated as coherent phrases rather than awkward line fragments.
     */
    fun normalizeForNmt(raw: String, sourceLang: LangCode): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ""

        val joiner = when (sourceLang) {
            LangCode.JA, LangCode.ZH -> ""
            else -> " "
        }

        return buildString {
            for (i in lines.indices) {
                val line = lines[i]
                if (i > 0) {
                    val prev = lines[i - 1]
                    if (sourceLang != LangCode.JA && sourceLang != LangCode.ZH && prev.endsWith("-")) {
                        // De-hyphenate wrapped Latin words: "trans-\nlate" -> "translate"
                        deleteCharAt(length - 1)
                    } else if (joiner.isNotEmpty()) {
                        append(joiner)
                    }
                }
                append(line)
            }
        }.replace(Regex("""\s{2,}"""), " ").trim()
    }

    /**
     * Filters UI chrome and stray OCR icon noise on digital screenshots while preserving
     * real words, prices, and single-glyph CJK buttons (e.g., 開, 閉, 次, 買).
     */
    fun isNoiseBlock(
        text: String,
        box: NormRect,
        isDigitalScreen: Boolean,
    ): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return true

        // Skip Android status bar region on digital screen captures (clock, signal, battery).
        if (isDigitalScreen && box.bottom <= 0.045f) return true
        if (isDigitalScreen && (CLOCK_PATTERN.matches(clean) || SPEED_PATTERN.matches(clean))) return true
        if (isDigitalScreen && box.top <= 0.06f && BATTERY_PATTERN.matches(clean)) return true

        // Skip lone punctuation/symbols unless it contains a currency or unit digit.
        if (PURE_PUNCT_OR_SYMBOLS.matches(clean)) return true

        // Tiny stray single non-CJK ASCII char artifacts (usually icons misread as 'O', 'l', 'I').
        if (clean.length == 1) {
            val ch = clean[0]
            val isCjk = VerticalTextGrouper.containsCjk(clean)
            if (!isCjk && !ch.isDigit() && box.area < 0.0025f) return true
        }

        return false
    }

    /**
     * Prevents non-target UI clutter (e.g., Reddit tabs, buttons, English titles, dates) from
     * flooding OCR/NMT when scanning a specific non-Latin script such as Japanese, Korean,
     * Chinese, or Devanagari. Keeps blocks containing currencies or units so travelers still
     * see live price/unit conversions on mixed menus.
     */
    fun matchesSourceOrConvertible(
        text: String,
        sourceLang: LangCode,
        allowCurrency: Boolean,
        allowUnits: Boolean,
    ): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false

        val scriptMatch = when (sourceLang.script) {
            ScriptType.JAPANESE -> clean.any { c ->
                val code = c.code
                code in 0x3040..0x30FF || code in 0x4E00..0x9FFF
            }
            ScriptType.KOREAN -> clean.any { c ->
                val code = c.code
                code in 0xAC00..0xD7AF || code in 0x3130..0x318F
            }
            ScriptType.CHINESE -> clean.any { it.code in 0x4E00..0x9FFF }
            ScriptType.DEVANAGARI -> clean.any { it.code in 0x0900..0x097F }
            ScriptType.LATIN -> true
        }
        if (scriptMatch) return true

        if (allowCurrency && CurrencyConverter.convertInline(clean).second.isNotEmpty()) return true
        if (allowUnits && UnitConverter.convertInline(clean).second.isNotEmpty()) return true
        return false
    }
}
