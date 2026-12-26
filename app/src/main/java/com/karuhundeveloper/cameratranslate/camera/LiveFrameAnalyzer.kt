package com.karuhundeveloper.cameratranslate.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.translate.TranslationPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX [ImageAnalysis.Analyzer] enforcing:
 * - Non-blocking drop when busy (paired with STRATEGY_KEEP_ONLY_LATEST).
 * - Thermal/battery throttling: OCR runs every ~260 ms (~3.8 Hz) instead of 60 FPS.
 * - Downscaled upright Bitmap (~960 px max edge) for fast mid-range OCR + edge sampling.
 */
class LiveFrameAnalyzer(
    private val pipeline: TranslationPipeline,
    private val scope: CoroutineScope,
    private val minIntervalMs: Long = 260L,
    private val maxEdgePx: Int = 960,
    private val onTickComplete: () -> Unit = {},
) : ImageAnalysis.Analyzer {

    private val busy = AtomicBoolean(false)
    @Volatile
    private var lastDispatchMs = 0L

    override fun analyze(image: ImageProxy) {
        val state = AppState.state.value
        val now = SystemClock.elapsedRealtime()
        if (state.isFrozen || now - lastDispatchMs < minIntervalMs || !busy.compareAndSet(false, true)) {
            image.close()
            return
        }

        lastDispatchMs = now
        val rotation = image.imageInfo.rotationDegrees
        val upright = runCatching {
            val raw = image.toBitmap()
            prepareBitmap(raw, rotation, maxEdgePx)
        }.getOrNull()

        image.close()
        if (upright == null) {
            busy.set(false)
            return
        }

        scope.launch(Dispatchers.Default) {
            try {
                val latestConfig = AppState.state.value
                if (!latestConfig.isFrozen) {
                    val (blocks, metrics) = pipeline.process(
                        frame = upright,
                        config = latestConfig,
                        sampleInpaint = latestConfig.inpaintEnabled,
                        reuseTracker = true,
                    )
                    if (!AppState.state.value.isFrozen) {
                        AppState.setLiveOutput(blocks, metrics)
                        onTickComplete()
                    }
                }
            } catch (_: Throwable) {
                // Keep analyzer resilient if a frame fails mid-lifecycle.
            } finally {
                upright.recycle()
                busy.set(false)
            }
        }
    }

    private fun prepareBitmap(src: Bitmap, rotationDeg: Int, maxEdge: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        val scale = if (longest > maxEdge) maxEdge.toFloat() / longest else 1f
        val matrix = Matrix().apply {
            if (scale < 0.999f) postScale(scale, scale)
            if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
        }
        val transformed = Bitmap.createBitmap(src, 0, 0, w, h, matrix, true)
        if (transformed !== src) src.recycle()
        return transformed
    }
}
