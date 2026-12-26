package com.karuhundeveloper.cameratranslate.overlay

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.karuhundeveloper.cameratranslate.MainActivity
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.core.Prefs
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import com.karuhundeveloper.cameratranslate.ocr.MlKitOcrEngine
import com.karuhundeveloper.cameratranslate.translate.MlKitTranslator
import com.karuhundeveloper.cameratranslate.translate.TranslationPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Upgraded Foreground MediaProjection service for Floating Screen Translate.
 *
 * Improvements over v0.1:
 * - Captures, downscales (max 1280 px), and runs OCR/NMT on Dispatchers.Default (no main-thread jank).
 * - Disables camera moiré blur on crisp digital screenshots (isDigitalCapture = true).
 * - Caches last frame so re-scanning a static screen still succeeds.
 * - Shows a live Acid Volt (ready) / Amber (model needed) status dot on the bubble.
 * - Snaps bubble cleanly to the nearest screen edge after dragging.
 * - Long-press bubble opens a compact quick-control pill (Scan / Swap / Manga / Models / Stop).
 * - Honest warning banner when the active language pack is not downloaded, with tap-to-open Models & FX.
 */
class ScreenTranslateService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: Prefs
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var bubbleContainer: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var statusDot: View? = null
    private var quickMenuView: View? = null
    private var overlayView: FloatingOverlayView? = null

    private var screenW = 1080
    private var screenH = 2400
    private var densityDpi = 420
    private var isScanning = false
    private var lastCapturedFrame: Bitmap? = null

    private val ocrEngine = MlKitOcrEngine()
    private val translator = MlKitTranslator()
    private val pipeline = TranslationPipeline(ocrEngine, translator)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
        readDisplayMetrics()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = mgr.getMediaProjection(resultCode, data)?.apply {
            registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopSelf()
                    }
                },
                handler,
            )
        }

        setupCaptureSurface()
        showBubble()
        refreshBubbleStatusDot()
        AppState.setBubbleRunning(true)
        return START_NOT_STICKY
    }

    private fun readDisplayMetrics() {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(dm)
        screenW = dm.widthPixels.coerceAtLeast(1)
        screenH = dm.heightPixels.coerceAtLeast(1)
        densityDpi = dm.densityDpi
    }

    private fun setupCaptureSurface() {
        val proj = mediaProjection ?: return
        imageReader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 3)
        virtualDisplay = proj.createVirtualDisplay(
            "CameraTranslateOverlay",
            screenW,
            screenH,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            handler,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (bubbleContainer != null) return
        val sizePx = dp(56f)
        val dotSize = dp(13f)

        val root = FrameLayout(this)
        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_bubble_translate)
            val pad = dp(12f)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#101114"))
                setStroke(dp(2f), Color.parseColor("#C8F135"))
            }
            elevation = 16f
        }
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F5BE69"))
                setStroke(dp(1.8f), Color.parseColor("#101114"))
            }
            elevation = 20f
        }
        root.addView(icon, FrameLayout.LayoutParams(sizePx, sizePx))
        root.addView(
            dot,
            FrameLayout.LayoutParams(dotSize, dotSize).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = dp(2f)
                marginEnd = dp(2f)
            },
        )
        statusDot = dot

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sizePx - dp(12f)
            y = (screenH * 0.42f).toInt()
        }
        bubbleParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var longPressed = false
        val longPressRunnable = Runnable {
            if (!moved) {
                longPressed = true
                toggleQuickMenu()
            }
        }

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    longPressed = false
                    handler.postDelayed(longPressRunnable, 380L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                        dismissQuickMenu()
                    }
                    params.x = (startX + dx).coerceIn(0, screenW - sizePx)
                    params.y = (startY + dy).coerceIn(dp(24f), screenH - sizePx - dp(24f))
                    windowManager.updateViewLayout(root, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (moved) {
                        // Snap smoothly to nearest left/right edge
                        val margin = dp(10f)
                        params.x = if (params.x + sizePx / 2 < screenW / 2) margin else screenW - sizePx - margin
                        windowManager.updateViewLayout(root, params)
                    } else if (!longPressed) {
                        if (quickMenuView != null) {
                            dismissQuickMenu()
                        } else {
                            triggerScreenScan()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    true
                }
                else -> false
            }
        }

        bubbleContainer = root
        windowManager.addView(root, params)
    }

    private fun toggleQuickMenu() {
        if (quickMenuView != null) {
            dismissQuickMenu()
            return
        }
        val bParams = bubbleParams ?: return
        val state = AppState.state.value

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
            background = GradientDrawable().apply {
                cornerRadius = dp(24f).toFloat()
                setColor(Color.argb(244, 16, 17, 20))
                setStroke(dp(1.2f), Color.argb(110, 200, 241, 53))
            }
            elevation = 24f
        }

        fun addChip(label: String, highlight: Boolean = false, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(if (highlight) Color.parseColor("#101114") else Color.WHITE)
                setPadding(dp(11f), dp(7f), dp(11f), dp(7f))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16f).toFloat()
                    setColor(if (highlight) Color.parseColor("#C8F135") else Color.parseColor("#24272E"))
                }
                setOnClickListener {
                    dismissQuickMenu()
                    onClick()
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(6f) }
            bar.addView(tv, lp)
        }

        addChip(getString(R.string.bubble_scan), highlight = true) { triggerScreenScan() }
        addChip("${state.sourceLang.displayShort}↔${state.targetLang.displayShort}") {
            AppState.swapLanguages(prefs)
            refreshBubbleStatusDot()
            Toast.makeText(
                this,
                "${AppState.state.value.sourceLang.displayShort} → ${AppState.state.value.targetLang.displayShort}",
                Toast.LENGTH_SHORT,
            ).show()
        }
        val nextMode = if (state.mode == ScanMode.MANGA) ScanMode.STANDARD else ScanMode.MANGA
        addChip(if (state.mode == ScanMode.MANGA) getString(R.string.mode_manga) else getString(R.string.mode_standard)) {
            AppState.setMode(nextMode, prefs)
            Toast.makeText(this, nextMode.name, Toast.LENGTH_SHORT).show()
        }
        addChip(getString(R.string.bubble_models)) { openModelsInApp() }
        addChip("✕") { stopSelf() }

        val onRight = bParams.x > screenW / 2
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or if (onRight) Gravity.END else Gravity.START
            x = dp(12f)
            y = (bParams.y - dp(54f)).coerceAtLeast(dp(48f))
        }
        quickMenuView = bar
        windowManager.addView(bar, params)
    }

    private fun dismissQuickMenu() {
        val v = quickMenuView ?: return
        runCatching { windowManager.removeView(v) }
        quickMenuView = null
    }

    private fun refreshBubbleStatusDot() {
        scope.launch {
            val s = AppState.state.value
            val ready = withContext(Dispatchers.Default) {
                translator.isPairReady(s.sourceLang, s.targetLang)
            }
            (statusDot?.background as? GradientDrawable)?.setColor(
                if (ready) Color.parseColor("#C8F135") else Color.parseColor("#F5BE69"),
            )
        }
    }

    private fun triggerScreenScan() {
        if (isScanning) return
        if (overlayView != null) {
            dismissOverlay()
            return
        }
        dismissQuickMenu()
        isScanning = true
        bubbleContainer?.visibility = View.INVISIBLE

        scope.launch {
            delay(150)
            val frame = withContext(Dispatchers.Default) { captureBitmapDownscaled(1280) }
            bubbleContainer?.visibility = View.VISIBLE

            if (frame == null) {
                Toast.makeText(this@ScreenTranslateService, R.string.overlay_no_text, Toast.LENGTH_SHORT).show()
                isScanning = false
                return@launch
            }

            showOverlay(emptyList(), getString(R.string.overlay_scanning), warningBanner = false)
            val config = AppState.state.value
            val (blocks, metrics) = withContext(Dispatchers.Default) {
                runCatching {
                    pipeline.process(
                        frame = frame,
                        config = config,
                        sampleInpaint = config.inpaintEnabled,
                        reuseTracker = false,
                        isDigitalCapture = true,
                    )
                }.getOrDefault(emptyList<TrackedBlock>() to com.karuhundeveloper.cameratranslate.engine.FrameMetrics())
            }
            refreshBubbleStatusDot()

            if (blocks.isNotEmpty()) {
                blocks.take(5).forEach { AppState.recordCapture(it, fromBubble = true) }
                val banner = if (!metrics.modelReady) {
                    val missing = missingLangShort(config.sourceLang, config.targetLang)
                    getString(R.string.bubble_model_needed_banner, missing)
                } else {
                    getString(R.string.bubble_ready_banner, metrics.lastTotalMs, blocks.size)
                }
                showOverlay(blocks, banner, warningBanner = !metrics.modelReady)
            } else {
                showOverlay(emptyList(), getString(R.string.overlay_no_text), warningBanner = false)
                delay(1300)
                dismissOverlay()
            }
            isScanning = false
        }
    }

    private fun missingLangShort(src: LangCode, dst: LangCode): String =
        if (src != LangCode.EN && AppState.state.value.modelStates[src.bcp47] != com.karuhundeveloper.cameratranslate.engine.ModelState.READY) {
            src.displayShort
        } else {
            dst.displayShort
        }

    private fun captureBitmapDownscaled(maxEdge: Int): Bitmap? {
        val reader = imageReader ?: return lastCapturedFrame
        val image = runCatching { reader.acquireLatestImage() }.getOrNull()
        if (image != null) {
            try {
                val plane = image.planes[0]
                val buf = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * image.width
                val paddedW = image.width + rowPadding / pixelStride
                val raw = Bitmap.createBitmap(paddedW, image.height, Bitmap.Config.ARGB_8888)
                raw.copyPixelsFromBuffer(buf)
                val cropped = Bitmap.createBitmap(raw, 0, 0, image.width, image.height)
                if (cropped !== raw) raw.recycle()

                val longest = maxOf(cropped.width, cropped.height)
                val scaled = if (longest > maxEdge) {
                    val ratio = maxEdge.toFloat() / longest
                    val sw = (cropped.width * ratio).toInt().coerceAtLeast(1)
                    val sh = (cropped.height * ratio).toInt().coerceAtLeast(1)
                    val s = Bitmap.createScaledBitmap(cropped, sw, sh, true)
                    if (s !== cropped) cropped.recycle()
                    s
                } else {
                    cropped
                }
                lastCapturedFrame?.recycle()
                lastCapturedFrame = scaled
            } finally {
                image.close()
            }
        }
        return lastCapturedFrame
    }

    private fun showOverlay(
        blocks: List<TrackedBlock>,
        banner: String?,
        warningBanner: Boolean,
    ) {
        val existing = overlayView
        if (existing != null) {
            existing.update(blocks, AppState.state.value.inpaintEnabled, banner, warningBanner)
            return
        }

        val view = FloatingOverlayView(
            context = this,
            onDismiss = { dismissOverlay() },
            onCopyText = { text ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("CameraTranslate", text))
                Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
            },
            onOpenModels = {
                dismissOverlay()
                openModelsInApp()
            },
        )
        view.update(blocks, AppState.state.value.inpaintEnabled, banner, warningBanner)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        )
        overlayView = view
        windowManager.addView(view, params)
    }

    private fun openModelsInApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_MODELS, true)
        }
        startActivity(intent)
    }

    private fun dismissOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager.removeView(view) }
        overlayView = null
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notif_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenTranslateService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bubble_translate)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_body))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.overlay_notif_stop), stopIntent)
            .build()
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    override fun onDestroy() {
        AppState.setBubbleRunning(false)
        dismissQuickMenu()
        dismissOverlay()
        bubbleContainer?.let { runCatching { windowManager.removeView(it) } }
        bubbleContainer = null
        lastCapturedFrame?.recycle()
        lastCapturedFrame = null
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        ocrEngine.close()
        translator.close()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.karuhundeveloper.cameratranslate.ACTION_START"
        const val ACTION_STOP = "com.karuhundeveloper.cameratranslate.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "floating_translate"
        private const val NOTIF_ID = 4201
    }
}
