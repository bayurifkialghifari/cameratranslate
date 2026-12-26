package com.karuhundeveloper.cameratranslate.core

import android.content.Context
import com.karuhundeveloper.cameratranslate.engine.CurrencyConverter
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import org.json.JSONObject

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("cameratranslate_prefs", Context.MODE_PRIVATE)

    fun loadMode(): ScanMode {
        val raw = sp.getString(KEY_MODE, ScanMode.STANDARD.name)
        return runCatching { ScanMode.valueOf(raw ?: ScanMode.STANDARD.name) }.getOrDefault(ScanMode.STANDARD)
    }

    fun saveMode(mode: ScanMode) {
        sp.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun loadSourceLang(): LangCode = LangCode.fromCode(sp.getString(KEY_SRC_LANG, LangCode.JA.bcp47))

    fun saveSourceLang(lang: LangCode) {
        sp.edit().putString(KEY_SRC_LANG, lang.bcp47).apply()
    }

    fun loadTargetLang(): LangCode = LangCode.fromCode(sp.getString(KEY_DST_LANG, LangCode.ID.bcp47))

    fun saveTargetLang(lang: LangCode) {
        sp.edit().putString(KEY_DST_LANG, lang.bcp47).apply()
    }

    fun loadTargetCurrency(): String = sp.getString(KEY_TARGET_FX, "IDR") ?: "IDR"

    fun saveTargetCurrency(code: String) {
        sp.edit().putString(KEY_TARGET_FX, code.uppercase()).apply()
    }

    fun loadAutoCurrency(): Boolean = sp.getBoolean(KEY_AUTO_FX, true)
    fun saveAutoCurrency(enabled: Boolean) {
        sp.edit().putBoolean(KEY_AUTO_FX, enabled).apply()
    }

    fun loadAutoUnits(): Boolean = sp.getBoolean(KEY_AUTO_UNITS, true)
    fun saveAutoUnits(enabled: Boolean) {
        sp.edit().putBoolean(KEY_AUTO_UNITS, enabled).apply()
    }

    fun loadInpaintEnabled(): Boolean = sp.getBoolean(KEY_INPAINT, true)
    fun saveInpaintEnabled(enabled: Boolean) {
        sp.edit().putBoolean(KEY_INPAINT, enabled).apply()
    }

    fun loadRates(): Map<String, Double> {
        val json = sp.getString(KEY_RATES_JSON, null) ?: return CurrencyConverter.DEFAULT_PER_USD
        return runCatching {
            val obj = JSONObject(json)
            val map = LinkedHashMap<String, Double>(CurrencyConverter.DEFAULT_PER_USD)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optDouble(k, -1.0)
                if (v > 0.0) map[k] = v
            }
            map
        }.getOrDefault(CurrencyConverter.DEFAULT_PER_USD)
    }

    fun saveRates(rates: Map<String, Double>, sourceLabel: String) {
        val obj = JSONObject()
        for ((k, v) in rates) obj.put(k, v)
        sp.edit()
            .putString(KEY_RATES_JSON, obj.toString())
            .putString(KEY_RATES_SOURCE, sourceLabel)
            .apply()
    }

    fun loadRatesSource(): String = sp.getString(KEY_RATES_SOURCE, "") ?: ""

    fun clearCustomRates() {
        sp.edit()
            .remove(KEY_RATES_JSON)
            .remove(KEY_RATES_SOURCE)
            .apply()
    }

    companion object {
        private const val KEY_MODE = "scan_mode"
        private const val KEY_SRC_LANG = "src_lang"
        private const val KEY_DST_LANG = "dst_lang"
        private const val KEY_TARGET_FX = "target_fx"
        private const val KEY_AUTO_FX = "auto_fx"
        private const val KEY_AUTO_UNITS = "auto_units"
        private const val KEY_INPAINT = "inpaint_bg"
        private const val KEY_RATES_JSON = "rates_json"
        private const val KEY_RATES_SOURCE = "rates_source"
    }
}
