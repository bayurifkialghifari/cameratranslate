package com.karuhundeveloper.cameratranslate.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.karuhundeveloper.cameratranslate.R
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.core.FxRateFetcher
import com.karuhundeveloper.cameratranslate.core.Prefs
import com.karuhundeveloper.cameratranslate.engine.LangCode
import com.karuhundeveloper.cameratranslate.engine.ModelState
import com.karuhundeveloper.cameratranslate.engine.TrackedBlock
import com.karuhundeveloper.cameratranslate.ocr.MlKitOcrEngine
import com.karuhundeveloper.cameratranslate.overlay.ScreenTranslateService
import com.karuhundeveloper.cameratranslate.translate.MlKitTranslator
import com.karuhundeveloper.cameratranslate.translate.TranslationPipeline
import com.karuhundeveloper.cameratranslate.ui.theme.TranslateTheme
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/bayurifkialghifari/cameratranslate"

private enum class Screen {
    HOME,
    CAMERA,
    MODELS_FX,
    HISTORY,
}

private enum class LangPickTarget {
    SOURCE,
    TARGET,
}

@Composable
fun CameraTranslateRoot(
    prefs: Prefs,
    openModelsTrigger: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by AppState.state.collectAsState()

    var screen by remember { mutableStateOf(Screen.HOME) }
    var showMenu by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showOverlayDialog by remember { mutableStateOf(false) }
    var langPickTarget by remember { mutableStateOf<LangPickTarget?>(null) }
    var inspectedBlock by remember { mutableStateOf<TrackedBlock?>(null) }
    var refreshingRates by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val ocrEngine = remember { MlKitOcrEngine() }
    val translator = remember { MlKitTranslator() }
    val pipeline = remember { TranslationPipeline(ocrEngine, translator) }

    DisposableEffect(Unit) {
        onDispose {
            ocrEngine.close()
            translator.close()
        }
    }

    LaunchedEffect(Unit) {
        val states = translator.refreshModelStates(LangCode.entries)
        AppState.setModelStates(states)
    }

    LaunchedEffect(openModelsTrigger) {
        if (openModelsTrigger > 0) {
            screen = Screen.MODELS_FX
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional for foreground notification */ }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val svc = Intent(context, ScreenTranslateService::class.java).apply {
                action = ScreenTranslateService.ACTION_START
                putExtra(ScreenTranslateService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenTranslateService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, svc)
        }
    }

    fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("CameraTranslate", text))
        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.copied)) }
    }

    fun openGitHub() {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
        }
    }

    fun toggleBubble() {
        if (uiState.isBubbleRunning) {
            context.startService(
                Intent(context, ScreenTranslateService::class.java).setAction(ScreenTranslateService.ACTION_STOP),
            )
            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.overlay_stopped)) }
            return
        }
        if (!Settings.canDrawOverlays(context)) {
            showOverlayDialog = true
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    BackHandler(enabled = screen != Screen.HOME) {
        screen = Screen.HOME
    }

    Scaffold(
        containerColor = TranslateTheme.palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (screen == Screen.HOME) {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    } else {
                        Modifier
                    },
                ),
        ) {
            when (screen) {
                Screen.HOME -> HomeScreen(
                    uiState = uiState,
                    onSelectMode = { AppState.setMode(it, prefs) },
                    onSwapLanguages = { AppState.swapLanguages(prefs) },
                    onPickSource = { langPickTarget = LangPickTarget.SOURCE },
                    onPickTarget = { langPickTarget = LangPickTarget.TARGET },
                    onOpenCamera = {
                        screen = Screen.CAMERA
                        if (!hasCameraPermission) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onToggleBubble = ::toggleBubble,
                    onOpenModelsFx = { screen = Screen.MODELS_FX },
                    onOpenMenu = { showMenu = true },
                    onOpenHelp = { showHelp = true },
                    onOpenGitHub = ::openGitHub,
                )

                Screen.CAMERA -> LiveCameraScreen(
                    uiState = uiState,
                    hasCameraPermission = hasCameraPermission,
                    pipeline = pipeline,
                    onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onBack = { screen = Screen.HOME },
                    onSelectMode = { AppState.setMode(it, prefs) },
                    onSwapLanguages = { AppState.swapLanguages(prefs) },
                    onPickSource = { langPickTarget = LangPickTarget.SOURCE },
                    onPickTarget = { langPickTarget = LangPickTarget.TARGET },
                    onOpenModelsFx = { screen = Screen.MODELS_FX },
                    onInspectBlock = { block ->
                        AppState.recordCapture(block, fromBubble = false)
                        inspectedBlock = block
                    },
                )

                Screen.MODELS_FX -> ModelsAndFxScreen(
                    uiState = uiState,
                    refreshingRates = refreshingRates,
                    onBack = { screen = Screen.HOME },
                    onDownloadModel = { lang ->
                        scope.launch {
                            AppState.updateModelState(lang.bcp47, ModelState.DOWNLOADING)
                            val ok = translator.downloadModel(lang).isSuccess
                            AppState.updateModelState(
                                lang.bcp47,
                                if (ok) ModelState.READY else ModelState.MISSING,
                            )
                            if (!ok) {
                                snackbarHostState.showSnackbar(context.getString(R.string.rates_failed_toast))
                            }
                        }
                    },
                    onDeleteModel = { lang ->
                        scope.launch {
                            translator.deleteModel(lang)
                            AppState.updateModelState(lang.bcp47, ModelState.MISSING)
                        }
                    },
                    onToggleCurrency = { AppState.setAutoCurrency(it, prefs) },
                    onToggleUnits = { AppState.setAutoUnits(it, prefs) },
                    onToggleInpaint = { AppState.setInpaintEnabled(it, prefs) },
                    onSelectTargetCurrency = { AppState.setTargetCurrency(it, prefs) },
                    onEditRate = { fromCode, directToTarget ->
                        val currentRates = uiState.ratesPerUsd.toMutableMap()
                        val targetPerUsd = currentRates[uiState.targetCurrency] ?: 1.0
                        // 1 fromCode = directToTarget * targetCurrency  =>  fromPerUsd = targetPerUsd / directToTarget
                        currentRates[fromCode] = (targetPerUsd / directToTarget).coerceAtLeast(1e-6)
                        AppState.updateRates(currentRates, context.getString(R.string.fx_manual_source), prefs)
                    },
                    onRefreshRates = {
                        refreshingRates = true
                        scope.launch {
                            val result = FxRateFetcher.fetchUsdRates()
                            refreshingRates = false
                            result.onSuccess { (rates, label) ->
                                AppState.updateRates(rates, label, prefs)
                                snackbarHostState.showSnackbar(context.getString(R.string.rates_updated_toast))
                            }.onFailure {
                                snackbarHostState.showSnackbar(context.getString(R.string.rates_failed_toast))
                            }
                        }
                    },
                    onResetRates = { AppState.resetRates(prefs) },
                )

                Screen.HISTORY -> HistoryScreen(
                    entries = uiState.history,
                    onBack = { screen = Screen.HOME },
                    onCopy = ::copyText,
                    onClear = { AppState.clearHistory() },
                )
            }
        }
    }

    if (showMenu) {
        MenuSheet(
            historyCount = uiState.history.size,
            onDismiss = { showMenu = false },
            onOpenModelsFx = { screen = Screen.MODELS_FX },
            onOpenHistory = { screen = Screen.HISTORY },
            onOpenHelp = { showHelp = true },
            onOpenGitHub = ::openGitHub,
        )
    }

    if (showHelp) {
        HowItWorksSheet(onDismiss = { showHelp = false })
    }

    if (showOverlayDialog) {
        OverlayPermissionDialog(
            onOpenSettings = {
                showOverlayDialog = false
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    )
                    context.startActivity(intent)
                }
            },
            onDismiss = { showOverlayDialog = false },
        )
    }

    val pick = langPickTarget
    if (pick != null) {
        LanguagePickerSheet(
            title = if (pick == LangPickTarget.SOURCE) {
                context.getString(R.string.pick_source_title)
            } else {
                context.getString(R.string.pick_target_title)
            },
            selected = if (pick == LangPickTarget.SOURCE) uiState.sourceLang else uiState.targetLang,
            onSelect = { chosen ->
                if (pick == LangPickTarget.SOURCE) {
                    AppState.setSourceLang(chosen, prefs)
                } else {
                    AppState.setTargetLang(chosen, prefs)
                }
            },
            onDismiss = { langPickTarget = null },
        )
    }

    val block = inspectedBlock
    if (block != null) {
        BoxInspectorSheet(
            block = block,
            onCopy = {
                copyText(it)
                inspectedBlock = null
            },
            onDismiss = { inspectedBlock = null },
        )
    }
}
