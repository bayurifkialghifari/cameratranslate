# AGENTS.md

Guidance for coding agents and contributors working in this repository.

## Build and test

Windows PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

- `local.properties` is required and gitignored.
- Compile SDK and target SDK are 36; min SDK is 26; JVM target is 17.
- `testDebugUnitTest` must pass before any commit touching `engine/`.

## Architecture rules

- Keep everything under `engine/` strictly free of Android imports so it stays JVM unit-testable.
- Keep `OcrEngine` and `TranslationEngine` interfaces thin so non-GMS PaddleOCR / ONNX Runtime backends can be swapped in cleanly.
- Never call cloud translation APIs or send captured images/text off the device. Network access is limited strictly to user-initiated ML Kit NMT model downloads and user-triggered FX rate refreshes.
- Keep `TranslationLog` in memory only. Never persist captured frames or translated text to disk.
- Stop CameraX cleanly in `onStop()`.
- Put every user-facing string in **both** `res/values/strings.xml` and `res/values-in/strings.xml`.

## Product & visual honesty rules

- Never fabricate FPS, OCR latency, model status, or translations.
- Always surface honest model state (`Ready offline` vs `Model needed`).
- Single UI accent color: **Acid Volt** (`#C8F135` fill with `#101114` ink; `#476400` text accent in light mode) on matte stone/obsidian neutral base matching sibling app `CameraTransfer` (no generic blue).
- Verify both light and dark themes.

## Git workflow rules

- Make **atomic Conventional Commits** per logical unit (`feat:`, `fix:`, `test:`, `docs:`, `chore:`).
