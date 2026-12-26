# Changelog

All notable changes to **CameraTranslate** (`com.karuhundeveloper.cameratranslate`) are documented here.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versioning follows [Semantic Versioning](https://semver.org/).

## [0.1.5] - 2026-12-26

### Changed
- Redesigned brand mark to a clean standalone **Camera-Bubble silhouette** (inspired by sibling app `TeddyGuard`'s minimal flat geometry — no outer black cage box): plump Acid Volt body, compact viewfinder bump, speech tail, crisp white iris ring, obsidian pupil, and sparkle highlight across `CameraTranslateMark`, adaptive launcher icon, and floating bubble icon.

## [0.1.4] - 2026-12-26

### Fixed
- **Eliminated stacked/duplicate translated boxes:**
  - Added `NormRect.ioMin()` containment matching in `IoUTracker` so a small OCR sub-fragment inside an already-translated bubble locks onto the parent bubble instead of spawning a duplicate mini card on top.
  - Dropped `stale` hysteresis tracks whenever they overlap any active matched box.
  - Added same-frame `suppressOverlaps` and final `suppressTrackedOverlaps` deduplication in `TranslationPipeline` for both Live Camera and Floating Screen Bubble.

## [0.1.3] - 2026-12-26

### Fixed
- **Live Camera overlay alignment, noise filtering & anti-flip-flop (from real Xiaomi video):**
  - Added pure-Kotlin `CoordMapper.mapFillCenter` matching CameraX `PreviewView.ScaleType.FILL_CENTER` so overlay boxes align directly over the real speech bubbles on tall portrait screens (eliminates leftward offset).
  - Added `TextCleaner.matchesSourceOrConvertible` so non-target UI clutter (`Reddit`, `Share`, `Save`, dates, browser tabs) is skipped when scanning `JA`/`KO`/`ZH`/`HI` — drastically cuts latency (from ~23 boxes / 700–999 ms down to only real dialogue + prices!).
  - Reordered vertical CJK `block.lines` right-to-left inside `MlKitOcrEngine` and widened `VerticalTextGrouper` column clustering so manga bubbles read coherently instead of splitting into scrambled strips.
  - Expanded narrow vertical manga bubble cards to a readable horizontal minimum width (`CoordMapper.expandForHorizontalText`) so translated English never wraps into 1-letter vertical columns.
  - `IoUTracker` now locks existing translations across minor 1–2 char OCR/punctuation jitter (`similarity >= 0.72`), requires 2-frame confirmation before switching text, preserves `displayText` + `conversions` on missed-frame holds, and uses a `0.008` box deadzone + `320 ms` analyzer cadence.

## [0.1.2] - 2026-12-26

### Fixed
- **Floating Bubble translation quality & honesty:**
  - Disabled camera moiré blur on crisp digital `MediaProjection` screenshots (`isDigitalCapture = true`) so OCR accuracy improves significantly.
  - Added pure-Kotlin `TextCleaner` (with JVM tests) to join soft OCR line breaks cleanly before NMT (`JA`/`ZH` joined without spaces, Latin de-hyphenated) and skip status-bar clock/speed/battery noise on screenshots.
  - Moved screenshot capture, downscaling (`max 1280 px`), and pipeline execution off the main thread onto `Dispatchers.Default`, and cached the last frame so re-scanning a static screen works reliably.
  - Re-checked local ML Kit model state whenever cache is not `READY` so the running bubble picks up newly downloaded packs immediately.
- **Floating Bubble UX:**
  - Added Acid Volt / Amber live status dot on the bubble corner, edge snapping after drag, and a long-press quick menu (`Scan`, `Swap`, `Standard/Manga`, `Models`, `Close`).
  - Added tap-to-inspect dark card with **Copy** button and an honest amber `Model needed` banner that opens **Models & Offline FX** directly when tapped.
  - Multi-line paragraphs now left-align inside overlay cards while short labels/prices stay centered.

## [0.1.1] - 2026-12-26

### Changed
- Replaced generic blue accent with **Acid Volt** (`#C8F135`) paired with deep obsidian ink (`#101114`) and high-contrast light-mode olive text (`#476400`).
- Redesigned launcher icon, in-app `CameraTranslateMark`, and floating screen bubble icon (`ic_bubble_translate.xml`) with opposing optical aperture arcs, geometric `A` glyph, and live laser scanline.
- Added `darkSurface` styling to `ModeSegmentedPill` inside the dark translucent camera bottom dock.

## [0.1.0] - 2026-12-26

### Added
- Pure-Kotlin zero-Android-dependency `engine/` package with full JVM unit tests:
  - `IoUTracker`: bounding-box IoU matching, translation cache reuse, EMA smoothing, and hysteresis retention to eliminate AR flicker.
  - `CurrencyConverter`: offline multi-currency detection (`¥`, `$`, `€`, `₩`, `£`, `฿`, `元/CNY`, `SGD`, `MYR`, `AUD`, `TWD`) and local formatting (default `Rp` / IDR).
  - `UnitConverter`: inline imperial-to-metric conversion (`°F → °C`, `lb/oz → kg/g`, `mi/ft/in → km/m/cm`, `gal/fl oz → L/ml`).
  - `VerticalTextGrouper`: right-to-left vertical CJK column merger for Manga / Comic mode.
  - `ColorInpaintMath`: box border ring sampling and WCAG contrast-safe ink color selection.
  - `FontFitSolver`: box-constrained word wrapping and binary-search font fitting.
- Bundled offline ML Kit Text Recognition v2 (`Latin`, `Japanese`, `Korean`, `Chinese`, `Devanagari`) behind `OcrEngine` interface.
- On-device ML Kit Translation (`17.0.3`) behind `TranslationEngine` interface with LRU cache, pack status/download/delete UI, and Airplane-Mode ready indicator.
- Live CameraX screen with `STRATEGY_KEEP_ONLY_LATEST`, 250–300 ms OCR throttle, `GyroStabilizer` inter-frame offset, Screen Mode moiré preprocessor, Freeze Frame, Torch toggle, live latency/FPS HUD, and tap-to-inspect box sheet.
- Hybrid Floating Screen Translate (`ScreenTranslateService`) using Android `MediaProjection` + draggable `SYSTEM_ALERT_WINDOW` bubble reusing the exact same offline pipeline.
- Models & FX Manager screen with manual exchange rate editing, optional user-triggered refresh (`open.er-api.com`), unit conversion toggle, and language pack download controls.
- Memory-only session History screen (last 50 entries) with copy-to-clipboard support.
- `CameraTransfer`-family industrial UI design in Light (`#F5F5F2`) and Dark (`#0C0D0F`) themes with **Optical Cobalt** accent (`#1E5CE6` / `#5B8DFF`).
- Full English (`values/strings.xml`) and Indonesian (`values-in/strings.xml`) localization.
- Project documentation: `PRD.md`, `DESIGN.md`, `CHANGELOG.md`, `README.md`, and `AGENTS.md`.
- GitHub Actions CI workflow (`.github/workflows/ci.yml`).
