package com.karuhundeveloper.cameratranslate.overlay

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
import android.widget.ImageView
import androidx.core.app.NotificationCompat
import com.karuhundeveloper.cameratranslate.MainActivity
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.ocr.MlKitOcrEngine
import com.karuhundeveloper.cameratranslate.translate.MlKitTranslator
import com.karuhundeveloper.cameratranslate.translate.TranslationPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Foreground MediaProjection service hosting the draggable Floating Screen Translate bubble.
 * Reuses the exact same offline OCR + NMT + Currency/Unit pipeline as Live CameraX.
 */
class ScreenTranslateService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var bubbleView: View? = null
    private var overlayView: FloatingOverlayView? = null
    private var screenW = 1080
    private var screenH = 2400
    private var densityDpi = 420
    private var isScanning = false

    private val ocrEngine = MlKitOcrEngine()
    private val translator = MlKitTranslator()
    private val pipeline = TranslationPipeline(ocrEngine, translator)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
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
        imageReader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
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
        if (bubbleView != null) return
        val sizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 56f, resources.displayMetrics).toInt()

        val icon = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(Color.WHITE)
            val pad = (sizePx * 0.25f).toInt()
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1E5CE6"))
                setStroke(4, Color.argb(180, 255, 255, 255))
            }
            elevation = 16f
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sizePx - 36
            y = (screenH * 0.42f).toInt()
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        icon.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    params.x = (startX + dx).coerceIn(0, screenW - sizePx)
                    params.y = (startY + dy).coerceIn(0, screenH - sizePx)
                    windowManager.updateViewLayout(icon, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) triggerScreenScan()
                    true
                }
                else -> false
            }
        }

        bubbleView = icon
        windowManager.addView(icon, params)
    }

    private fun triggerScreenScan() {
        if (isScanning) return
        if (overlayView != null) {
            dismissOverlay()
            return
        }
        isScanning = true
        bubbleView?.visibility = View.INVISIBLE

        scope.launch {
            delay(140)
            val frame = captureBitmap()
            bubbleView?.visibility = View.VISIBLE

            if (frame == null) {
                isScanning = false
                return@launch
            }

            showOverlay(emptyList(), getString(R.string.overlay_scanning))
            val config = AppState.state.value
            val (blocks, _) = runCatching {
                pipeline.process(
                    frame = frame,
                    config = config,
                    sampleInpaint = config.inpaintEnabled,
                    reuseTracker = false,
                )
            }.getOrDefault(emptyList<com.karuhundeveloper.cameratranslate.engine.TrackedBlock>() to com.karuhundeveloper.cameratranslate.engine.FrameMetrics())
            frame.recycle()

            if (blocks.isNotEmpty()) {
                blocks.take(5).forEach { AppState.recordCapture(it, fromBubble = true) }
                showOverlay(blocks, getString(R.string.overlay_tap_dismiss))
            } else {
                showOverlay(emptyList(), getString(R.string.overlay_no_text))
                delay(1400)
                dismissOverlay()
            }
            isScanning = false
        }
    }

    private fun captureBitmap(): Bitmap? {
        val reader = imageReader ?: return null
        val image = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return null
        return try {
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
            cropped
        } finally {
            image.close()
        }
    }

    private fun showOverlay(
        blocks: List<com.karuhundeveloper.cameratranslate.engine.TrackedBlock>,
        banner: String?,
    ) {
        val existing = overlayView
        if (existing != null) {
            existing.update(blocks, AppState.state.value.inpaintEnabled, banner)
            return
        }

        val view = FloatingOverlayView(this) { dismissOverlay() }
        view.update(blocks, AppState.state.value.inpaintEnabled, banner)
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
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_body))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.overlay_notif_stop), stopIntent)
            .build()
    }

    override fun onDestroy() {
        AppState.setBubbleRunning(false)
        dismissOverlay()
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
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
