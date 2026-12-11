# PIXI ZERO

**Pro Photography & Cinema Camera Engine for Android** (`com.mughaldev.pixizero`)

<!-- VERSION_BADGE -->[![Release v1.0.1](https://img.shields.io/badge/RELEASE-v1.0.1-ffffff?style=for-the-badge&labelColor=050505&color=1e1e22)](https://github.com/mughaldev0/PixiLab/releases/tag/v1.0.1)<!-- /VERSION_BADGE -->
![OpenGL ES 3.0](https://img.shields.io/badge/OPENGL%20ES-3.0%20SINGLE--PASS-8e8e93?style=for-the-badge&labelColor=050505&color=121214)
![Presets & LUTs](https://img.shields.io/badge/LIBRARY-52%20PRESETS%20%7C%2024%203D%20LUTS-8e8e93?style=for-the-badge&labelColor=050505&color=121214)
![Kotlin](https://img.shields.io/badge/KOTLIN-JETPACK%20COMPOSE-8e8e93?style=for-the-badge&labelColor=050505&color=121214)
![Min SDK](https://img.shields.io/badge/ANDROID-API%2024%2B-8e8e93?style=for-the-badge&labelColor=050505&color=121214)

> Calibrated Black, Gray & White hardware interface (`#050505` / `#121214` / `#1E1E22` / `#2C2C30` / `#FFFFFF`) powered by a zero-lag single-pass OpenGL ES 3.0 GLSL uber-shader, Multi-Preset Layer Compositor, 52 curated offline film & cinema presets, 24 built-in 3D LUTs, live GPU `2.5x` Focus Loupe, and BYOK Gemini 2.5 Flash AI Colorist.

---

## Direct APK Download

<!-- APK_LINK -->**[DOWNLOAD pixi-zero-v1.0.1.apk (v1.0.1)](https://github.com/mughaldev0/PixiLab/releases/download/v1.0.1/pixi-zero-v1.0.1.apk)**<!-- /APK_LINK -->

---

## GPU Rendering & Control Architecture

PIXI ZERO keeps camera sensor frames 100% in GPU VRAM via `GL_TEXTURE_EXTERNAL_OES` (`samplerExternalOES`) — never copying live frames to CPU `Bitmap` objects during preview, loupe magnification, or 60fps graded cinema video recording.

```text
CameraX + Camera2 Interop (Manual ISO / Shutter / Focus / Kelvin WB / EV / Front AE Fix)
        │
        ▼  Zero-Copy SurfaceTexture (GL_TEXTURE_EXTERNAL_OES)
┌─────────────────────────────────────────────────────────────────────────┐
│           SINGLE-PASS OPENGL ES 3.0 UBER-SHADER (< 2ms / frame)         │
│  • Multi-Preset Layer Compositor (Normal / Multiply / Screen / Overlay /│
│    Soft Light / Color) compiled into merged Tone, 256×1 RGB Curve,      │
│    Split-Tone, Halation/Vignette/Grain & up to 3 simultaneous 3D LUTs   │
│  • Interactive 2.5x GPU Focus Loupe with live Focus Peaking             │
│  • GPU Anamorphic De-Squeeze (1.0x / 1.33x / 1.55x / 2.0x)              │
│  • Cinema False Color IRE Exposure Map + Zebras + L|R Split-Screen Wipe │
└───────────────┬─────────────────────────────────────────┬───────────────┘
                │                                         │
                ▼                                         ▼
     Live Viewfinder Surface               Direct Hardware MediaCodec /
     (60fps + RGB Histogram)               Dual-Save Still / Burst / AEB
                                           (Graded + Clean RAW + Archival)

All UI Controls, C1–C3 Memory Slots, Preset Stacks & Gemini Tool Calls
               ──► CameraCommandBus ──► CameraState (StateFlow)
```

---

## Core Capabilities

### Single-Pass OpenGL ES 3.0 Engine & Focus Loupe
- **Hardware Camera2 Controls:** Tactile machined ruler dials for Exposure EV (`-3.0` to `+3.0`), ISO (`50–6400`), Shutter Speed, Manual Focus Diopters, and White Balance (`2500K–8500K`), with adaptive front-camera AE exposure and face-priority tuning.
- **Interactive `2.5x` GPU Focus Loupe:** Long-press and drag anywhere on the live viewfinder to inspect critical focus inside a circular `2.5x` GPU magnifier with automatic Focus Peaking and monochrome reticle hairlines — zero frame drops and preview-only (never burned into captures).
- **Pro Optical Overlays:** Single-pass GPU **Anamorphic De-Squeeze** (`1.0x`, `1.33x`, `1.55x`, `2.0x`), **Cinema False Color IRE Map**, Focus Peaking, Highlight Zebras, Live RGB Histogram, 2-Axis Gyroscope Horizon Level, and screen-space locked **Left | Right Split-Screen RAW | GRADED** wipe.
- **Capture Modes:** Single Still, Dual-Save (Graded + Clean), High-Speed Burst, Auto-Exposure Bracketing (AEB), 60fps Graded Cinema Video, and physical Volume Key shutter.

### Multi-Preset Layer Compositor & Stackable CC Engine
- **Stack Multiple Presets Simultaneously:** Layer 2, 3, or more presets in bottom-to-top order with per-layer **Blend Modes** (`Normal`, `Multiply`, `Screen`, `Overlay`, `Soft Light`, `Color`), **Master Opacity (0–100%)**, and granular **Inner-Property Toggles** (Tone, Curve, Color, Optics, LUT) compiled in one single-pass GPU draw call.
- **One-Tap Stack Baking:** Freeze any multi-preset stack into a single clean custom `.pixi.json` preset.
- **5 Reorderable CC Layers + 14-Step Undo:** Move layers up/down in real time, solo (`S`), toggle (`ON`/`OFF`), or blend Tone & Exposure, interactive 5-point Master / R / G / B Hermite Tone Curves (`256×1` `GL_TEXTURE_2D`), Color & Split-Tone, Cinema Optics (Halation, Vignette, 35mm Grain), and 3D `.cube` LUTs.

### 52 Curated Offline Presets + 24 Built-In 3D LUTs
- **Instant Clean Reset:** `Original` (`Unprocessed`) pinned at the top of the library resets all CC layers, curves, stacks, and LUTs back to neutral sensor output.
- **52 Authentic Factory Looks (Zero Setup, 100% Offline):**
  - **Film Stock (12):** Kodak Portra 400, Kodak Portra 800, Kodak Gold 200, Kodak Ektar 100, Kodachrome 64, Cinestill 800T, Cinestill 50D, Fuji Classic Chrome, Fuji Velvia 50, Fuji Provia 100F, Fuji Superia 400, Agfa Vista 400
  - **Cinema (12):** Teal & Orange Anamorphic, Bleach Bypass, Golden Hour Haze, Log-C Flat Base, Dune Desert Warmth, Blade Runner Teal, Oppenheimer IMAX, Fincher Cold Steel, Wes Pastel Warmth, Matrix Emerald, Wong Kar-wai Emerald, Amélie Amber
  - **Portrait (8):** Natural Skin Glow, Warm Editorial, Creamy Studio, Matte Pastel, Soft High Key, Deep Bronze, Porcelain Cool, Dramatic Chiaroscuro
  - **Street (8):** Urban Grit, Concrete Cool, Tokyo Rain, Subway Tungsten, Vintage Chrome, Cross Process, Lomo 800, High Contrast Street
  - **Noir & Monochrome (6):** Ilford HP5 Noir, Leica Monochrom, Kodak Tri-X 400, Ansel Landscape B&W, Silver Gelatin, Infrared B&W
  - **Night & Neon (6):** Tokyo Cyber Night, Cyberpunk Magenta, Midnight Cobalt, Sodium Vapor, Emerald Club, Deep Space Astro
- **24 Built-In Offline 3D LUTs + Local `.cube` Vault:** Hardware-interpolated `17×17×17` `GL_TEXTURE_3D` LUTs across `Film` (8), `Cinema` (8), `Monochrome` (4), and `Creative` (4), plus live LUT Intensity slider, local `.cube` file import, and direct GitHub Raw `.cube` downloads.

### Pro Photographer Ease-of-Access UI/UX
- **4-Edge Balanced Monochrome HUD:** Clean Top status bar, Left & Right quick-access rails with tap-outside popover dismissal, single Eye Clean HUD toggle, and compact Bottom Shutter Deck.
- **Right-Edge Vertical EV Swipe:** Slide vertically along the right edge of the viewfinder for rapid `-3.0..+3.0 EV` exposure compensation with an auto-fading monospace HUD readout.
- **Instant Focal-Length Snap Pills:** One-tap `0.6x` / `1x` / `2x` / `3x` / `5x` focal buttons and `FRONT` lens flip in the shutter deck alongside smooth pinch-to-zoom.
- **Recent & Starred Quick-Jump Bar:** Pinned horizontal strip at the top of `PRESETS` remembers recently applied and starred looks across sessions.
- **One-Tap Full Backup & Offline QR Sharing:** Export or restore all custom presets, baked stacks, `C1` / `C2` / `C3` memory slots, and starred favorites in a single `.pixi.json` bundle, or share individual looks offline via GZIP+Base64 QR codes.

### BYOK Gemini 2.5 Flash AI Colorist
- Zero backend required: bring your own Gemini API key stored locally via Android `EncryptedSharedPreferences`.
- Direct REST Function Calling (`gemini-2.5-flash:generateContent`) routes all AI grading tools strictly through `CameraCommandBus` — including stacking presets, adjusting blend modes, tuning curves/CC layers, and matching colors from reference photos picked via the zero-permission Android Photo Picker.

---

## Install via GitHub CLI (`gh`)

Install the latest compiled APK directly from GitHub Releases on desktop or mobile (Termux + `gh`):

```bash
# Download the newest PIXI ZERO release APK (replace <owner>/<repo> with your fork/repo)
gh release download -R <owner>/<repo> --pattern '*.apk'

# Optional: push directly to a connected Android device via ADB
adb install -r pixi-zero-v1.0.*.apk
```

---

## Build Locally & Automated CI/CD

### Local Gradle Build
```bash
chmod +x ./gradlew
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Zero-Touch GitHub Release Pipeline
Every push to `main` automatically runs `.github/workflows/build-and-release.yml`:
1. Restores the debug keystore and compiles `app-debug.apk` on JDK 17 (`temurin`).
2. Versions and packages `pixi-zero-v1.0.<run_number>.apk` with a SHA-256 checksum.
3. Publishes a GitHub Release with auto-generated commit changelog and `gh` download command.
4. Updates the `VERSION_BADGE` and `APK_LINK` markers in this `README.md` (`[skip ci]`).
5. Deploys `/docs/index.html` to GitHub Pages with live latest-release APK detection.
