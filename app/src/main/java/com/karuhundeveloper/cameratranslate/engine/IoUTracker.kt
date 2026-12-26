package com.karuhundeveloper.cameratranslate.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin IoU bounding-box tracker that prevents AR overlay flicker AND stops live
 * translations from flip-flopping on minor 1–2 char OCR jitter.
 *
 * Key stabilization mechanisms:
 * - Fuzzy text lock: if incoming OCR is >= [lockSimilarity] similar to the tracked text
 *   (ignoring whitespace & punctuation), reuse the locked translation instead of re-running NMT.
 * - Confirmation hysteresis: genuinely different text on an existing box must appear for
 *   [switchConfirmFrames] consecutive ticks before replacing the displayed translation.
 * - Full state retention on missed frames: preserves `displayText` and `conversions` so
 *   converted prices (e.g. `Rp126.000`) never blink back to `¥1,200` during brief blur.
 * - Box deadzone + EMA smoothing: suppresses sub-pixel wobble so wrapped lines stay still.
 */
class IoUTracker(
    private val matchThreshold: Float = 0.30f,
    private val boxAlpha: Float = 0.38f,
    private val maxMissedFrames: Int = 3,
    private val lockSimilarity: Float = 0.72f,
    private val switchConfirmFrames: Int = 2,
    private val boxDeadzone: Float = 0.008f,
) {
    data class Match(
        val id: Long,
        val raw: OcrBlock,
        val smoothedBox: NormRect,
        val reuseTranslation: String?,
        val reuseDisplayText: String?,
        val reuseConversions: List<ConvertedValue>?,
        val wasReusedTranslated: Boolean,
        val previousBgArgb: Int?,
        val previousInkArgb: Int?,
        val pendingText: String? = null,
        val pendingCount: Int = 0,
    )

    private data class Track(
        val id: Long,
        val text: String,
        val translatedText: String,
        val displayText: String,
        val conversions: List<ConvertedValue>,
        val isTranslated: Boolean,
        val isVertical: Boolean,
        val box: NormRect,
        val bgArgb: Int,
        val inkArgb: Int,
        val missedFrames: Int,
        val pendingText: String? = null,
        val pendingCount: Int = 0,
    )

    private var nextId = 1L
    private var tracks: List<Track> = emptyList()

    fun reset() {
        tracks = emptyList()
    }

    fun match(detections: List<OcrBlock>): Pair<List<Match>, List<TrackedBlock>> {
        val usedTracks = BooleanArray(tracks.size)
        val matches = ArrayList<Match>(detections.size)

        for (det in detections) {
            var bestIdx = -1
            var bestScore = matchThreshold
            for (i in tracks.indices) {
                if (usedTracks[i]) continue
                val t = tracks[i]
                val iou = det.box.iou(t.box)
                if (iou >= bestScore) {
                    bestScore = iou
                    bestIdx = i
                }
            }

            if (bestIdx >= 0) {
                usedTracks[bestIdx] = true
                val prev = tracks[bestIdx]
                val smoothed = smoothBox(prev.box, det.box, bestScore)
                val sim = similarity(det.text, prev.text)

                if (prev.isTranslated && sim >= lockSimilarity) {
                    // Close enough OCR wobble -> keep locked translation completely steady!
                    matches.add(
                        Match(
                            id = prev.id,
                            raw = det,
                            smoothedBox = smoothed,
                            reuseTranslation = prev.translatedText,
                            reuseDisplayText = prev.displayText,
                            reuseConversions = prev.conversions,
                            wasReusedTranslated = true,
                            previousBgArgb = prev.bgArgb,
                            previousInkArgb = prev.inkArgb,
                            pendingText = null,
                            pendingCount = 0,
                        ),
                    )
                } else if (prev.isTranslated) {
                    // Text looks different — wait for consecutive confirmation before switching.
                    val normCand = canonical(det.text)
                    val isSamePending = prev.pendingText != null && similarity(normCand, prev.pendingText) >= 0.78f
                    val nextCount = if (isSamePending) prev.pendingCount + 1 else 1
                    if (nextCount < switchConfirmFrames) {
                        matches.add(
                            Match(
                                id = prev.id,
                                raw = det.copy(text = prev.text),
                                smoothedBox = smoothed,
                                reuseTranslation = prev.translatedText,
                                reuseDisplayText = prev.displayText,
                                reuseConversions = prev.conversions,
                                wasReusedTranslated = true,
                                previousBgArgb = prev.bgArgb,
                                previousInkArgb = prev.inkArgb,
                                pendingText = normCand,
                                pendingCount = nextCount,
                            ),
                        )
                    } else {
                        matches.add(
                            Match(
                                id = prev.id,
                                raw = det,
                                smoothedBox = smoothed,
                                reuseTranslation = null,
                                reuseDisplayText = null,
                                reuseConversions = null,
                                wasReusedTranslated = false,
                                previousBgArgb = prev.bgArgb,
                                previousInkArgb = prev.inkArgb,
                                pendingText = null,
                                pendingCount = 0,
                            ),
                        )
                    }
                } else {
                    matches.add(
                        Match(
                            id = prev.id,
                            raw = det,
                            smoothedBox = smoothed,
                            reuseTranslation = null,
                            reuseDisplayText = null,
                            reuseConversions = null,
                            wasReusedTranslated = false,
                            previousBgArgb = prev.bgArgb,
                            previousInkArgb = prev.inkArgb,
                        ),
                    )
                }
            } else {
                matches.add(
                    Match(
                        id = nextId++,
                        raw = det,
                        smoothedBox = det.box,
                        reuseTranslation = null,
                        reuseDisplayText = null,
                        reuseConversions = null,
                        wasReusedTranslated = false,
                        previousBgArgb = null,
                        previousInkArgb = null,
                    ),
                )
            }
        }

        // Preserve FULL TrackedBlock (including displayText + price conversions!) during hysteresis hold.
        val stale = ArrayList<TrackedBlock>()
        for (i in tracks.indices) {
            if (usedTracks[i]) continue
            val t = tracks[i]
            val missed = t.missedFrames + 1
            if (missed <= maxMissedFrames) {
                stale.add(
                    TrackedBlock(
                        id = t.id,
                        text = t.text,
                        translatedText = t.translatedText,
                        displayText = t.displayText,
                        box = t.box,
                        bgArgb = t.bgArgb,
                        inkArgb = t.inkArgb,
                        isTranslated = t.isTranslated,
                        isVertical = t.isVertical,
                        conversions = t.conversions,
                        missedFrames = missed,
                    ),
                )
            }
        }

        return matches to stale
    }

    /** Commits finalized blocks + optional pending text-change counters back into tracker state. */
    fun commit(
        blocks: List<TrackedBlock>,
        pendingById: Map<Long, Pair<String?, Int>> = emptyMap(),
    ) {
        tracks = blocks.map {
            val pending = pendingById[it.id]
            Track(
                id = it.id,
                text = it.text,
                translatedText = it.translatedText,
                displayText = it.displayText,
                conversions = it.conversions,
                isTranslated = it.isTranslated,
                isVertical = it.isVertical,
                box = it.box,
                bgArgb = it.bgArgb,
                inkArgb = it.inkArgb,
                missedFrames = it.missedFrames,
                pendingText = pending?.first,
                pendingCount = pending?.second ?: 0,
            )
        }
    }

    private fun smoothBox(prev: NormRect, next: NormRect, iou: Float): NormRect {
        val delta = max(
            max(abs(prev.left - next.left), abs(prev.top - next.top)),
            max(abs(prev.right - next.right), abs(prev.bottom - next.bottom)),
        )
        if (delta < boxDeadzone) return prev
        val alpha = if (iou < 0.65f) 0.78f else boxAlpha
        return prev.lerp(next, alpha)
    }

    /**
     * Similarity in [0..1] after stripping spaces & punctuation so minor OCR flicker
     * (`"¥1,200"` vs `"¥1.200."` or `"Ramen\nSoup"` vs `"Ramen Soup"`) does not re-trigger NMT.
     */
    internal fun similarity(a: String, b: String): Float {
        val ca = canonical(a)
        val cb = canonical(b)
        if (ca == cb) return 1f
        if (ca.isEmpty() || cb.isEmpty()) return 0f

        val maxLen = max(ca.length, cb.length)
        if (maxLen > 120) {
            // Fast Dice bigram overlap for long paragraphs
            val sa = bigrams(ca)
            val sb = bigrams(cb)
            if (sa.isEmpty() || sb.isEmpty()) return 0f
            val intersect = sa.count { sb.contains(it) }
            return (2f * intersect) / (sa.size + sb.size)
        }

        val dist = levenshtein(ca, cb)
        return (1f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    private fun canonical(s: String): String =
        s.lowercase().replace(Regex("""[\p{P}\p{S}\s]+"""), "")

    private fun bigrams(s: String): HashSet<String> {
        val set = HashSet<String>(s.length)
        for (i in 0 until s.length - 1) set.add(s.substring(i, i + 2))
        return set
    }

    private fun levenshtein(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        var prev = IntArray(m + 1) { it }
        var curr = IntArray(m + 1)
        for (i in 1..n) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..m) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[m]
    }
}
