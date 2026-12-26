package com.karuhundeveloper.cameratranslate.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.camera.GyroStabilizer
import com.karuhundeveloper.cameratranslate.camera.LiveFrameAnalyzer
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.core.UiState
import com.karuhundeveloper.cameratranslate.engine.CoordMapper
import com.karuhundeveloper.cameratranslate.engine.FontFitSolver
import com.karuhundeveloper.cameratranslate.engine.ScanMode
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import com.karuhundeveloper.cameratranslate.translate.TranslationPipeline
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme
import com.karuhundeveloper.cameratranslate.util.formatHz
import java.util.concurrent.Executors

@Composable
fun LiveCameraScreen(
    uiState: UiState,
    hasCameraPermission: Boolean,
    pipeline: TranslationPipeline,
    onRequestPermission: () -> Unit,
    onBack: () -> Unit,
    onSelectMode: (ScanMode) -> Unit,
    onSwapLanguages: () -> Unit,
    onPickSource: () -> Unit,
    onPickTarget: () -> Unit,
    onOpenModelsFx: () -> Unit,
    onInspectBlock: (TrackedBlock) -> Unit,
) {
    val palette = TranslateTheme.palette
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CameraTranslateMark(modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.camera_permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.camera_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceMuted,
                        contentColor = palette.text,
                    ),
                ) {
                    Text(stringResource(R.string.back))
                }
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text(stringResource(R.string.grant_permission))
                }
            }
        }
        return
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var gyroDx by remember { mutableFloatStateOf(0f) }
    var gyroDy by remember { mutableFloatStateOf(0f) }

    val stabilizer = remember {
        GyroStabilizer(context) { dx, dy ->
            gyroDx = dx
            gyroDy = dy
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null

        fun bindCamera() {
            val provider = providerRef ?: return
            provider.unbindAll()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val resolution = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        android.util.Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    ),
                )
                .build()
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolution)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
                .also {
                    it.setAnalyzer(
                        analyzerExecutor,
                        LiveFrameAnalyzer(
                            pipeline = pipeline,
                            scope = scope,
                            onTickComplete = { stabilizer.resetOffset() },
                        ),
                    )
                }

            runCatching {
                camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }
        }

        providerFuture.addListener(
            {
                providerRef = providerFuture.get()
                bindCamera()
            },
            ContextCompat.getMainExecutor(context),
        )

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> stabilizer.start()
                Lifecycle.Event.ON_PAUSE -> stabilizer.stop()
                Lifecycle.Event.ON_STOP -> {
                    torchOn = false
                    camera?.cameraControl?.enableTorch(false)
                    providerRef?.unbindAll()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        stabilizer.start()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stabilizer.stop()
            AppState.setFrozen(false)
            AppState.clearLiveOutput()
            pipeline.resetTracker()
            providerRef?.unbindAll()
            analyzerExecutor.shutdown()
        }
    }

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        // Anti-flicker AR Inpainting Overlay Canvas with exact FILL_CENTER coordinate mapping
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.liveBlocks, uiState.metrics, gyroDx, gyroDy) {
                    detectTapGestures { tap ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val ox = if (uiState.isFrozen) 0f else gyroDx * w
                        val oy = if (uiState.isFrozen) 0f else gyroDy * h
                        val minReadableW = 132.dp.toPx()
                        val hit = uiState.liveBlocks.lastOrNull { b ->
                            val mapped = CoordMapper.mapFillCenter(
                                box = b.box,
                                imageW = uiState.metrics.imageWidth,
                                imageH = uiState.metrics.imageHeight,
                                viewW = w,
                                viewH = h,
                            )
                            val expanded = CoordMapper.expandForHorizontalText(
                                rect = CoordMapper.ViewRect(
                                    mapped.left + ox,
                                    mapped.top + oy,
                                    mapped.right + ox,
                                    mapped.bottom + oy,
                                ),
                                isVerticalSource = b.isVertical,
                                minReadableWidthPx = minReadableW,
                                viewW = w,
                                viewH = h,
                                padX = 10f,
                                padY = 8f,
                            )
                            tap.x in expanded.left..expanded.right && tap.y in expanded.top..expanded.bottom
                        }
                        if (hit != null) {
                            onInspectBlock(hit)
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val ox = if (uiState.isFrozen) 0f else gyroDx * w
            val oy = if (uiState.isFrozen) 0f else gyroDy * h
            val padX = 8f
            val padY = 6f
            val minReadableW = 132.dp.toPx()

            for (block in uiState.liveBlocks) {
                val mapped = CoordMapper.mapFillCenter(
                    box = block.box,
                    imageW = uiState.metrics.imageWidth,
                    imageH = uiState.metrics.imageHeight,
                    viewW = w,
                    viewH = h,
                )
                val rect = CoordMapper.expandForHorizontalText(
                    rect = CoordMapper.ViewRect(
                        mapped.left + ox,
                        mapped.top + oy,
                        mapped.right + ox,
                        mapped.bottom + oy,
                    ),
                    isVerticalSource = block.isVertical,
                    minReadableWidthPx = minReadableW,
                    viewW = w,
                    viewH = h,
                    padX = padX,
                    padY = padY,
                )
                val left = rect.left
                val top = rect.top
                val right = rect.right
                val bottom = rect.bottom
                val bw = rect.width
                val bh = rect.height
                if (bw < 14f || bh < 14f) continue

                val fillColor = if (uiState.inpaintEnabled) {
                    Color(block.bgArgb)
                } else {
                    Color(0xD9131416)
                }
                val inkArgb = if (uiState.inpaintEnabled) block.inkArgb else android.graphics.Color.WHITE
                val borderColor = if (block.conversions.isNotEmpty()) {
                    Color(0xFFC8F135)
                } else {
                    Color(0x99FFFFFF)
                }

                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(14f, 14f),
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(left, top),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = if (block.conversions.isNotEmpty()) 3f else 1.5f),
                )

                val fit = FontFitSolver.fit(
                    text = block.displayText,
                    boxWidthPx = (bw - 18f).coerceAtLeast(18f),
                    boxHeightPx = (bh - 12f).coerceAtLeast(18f),
                    minFontPx = 22f,
                    maxFontPx = 54f,
                )
                textPaint.color = inkArgb
                textPaint.textSize = fit.fontSizePx
                val alignLeft = fit.lines.size >= 3
                textPaint.textAlign = if (alignLeft) Paint.Align.LEFT else Paint.Align.CENTER
                val anchorX = if (alignLeft) left + 10f else (left + right) * 0.5f
                val totalH = fit.lines.size * fit.lineHeightPx
                var y = (top + bottom) * 0.5f - totalH * 0.5f + fit.fontSizePx * 0.85f
                val canvas = drawContext.canvas.nativeCanvas
                for (line in fit.lines) {
                    canvas.drawText(line, anchorX, y, textPaint)
                    y += fit.lineHeightPx
                }
            }
        }

        // Top HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xBB0C0D0F),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0C0D0F),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = uiState.sourceLang.displayShort,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.clickable(onClick = onPickSource),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.swap_languages),
                            tint = Color(0xFFC8F135),
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(20.dp)
                                .clickable(onClick = onSwapLanguages),
                        )
                        Text(
                            text = uiState.targetLang.displayShort,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.clickable(onClick = onPickTarget),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                StatusPill(
                    label = if (uiState.activePairOfflineReady) {
                        stringResource(R.string.offline_ready_badge)
                    } else {
                        stringResource(R.string.ocr_only_badge)
                    },
                    bg = if (uiState.activePairOfflineReady) Color(0xDD123824) else Color(0xDD3B2A0C),
                    fg = if (uiState.activePairOfflineReady) Color(0xFF6EE7A6) else Color(0xFFF5BE69),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Real latency & FPS telemetry chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xAA0C0D0F),
                ) {
                    Text(
                        text = stringResource(
                            R.string.live_stats_fmt,
                            uiState.metrics.lastTotalMs,
                            formatHz(uiState.metrics.analyzerHz),
                            uiState.metrics.trackedCount,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color(0xFFEAEAE5),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            if (!uiState.activePairOfflineReady) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xE62A2112),
                    border = BorderStroke(1.dp, Color(0x55F5BE69)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.model_missing_banner,
                                uiState.sourceLang.displayShort,
                                uiState.targetLang.displayShort,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCE2B0),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.download_now),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFC8F135),
                            modifier = Modifier.clickable(onClick = onOpenModelsFx),
                        )
                    }
                }
            }
        }

        // Bottom Controls Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.tap_box_hint),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xDD0C0D0F),
                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    ModeSegmentedPill(
                        selected = uiState.mode,
                        onSelect = onSelectMode,
                        darkSurface = true,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { AppState.setFrozen(!uiState.isFrozen) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isFrozen) palette.accent else Color(0xFF23262E),
                                contentColor = if (uiState.isFrozen) palette.onAccent else Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = if (uiState.isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (uiState.isFrozen) stringResource(R.string.resume) else stringResource(R.string.freeze),
                            )
                        }
                        Button(
                            onClick = {
                                val next = !torchOn
                                torchOn = next
                                camera?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (torchOn) Color(0xFFF5BE69) else Color(0xFF23262E),
                                contentColor = if (torchOn) Color(0xFF14110A) else Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.torch))
                        }
                    }
                }
            }
        }
    }
}
