# CameraTranslate

Offline-first Android **live camera & screen translator** with **in-place price & unit conversion**, **vertical Manga mode**, **Screen moiré denoising**, and **anti-flicker AR inpainting**.

> **Hook:** Turn on Airplane Mode → point your camera at a Japanese menu or price tag → text **and** prices (`¥1,200 → Rp126.000`) update live on screen with zero paid APIs.

## Screenshots

| Light | Dark | Models & Offline FX |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-light.png" width="240" alt="CameraTranslate Light theme" /> | <img src="docs/screenshots/home-dark.png" width="240" alt="CameraTranslate Dark theme" /> | <img src="docs/screenshots/models-light.png" width="240" alt="Models and Offline FX screen" /> |

*(Captured on Xiaomi POCO X3 NFC `M2007J20CG`, Android 12 / MIUI 14 — real measured bundled Japanese OCR v2 tick: **46 ms @ 3.2 Hz**.)*

## Key Features

- **4-Stage Real-Time Pipeline (Low Latency, Low Heat)**
  1. **CameraX `STRATEGY_KEEP_ONLY_LATEST`:** Drops stale frames so OCR never stalls the viewfinder.
  2. **Bundled Offline OCR v2 (`ocr/MlKitOcrEngine.kt`):** Statically linked Latin, Japanese, Korean, Chinese, and Devanagari models — works **100% offline immediately after install**. Behind a clean `OcrEngine` interface for future non-GMS PaddleOCR/ONNX builds.
  3. **On-Device NMT (`translate/MlKitTranslator.kt`):** ML Kit On-Device Translation (~30 MB per language pack, downloaded once, runs locally in milliseconds) with LRU caching and Airplane-Mode readiness status.
  4. **Anti-Flicker AR Overlay (`engine/`):** IoU bounding-box tracking, EMA smoothing, hysteresis hold, gyroscope drift compensation between OCR ticks, border-ring color inpainting, WCAG contrast-safe ink, and box-fitted typography.
- **Beyond Google Lens**
  - **Auto-Convert Prices On Screen:** Detects `¥`, `$`, `€`, `₩`, `£`, `฿`, `CNY/元`, `SGD`, `MYR`, `AUD`, `TWD` and renders converted values (default `Rp` / IDR) straight over the original text. Offline FX table included and editable per currency.
  - **Auto-Convert Units On Screen:** Converts `°F → °C`, `lb/oz → kg/g`, `mi/ft/in → km/m/cm`, `gal/fl oz → L/ml`.
  - **Manga / Comic Mode:** Merges adjacent tall narrow CJK columns right-to-left into readable speech bubbles.
  - **Screen De-Moiré Mode:** Applies lightweight smoothing and contrast boost before OCR for TVs, monitors, and handheld games.
  - **Hybrid Floating Screen Bubble:** Translate games and other apps via a draggable overlay bubble powered by `MediaProjection` and the exact same local pipeline.

## Architecture & Docs

- [PRD.md](PRD.md) — Product scope, pipeline design, non-goals, and verification targets.
- [DESIGN.md](DESIGN.md) — Module layout, pure-Kotlin engine architecture, data flow, and Acid Volt / Obsidian visual identity.
- [CHANGELOG.md](CHANGELOG.md) — Version history.
- [AGENTS.md](AGENTS.md) — Build, architecture, honesty, and commit guidelines.

## Privacy & Permissions

- **No cloud translation APIs, no LLMs, no analytics, no accounts.**
- Translation history stays **in memory only** (50-entry ring buffer).
- `CAMERA` runs only while the live viewfinder is open and stops cleanly in `onStop()`.
- `INTERNET` is used **only** when you explicitly download an offline ~30 MB language pack or tap **Refresh rates** in the FX editor.
- `SYSTEM_ALERT_WINDOW` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` are requested only if you start the optional Floating Screen Bubble.

## Build & Test

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

Install & launch on a connected device via ADB:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.karuhundeveloper.cameratranslate/.MainActivity
```

## Honesty Note

- **Bundled OCR works offline out-of-the-box** after APK install.
- **On-device NMT language packs** (~30 MB each) need a one-time download; before download, currency & unit conversions still run live in Airplane Mode and the HUD clearly reports `Model needed` rather than fabricating translations.
- **FPS, OCR latency, and tracked box counts** shown in the HUD are measured directly from real frames.

Package name: `com.karuhundeveloper.cameratranslate`  
License: MIT (add `LICENSE` if distributing binaries publicly).
