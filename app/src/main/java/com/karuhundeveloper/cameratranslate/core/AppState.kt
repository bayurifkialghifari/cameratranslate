package com.karuhundeveloper.cameratranslate.core

import com.karuhundeveloper.cameratranslate.engine.CurrencyConverter
import com.karuhundeveloper.cameratranslate.engine.FrameMetrics
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ModelState
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class UiState(
    val mode: ScanMode = ScanMode.STANDARD,
    val sourceLang: LangCode = LangCode.JA,
    val targetLang: LangCode = LangCode.ID,
    val targetCurrency: String = "IDR",
    val autoCurrency: Boolean = true,
    val autoUnits: Boolean = true,
    val inpaintEnabled: Boolean = true,
    val ratesPerUsd: Map<String, Double> = CurrencyConverter.DEFAULT_PER_USD,
    val ratesSource: String = "",
    val modelStates: Map<String, ModelState> = emptyMap(),
    val metrics: FrameMetrics = FrameMetrics(),
    val liveBlocks: List<TrackedBlock> = emptyList(),
    val isFrozen: Boolean = false,
    val isBubbleRunning: Boolean = false,
    val history: List<TranslationEntry> = emptyList(),
) {
    val activePairOfflineReady: Boolean
        get() {
            val srcReady = sourceLang == LangCode.EN || modelStates[sourceLang.bcp47] == ModelState.READY
            val dstReady = targetLang == LangCode.EN || modelStates[targetLang.bcp47] == ModelState.READY
            return srcReady && dstReady
        }

    val downloadedPackCount: Int
        get() = modelStates.values.count { it == ModelState.READY }
}

/** Process-wide reactive state shared between Compose UI, CameraX analyzer, and Floating Bubble. */
object AppState {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val log = TranslationLog()

    fun hydrate(prefs: Prefs) {
        _state.update {
            it.copy(
                mode = prefs.loadMode(),
                sourceLang = prefs.loadSourceLang(),
                targetLang = prefs.loadTargetLang(),
                targetCurrency = prefs.loadTargetCurrency(),
                autoCurrency = prefs.loadAutoCurrency(),
                autoUnits = prefs.loadAutoUnits(),
                inpaintEnabled = prefs.loadInpaintEnabled(),
                ratesPerUsd = prefs.loadRates(),
                ratesSource = prefs.loadRatesSource(),
            )
        }
    }

    fun setMode(mode: ScanMode, prefs: Prefs) {
        prefs.saveMode(mode)
        _state.update { it.copy(mode = mode) }
    }

    fun setSourceLang(lang: LangCode, prefs: Prefs) {
        prefs.saveSourceLang(lang)
        _state.update { it.copy(sourceLang = lang) }
    }

    fun setTargetLang(lang: LangCode, prefs: Prefs) {
        prefs.saveTargetLang(lang)
        _state.update { it.copy(targetLang = lang) }
    }

    fun swapLanguages(prefs: Prefs) {
        val current = _state.value
        prefs.saveSourceLang(current.targetLang)
        prefs.saveTargetLang(current.sourceLang)
        _state.update { it.copy(sourceLang = current.targetLang, targetLang = current.sourceLang) }
    }

    fun setTargetCurrency(code: String, prefs: Prefs) {
        prefs.saveTargetCurrency(code)
        _state.update { it.copy(targetCurrency = code.uppercase()) }
    }

    fun setAutoCurrency(enabled: Boolean, prefs: Prefs) {
        prefs.saveAutoCurrency(enabled)
        _state.update { it.copy(autoCurrency = enabled) }
    }

    fun setAutoUnits(enabled: Boolean, prefs: Prefs) {
        prefs.saveAutoUnits(enabled)
        _state.update { it.copy(autoUnits = enabled) }
    }

    fun setInpaintEnabled(enabled: Boolean, prefs: Prefs) {
        prefs.saveInpaintEnabled(enabled)
        _state.update { it.copy(inpaintEnabled = enabled) }
    }

    fun updateRates(rates: Map<String, Double>, sourceLabel: String, prefs: Prefs) {
        prefs.saveRates(rates, sourceLabel)
        _state.update { it.copy(ratesPerUsd = rates, ratesSource = sourceLabel) }
    }

    fun resetRates(prefs: Prefs) {
        prefs.clearCustomRates()
        _state.update { it.copy(ratesPerUsd = CurrencyConverter.DEFAULT_PER_USD, ratesSource = "") }
    }

    fun setModelStates(states: Map<String, ModelState>) {
        _state.update { it.copy(modelStates = states) }
    }

    fun updateModelState(code: String, state: ModelState) {
        _state.update { it.copy(modelStates = it.modelStates + (code to state)) }
    }

    fun setLiveOutput(blocks: List<TrackedBlock>, metrics: FrameMetrics) {
        _state.update { it.copy(liveBlocks = blocks, metrics = metrics) }
    }

    fun clearLiveOutput() {
        _state.update { it.copy(liveBlocks = emptyList(), metrics = FrameMetrics()) }
    }

    fun setFrozen(frozen: Boolean) {
        _state.update { it.copy(isFrozen = frozen) }
    }

    fun setBubbleRunning(running: Boolean) {
        _state.update { it.copy(isBubbleRunning = running) }
    }

    fun recordCapture(block: TrackedBlock, fromBubble: Boolean = false) {
        val s = _state.value
        val updated = log.add(
            sourceLang = s.sourceLang,
            targetLang = s.targetLang,
            mode = s.mode,
            original = block.text,
            translated = block.displayText,
            conversions = block.conversions,
            fromBubble = fromBubble,
        )
        _state.update { it.copy(history = updated) }
    }

    fun clearHistory() {
        _state.update { it.copy(history = log.clear()) }
    }
}
