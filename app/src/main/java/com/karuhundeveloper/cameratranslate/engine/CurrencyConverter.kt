package com.karuhundeveloper.cameratranslate.engine

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Pure-Kotlin offline currency detector & converter.
 * Detects common travel currencies (JPY, USD, EUR, KRW, GBP, CNY, THB, SGD, MYR, AUD, TWD)
 * and replaces them inline with the user's target currency (default IDR / Rp).
 */
object CurrencyConverter {

    /** Approximate seeded offline FX rates relative to 1 USD (updated manually or on user refresh). */
    val DEFAULT_PER_USD: Map<String, Double> = linkedMapOf(
        "USD" to 1.0,
        "IDR" to 16200.0,
        "JPY" to 154.0,
        "KRW" to 1390.0,
        "CNY" to 7.25,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "THB" to 34.5,
        "SGD" to 1.34,
        "MYR" to 4.45,
        "AUD" to 1.54,
        "TWD" to 32.3,
    )

    val SUPPORTED_TARGETS = listOf("IDR", "USD", "EUR", "JPY", "SGD", "MYR", "THB", "KRW", "GBP")

    private val SYMBOL_TO_CODE = mapOf(
        "¥" to "JPY",
        "￥" to "JPY",
        "円" to "JPY",
        "$" to "USD",
        "＄" to "USD",
        "€" to "EUR",
        "£" to "GBP",
        "₩" to "KRW",
        "원" to "KRW",
        "฿" to "THB",
        "元" to "CNY",
    )

    private val CODE_DISPLAY = mapOf(
        "IDR" to "Rp",
        "USD" to "$",
        "EUR" to "€",
        "JPY" to "¥",
        "KRW" to "₩",
        "GBP" to "£",
        "CNY" to "CN¥",
        "THB" to "฿",
        "SGD" to "S$",
        "MYR" to "RM",
        "AUD" to "A$",
        "TWD" to "NT$",
    )

    // Matches prefix forms: ¥1,200 | $15.99 | USD 19.50 | SGD 12.00 | RM 25.90 | €12,50 | ₩15,000 | NT$250
    private val PREFIX_PATTERN = Regex(
        """(?i)(NT\$|S\$|A\$|US\$|HK\$|RM|USD|EUR|GBP|JPY|KRW|CNY|RMB|THB|SGD|MYR|AUD|TWD|¥|￥|\$|＄|€|£|₩|฿)\s?(\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)""",
    )

    // Matches suffix forms: 1,200円 | 15000원 | 120元 | 45.00 USD | 1,200 JPY
    // CJK symbols (円/원/元) are not word characters in Java regex, so only apply \b to alpha codes.
    private val SUFFIX_PATTERN = Regex(
        """(?i)(\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s?(円|원|元|(?:USD|EUR|GBP|JPY|KRW|CNY|RMB|THB|SGD|MYR|AUD|TWD)\b)""",
    )

    /**
     * Scans [text] for foreign currency amounts, converts each into [targetCurrency] using
     * [ratesPerUsd], and returns the rewritten string plus the list of conversions.
     */
    fun convertInline(
        text: String,
        targetCurrency: String = "IDR",
        ratesPerUsd: Map<String, Double> = DEFAULT_PER_USD,
        preferCnyForYenSymbol: Boolean = false,
    ): Pair<String, List<ConvertedValue>> {
        val target = targetCurrency.uppercase(Locale.ROOT)
        val targetRate = ratesPerUsd[target] ?: DEFAULT_PER_USD[target] ?: return text to emptyList()
        val found = ArrayList<ConvertedValue>()

        fun handle(rawToken: String, codeRaw: String, amountRaw: String): String {
            val code = resolveCode(codeRaw, preferCnyForYenSymbol)
            if (code == null || code == target) return rawToken
            val srcRate = ratesPerUsd[code] ?: DEFAULT_PER_USD[code] ?: return rawToken
            val amount = parseNumber(amountRaw) ?: return rawToken
            if (amount <= 0.0) return rawToken

            val converted = (amount / srcRate) * targetRate
            val formatted = formatAmount(converted, target)
            found.add(ConvertedValue(original = rawToken.trim(), converted = formatted, isCurrency = true))
            return formatted
        }

        // First replace prefix forms, skipping any token already formatted as target.
        var out = PREFIX_PATTERN.replace(text) { m ->
            val raw = m.value
            val sym = m.groupValues[1]
            val num = m.groupValues[2]
            handle(raw, sym, num)
        }

        // Avoid double-converting tokens we already turned into target format.
        out = SUFFIX_PATTERN.replace(out) { m ->
            val raw = m.value
            val num = m.groupValues[1]
            val sym = m.groupValues[2]
            handle(raw, sym, num)
        }

        return out to found
    }

    /** Returns direct conversion factor: 1 [fromCode] = ? [toCode]. */
    fun directRate(
        fromCode: String,
        toCode: String,
        ratesPerUsd: Map<String, Double> = DEFAULT_PER_USD,
    ): Double {
        val from = ratesPerUsd[fromCode.uppercase(Locale.ROOT)] ?: DEFAULT_PER_USD[fromCode.uppercase(Locale.ROOT)] ?: 1.0
        val to = ratesPerUsd[toCode.uppercase(Locale.ROOT)] ?: DEFAULT_PER_USD[toCode.uppercase(Locale.ROOT)] ?: 1.0
        return to / from
    }

    private fun resolveCode(token: String, preferCnyForYenSymbol: Boolean): String? {
        val upper = token.uppercase(Locale.ROOT)
        return when (upper) {
            "US$" -> "USD"
            "S$" -> "SGD"
            "A$" -> "AUD"
            "NT$" -> "TWD"
            "HK$" -> "USD" // fallback not in primary table
            "RM" -> "MYR"
            "RMB" -> "CNY"
            "¥", "￥" -> if (preferCnyForYenSymbol) "CNY" else "JPY"
            else -> SYMBOL_TO_CODE[token] ?: upper.takeIf { DEFAULT_PER_USD.containsKey(it) }
        }
    }

    /**
     * Parses both US (`1,234.56`) and European (`1.234,56` or `12,50`) number strings cleanly.
     */
    internal fun parseNumber(raw: String): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')

        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) {
                    // European: 1.234,56
                    s.replace(".", "").replace(",", ".")
                } else {
                    // US/JP: 1,234.56
                    s.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val after = s.length - lastComma - 1
                if (after == 2 && s.count { it == ',' } == 1) {
                    // 12,50 -> decimal comma
                    s.replace(",", ".")
                } else {
                    // 1,200 or 12,345,678 -> thousands separator
                    s.replace(",", "")
                }
            }
            lastDot >= 0 -> {
                val after = s.length - lastDot - 1
                if (after == 3 && s.count { it == '.' } >= 1) {
                    // 15.000 -> thousands separator
                    s.replace(".", "")
                } else {
                    s
                }
            }
            else -> s
        }

        return normalized.toDoubleOrNull()
    }

    fun formatAmount(value: Double, currencyCode: String): String {
        val code = currencyCode.uppercase(Locale.ROOT)
        val prefix = CODE_DISPLAY[code] ?: "$code "
        return when (code) {
            "IDR" -> {
                val rounded = if (value >= 1000.0) {
                    ((value / 100.0).roundToLong() * 100L)
                } else {
                    value.roundToLong()
                }
                "$prefix${formatThousands(rounded, '.')}"
            }
            "JPY", "KRW", "TWD" -> "$prefix${formatThousands(value.roundToLong(), ',')}"
            else -> String.format(Locale.US, "%s%.2f", prefix, value)
        }
    }

    private fun formatThousands(value: Long, sep: Char): String {
        val raw = value.toString()
        val sb = StringBuilder(raw.length + 4)
        var count = 0
        for (i in raw.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(sep)
            sb.append(raw[i])
            count++
        }
        return sb.reverse().toString()
    }
}
