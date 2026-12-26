# Changelog

All notable changes to **CameraTranslate** (`com.karuhundeveloper.cameratranslate`) are documented here.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versioning follows [Semantic Versioning](https://semver.org/).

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
