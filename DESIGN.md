# Design

## Architecture

CameraTranslate is a single-module Kotlin + Jetpack Compose Android app built around a **zero-Android-dependency** pure-Kotlin engine in `engine/`.

```text
app/src/main/java/com/karuhundeveloper/cameratranslate/
├── CameraTranslateApp.kt      Restores persisted mode, languages, and FX table
├── MainActivity.kt            Edge-to-edge host, CAMERA / overlay / MediaProjection launchers
├── engine/                    Pure Kotlin (ZERO Android imports, 100% JVM unit-testable)
│   ├── Models.kt              NormRect, OcrBlock, TrackedBlock, ScanMode, ScriptType, LangCode
│   ├── IoUTracker.kt          IoU matching, EMA box smoothing, cache reuse, hysteresis hold
│   ├── CurrencyConverter.kt   Offline FX table + multi-currency regex + IDR/local formatting
│   ├── UnitConverter.kt       Imperial-to-metric inline conversion (°F, lb, oz, mi, ft, in, gal)
│   ├── VerticalTextGrouper.kt RTL vertical CJK column merger for Manga / Comic mode
│   ├── ColorInpaintMath.kt    Outer-ring background RGB estimator & WCAG ink selector
│   └── FontFitSolver.kt       Box-constrained word wrapping & font size binary search
├── core/
│   ├── AppState.kt            Process-wide StateFlow for UI, pipeline & live metrics
│   ├── Prefs.kt               SharedPreferences for mode, language pair, target currency, FX rates
│   ├── TranslationLog.kt      Memory-only ring buffer (50 entries)
│   └── FxRateFetcher.kt       Optional user-triggered HTTPS refresh (open.er-api.com)
├── ocr/
│   ├── OcrEngine.kt           Clean interface (swappable for PaddleOCR / ONNX non-GMS)
│   ├── MlKitOcrEngine.kt      Bundled ML Kit Text Recognition v2 (Latin/JP/KO/ZH/Devanagari)
│   └── FramePreprocessor.kt   Moire box-blur + contrast boost for Screen Mode
├── translate/
│   ├── TranslationEngine.kt   Clean interface (swappable for MarianMT / NLLB ONNX)
│   ├── MlKitTranslator.kt     ML Kit On-Device Translation + LRU cache + RemoteModelManager
│   └── TranslationPipeline.kt OCR -> grouping -> IoU tracking -> NMT -> FX/units -> font fit
├── camera/
│   ├── LiveFrameAnalyzer.kt   CameraX ImageAnalysis (STRATEGY_KEEP_ONLY_LATEST, 250-300 ms gate)
│   └── GyroStabilizer.kt      Gyroscope angular-delta offset between OCR ticks
├── overlay/
│   ├── ScreenTranslateService.kt Foreground MediaProjection service for Floating Mode
│   └── FloatingOverlayView.kt Draggable bubble + tap-to-scan pass-through inpainted overlay
├── ui/
│   ├── CameraTranslateRoot.kt Screen routing, sheets, permission flows
│   ├── HomeScreen.kt          Dual action cards, mode pill, Offline FX & Models summary card
│   ├── LiveCameraScreen.kt    CameraX viewfinder, AR inpainted Canvas, HUD, freeze/inspect
│   ├── ModelsAndFxScreen.kt   Offline language pack manager & FX rate editor
│   ├── HistoryScreen.kt       In-memory capture log & copy inspector
│   ├── Sheets.kt              Menu, How-it-works, Language picker, Box inspector
│   ├── Components.kt          CameraTranslateMark, ModeSegmentedPill, StatusPill
│   └── theme/Theme.kt         Matte stone paper / obsidian carbon + Acid Volt (#C8F135)
└── util/Format.kt             Latency, FPS, FX timestamp formatters
```

## Pipeline Data Flow

```text
CameraX (KEEP_ONLY_LATEST, ~3-4 Hz gate)
   │
   ▼
[Screen Mode?] ──yes──▶ FramePreprocessor (moiré smooth + contrast)
   │
   ▼
MlKitOcrEngine (bundled offline v2: Latin / JP / KO / ZH / Devanagari)
   │
   ▼
[Manga Mode?] ──yes──▶ VerticalTextGrouper (RTL column merge)
   │
   ▼
IoUTracker (match prev boxes, reuse translation if unchanged, EMA smooth)
   │
   ├── new/changed text ──▶ MlKitTranslator (on-device NMT + LRU cache)
   │                              │
   ▼                              ▼
CurrencyConverter + UnitConverter (inline Rp & metric replacement)
   │
   ▼
ColorInpaintMath (sample box border ring -> bg fill + contrast-safe ink)
   │
   ▼
FontFitSolver (wrap + fit text inside box height/width)
   │
   ▼
AR Overlay Canvas (+ GyroStabilizer offset at 60 Hz between OCR ticks)
```

## Honest Algorithm & Offline Notes

- **OCR:** Bundled ML Kit Text Recognition v2 models run **100% offline immediately after APK install**. While they carry no runtime Play Services download requirement, they are Google binary artifacts — the `OcrEngine` interface is kept thin so an open-source PaddleOCR + NCNN/ONNX Runtime flavor can replace it for strict non-GMS builds.
- **Translation:** ML Kit On-Device Translation (~30 MB per language) requires a one-time download, then executes entirely locally with zero paid APIs. When a language model is not yet downloaded, the app honestly surfaces `Model needed` and **still runs live currency & unit conversion** immediately.
- **Simple Inpainting:** Outer border pixel mean/median sampling produces clean solid patches over menus, signs, receipts, and manga bubbles with minimal CPU cost (no diffusion/GAN).
- **FX Rates:** Ships with a seeded offline reference table (dated in UI). Rates can be edited manually per currency at any time or refreshed manually via `open.er-api.com` when connected.

## Visual Identity

Same disciplined industrial family as sibling apps `ToneDrop` (acoustic teal) and `CameraTransfer` (Signal Vermilion `#D1431B`), using its own distinct single accent:

- **Light:** matte stone paper `#F4F4F0`, surface `#FFFFFF`, muted `#E7E7E0`, fill accent **Acid Volt** `#C8F135` (with `#101114` ink), text accent `#476400`
- **Dark:** obsidian carbon `#0B0C0E`, surface `#141619`, muted `#1E2025`, accent **Acid Volt** `#C8F135` (with `#0E1012` ink)
- **Icon mark:** clean standalone **Camera-Bubble** silhouette (matching sibling app `TeddyGuard`'s minimal flat geometry with no outer cage box) — plump Acid Volt body (`#C8F135`), compact viewfinder bump, bottom-left speech tail, crisp white iris ring, deep obsidian pupil (`#101114`), and sparkle highlight. Same mark powers the launcher icon, in-app hero, and Floating Screen Bubble.
- **Typography:** crisp system sans-serif with tight display tracking (`-0.7sp`), tabular numeric badges for live FPS / ms / prices.
- **Layout rhythm:**
  - Top bar: brand mark + app name + GitHub + Info + Menu.
  - Hero: left-aligned rounded viewfinder mark + title + tracked uppercase tagline.
  - Dual primary action cards (height `176dp`, radius `24dp`): filled **Live Camera** and outlined **Screen Bubble**.
  - 3-option spring-animated segmented pill: **Standard** / **Manga** / **Screen**.
  - Calm bottom summary card (`24dp` radius): **Offline Ready / Models & FX** status -> tap to manage language packs & exchange rates.
- **Inpainted AR Overlay colors:** drawn directly from sampled scene pixels so overlays blend naturally into menus, books, and game UIs.
