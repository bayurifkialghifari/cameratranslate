package com.karuhundeveloper.cameratranslate.engine

/**
 * Pure-Kotlin IoU bounding-box tracker that prevents AR overlay flicker and avoids
 * re-translating unchanged text across frames.
 *
 * - Matches each incoming OCR box against previous tracks using maximum IoU >= [matchThreshold].
 * - Smooths matched box coordinates with exponential moving average ([boxAlpha]).
 * - Retains unmatched tracks for up to [maxMissedFrames] ticks (hysteresis) so brief glare
 *   or motion blur does not make labels blink in and out.
 */
class IoUTracker(
    private val matchThreshold: Float = 0.30f,
    private val boxAlpha: Float = 0.55f,
    private val maxMissedFrames: Int = 2,
) {
    data class Match(
        val id: Long,
        val raw: OcrBlock,
        val smoothedBox: NormRect,
        val reuseTranslation: String?,
        val wasReusedTranslated: Boolean,
        val previousBgArgb: Int?,
        val previousInkArgb: Int?,
    )

    private data class Track(
        val id: Long,
        val text: String,
        val translatedText: String,
        val isTranslated: Boolean,
        val box: NormRect,
        val bgArgb: Int,
        val inkArgb: Int,
        val missedFrames: Int,
    )

    private var nextId = 1L
    private var tracks: List<Track> = emptyList()

    fun reset() {
        tracks = emptyList()
    }

    /**
     * Pairs incoming [detections] against active tracks and reports which boxes can reuse
     * their existing translation without invoking the NMT model again.
     */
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
                val sameText = normalize(det.text) == normalize(prev.text)
                val jump = det.box.iou(prev.box) < 0.72f
                val alpha = if (jump) 0.80f else boxAlpha
                matches.add(
                    Match(
                        id = prev.id,
                        raw = det,
                        smoothedBox = prev.box.lerp(det.box, alpha),
                        reuseTranslation = if (sameText && prev.isTranslated) prev.translatedText else null,
                        wasReusedTranslated = sameText && prev.isTranslated,
                        previousBgArgb = prev.bgArgb,
                        previousInkArgb = prev.inkArgb,
                    ),
                )
            } else {
                matches.add(
                    Match(
                        id = nextId++,
                        raw = det,
                        smoothedBox = det.box,
                        reuseTranslation = null,
                        wasReusedTranslated = false,
                        previousBgArgb = null,
                        previousInkArgb = null,
                    ),
                )
            }
        }

        // Carry forward recently unseen tracks for hysteresis anti-flicker hold.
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
                        displayText = t.translatedText.ifBlank { t.text },
                        box = t.box,
                        bgArgb = t.bgArgb,
                        inkArgb = t.inkArgb,
                        isTranslated = t.isTranslated,
                        isVertical = false,
                        conversions = emptyList(),
                        missedFrames = missed,
                    ),
                )
            }
        }

        return matches to stale
    }

    /** Commits the finalized overlay list back into tracker state for the next OCR tick. */
    fun commit(blocks: List<TrackedBlock>) {
        tracks = blocks.map {
            Track(
                id = it.id,
                text = it.text,
                translatedText = it.translatedText,
                isTranslated = it.isTranslated,
                box = it.box,
                bgArgb = it.bgArgb,
                inkArgb = it.inkArgb,
                missedFrames = it.missedFrames,
            )
        }
    }

    private fun normalize(s: String): String = s.trim().replace(Regex("\\s+"), " ")
}
