# PRD — CameraTranslate

**Package:** `com.karuhundeveloper.cameratranslate`  
**Owner:** `bayurifkialghifari` (karuhundeveloper)  
**Platform:** Android (minSdk 26, targetSdk 36, compileSdk 36)  
**Status:** MVP v0.1.0  
**Last updated:** 2026-12-26

---

## 1. Problem & Opportunity

Travelers, manga/comic readers, and gamers frequently encounter foreign text on flat surfaces (menus, receipts, price tags, packaging, signs, monitors, and game screens) — often with poor or no roaming connectivity.

Existing solutions such as Google Lens require internet for many flows, struggle with vertical CJK manga speech bubbles and screen moiré patterns, and **do not** automatically convert foreign prices (`¥1,200`, `$15.99`) and imperial units (`350°F`, `2 lb`) directly into local currency (`Rp...`) and metric units in-place on the live camera feed.

## 2. Product Vision & Hook

> **"Turn on Airplane Mode → point your camera at a Japanese menu or product box → text AND prices transform into Bahasa Indonesia & Rupiah live on screen."**

A fast, honest, privacy-first **fully local** live camera & screen translation app built with the calm industrial design language of sibling apps `CameraTransfer` and `ToneDrop`.

## 3. Target Users

1. **Travelers abroad without roaming:** Instant menu/receipt/price-tag reading in Airplane Mode with direct Rupiah (or chosen home currency) conversion.
2. **Manga, light novel, and physical game players:** Reading vertical Japanese/Korean/Chinese bubbles and TV/monitor text with moiré reduction.
3. **Power users translating inside other apps:** Hybrid floating bubble that reuses the exact same on-device OCR + NMT + FX pipeline over games, chats, and browsers.

## 4. Core Architecture (4-Stage Real-Time Pipeline)

1. **Frame Capture (`CameraX`):**
   - `ImageAnalysis` configured with `STRATEGY_KEEP_ONLY_LATEST` so slow OCR frames never queue up or freeze the viewfinder.
   - Throttled OCR interval (**250–300 ms**, ~3–4 Hz) to keep thermals and battery in check on mid-range devices (tested on Xiaomi POCO X3 NFC / Snapdragon 732G).
2. **Local OCR (`ocr/OcrEngine.kt`):**
   - **MVP Backend (Bundled ML Kit Text Recognition v2):** Statically linked models for Latin, Japanese, Korean, Chinese, and Devanagari — works **100% offline immediately after install** with zero download required.
   - **Screen Mode Preprocessing:** Lightweight pixel smoothing/contrast adjustment reduces LCD moiré patterns on monitors and TVs.
   - **Manga Mode Grouping (`engine/VerticalTextGrouper.kt`):** Merges adjacent tall narrow vertical CJK lines right-to-left into cohesive speech-bubble paragraphs.
   - **Future Non-GMS Flavor:** Behind the `OcrEngine` interface so PaddleOCR + ONNX Runtime / NCNN can be added cleanly without touching tracking, conversion, or UI code.
3. **On-Device Translation (`translate/TranslationEngine.kt`):**
   - **ML Kit On-Device Translation (~30 MB per language pack):** Downloaded once, then executed **100% locally** with typical latency of tens of milliseconds per block (no LLMs, no paid APIs).
   - **LRU Translation Cache:** Avoids re-translating identical phrases across frames.
   - **Airplane-Mode Readiness:** Explicit pack status per language pair (`Ready offline` / `Not downloaded`) and strict **Offline Only** guard.
4. **Anti-Flicker AR Overlay (`engine/IoUTracker.kt`, `ColorInpaintMath.kt`, `FontFitSolver.kt`):**
   - **IoU Tracking:** Matches bounding boxes frame-to-frame; reuses cached translations and applies EMA smoothing plus short hysteresis retention so text never flickers.
   - **Gyroscope Stabilization:** Lightweight `Sensor.TYPE_GYROSCOPE` offset shifts existing overlays smoothly between OCR ticks when the hand pans slightly.
   - **Simple Inpainting:** Samples outer border ring pixels of each text box, fills the region with the background color, selects a contrast-safe ink color (WCAG luminance check), and auto-fits font size & line wrapping inside the bounding box.

## 5. Differentiator Features (MVP Scope)

| Feature | Description | Offline Status |
| --- | --- | --- |
| **Live Price Conversion** | Detects `¥`, `$`, `€`, `₩`, `£`, `฿`, `元/CNY`, `SGD`, `MYR`, `AUD`, `TWD` and renders converted price (default `Rp` / IDR, configurable target currency) directly at the original location. | **100% offline out-of-the-box** (bundled rates + editable custom overrides; optional user-triggered refresh). |
| **Live Unit Conversion** | Inline metric conversion for `°F → °C`, `lb / oz → kg / g`, `mi / ft / in → km / m / cm`, `gal / fl oz → L / ml`. | **100% offline out-of-the-box**. |
| **Manga / Vertical Mode** | Right-to-left vertical CJK column grouping for speech bubbles and vertical signage. | **100% offline**. |
| **Screen De-Moiré Mode** | Lightweight box smoothing + contrast boost before OCR for TV/monitor/game displays. | **100% offline**. |
| **Freeze Frame & Box Inspector** | Pause live feed at any time; tap any overlay box to compare original vs translated text, view detected prices/units, and copy to clipboard. | **100% offline**. |
| **Floating Screen Translate** | Draggable bubble + `MediaProjection` one-shot/live capture overlay reusing the exact same offline pipeline over other apps. | **100% offline** (requires overlay + screen capture consent). |
| **Session History** | Memory-only ring buffer (last 50 snapshots/inspections) — never written to disk, clearable anytime. | **100% local / ephemeral**. |

## 6. Explicit Non-Goals (MVP)

- Curved/cylindrical surface unwrapping (cans/bottles perspective warp) — MVP targets flat planes (menus, books, packaging boxes, screens, signs).
- Cloud translation APIs or LLM backends.
- Persistent history database or user accounts.
- Continuous background camera capture (CameraX stops strictly in `onStop()`).
- Automatic silent FX network polling (network fetch only happens when the user explicitly taps **Refresh rates**).

## 7. Performance Targets (Mid-Range Android, e.g. Snapdragon 732G)

- **Camera Preview:** Smooth 30–60 FPS (decoupled from OCR).
- **OCR + Pipeline Tick:** 250–300 ms interval (~3–4 Hz), target < 200 ms active processing time per frame.
- **Pure-Kotlin Engine Overhead:** < 2 ms per frame for IoU tracking, FX/unit regex, vertical grouping, and font fitting.
- **Zero-Flicker Hold:** 3-tick hysteresis keeps boxes steady during brief glare or motion blur.

## 8. Privacy & Permissions

| Permission | Reason |
| --- | --- |
| `CAMERA` | Live camera viewfinder and frame analysis (stops in `onStop()`). |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Strictly optional: downloading ~30 MB ML Kit NMT language packs once and user-triggered FX rate refresh. Zero analytics or telemetry. |
| `SYSTEM_ALERT_WINDOW` | Optional: floating screen translate bubble over other apps. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Optional: Android 14+ compliant screen capture for Floating Screen Translate. |

## 9. Success Metrics (Manual Verification on Xiaomi `M2007J20CG`)

1. Clean build, passing JVM unit tests (`testDebugUnitTest`), passing lint (`lintDebug`).
2. Launches cleanly on Xiaomi POCO X3 NFC (Android 12 / MIUI 14) in both Light and Dark themes.
3. Bundled OCR reads Latin and CJK text locally with **real latency & FPS** displayed in the HUD (never fabricated).
4. Price & unit conversion works immediately in Airplane Mode.
5. Mode switcher (`Standard` / `Manga` / `Screen`), Language & FX screen, and Floating Bubble permission flow operate cleanly without crashes.
