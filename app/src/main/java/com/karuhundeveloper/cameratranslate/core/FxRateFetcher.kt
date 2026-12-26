package com.karuhundeveloper.cameratranslate.core

import com.karuhundeveloper.cameratranslate.engine.CurrencyConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Strictly user-triggered offline FX table refresher.
 * Fetches public rates from open.er-api.com (no API key) ONLY when the user taps Refresh.
 */
object FxRateFetcher {
    suspend fun fetchUsdRates(): Result<Pair<Map<String, Double>, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://open.er-api.com/v6/latest/USD")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val ratesObj = root.getJSONObject("rates")
                val merged = LinkedHashMap<String, Double>(CurrencyConverter.DEFAULT_PER_USD)
                for (key in CurrencyConverter.DEFAULT_PER_USD.keys) {
                    val v = ratesObj.optDouble(key, -1.0)
                    if (v > 0.0) merged[key] = v
                }
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                merged to "open.er-api.com ($stamp)"
            } finally {
                conn.disconnect()
            }
        }
    }
}
