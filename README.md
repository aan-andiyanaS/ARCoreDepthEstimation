# ARCore Depth Estimation Visualization

Android app that overlays ARCore Depth API data as a **heatmap** on the live camera feed. The app uses `Config.DepthMode.AUTOMATIC`, a `GLSurfaceView`, and OpenGL renderers to combine the camera background with a semi-transparent depth overlay.

### 🎨 Heatmap Color Guide
- **Red** = Very close (≤ 0.25m / 25 cm) — Your hand, very close objects
- **Orange** = Close to medium (0.25m – 1.0m) — Desk, face distance  
- **Green** = Medium distance (1.0m) — Person at arm's length
- **Blue** = Far (1.0m – 3.0m+) — Walls, furniture
- **Dark Blue** = Very far (> 3.0m) — Far background
- **Transparent** = No valid depth data — Reflective surfaces

## What the app does
- Uses a single `DepthVisualizationActivity` with a `GLSurfaceView`
- Configures `Session` depth mode automatically when supported
- Renders the camera stream via `BackgroundRenderer`
- Converts 16-bit depth images to a **heatmap** in `DepthRenderer`
  - Near ≈ 0.25 m → red/orange
  - Mid ≈ 1.0 m → green/yellow
  - Far ≈ 3.0 m+ → blue (darker when farther)
  - Invalid/zero depth → transparent
- Updates a small status overlay with depth availability and resolution
- Handles ARCore availability checks and camera permission prompts

## Project structure
```
ARCoreDepthEstimation/
├─ settings.gradle.kts
├─ build.gradle.kts
├─ app/
│  ├─ build.gradle.kts
│  ├─ proguard-rules.pro
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ java/com/example/arcordepth/
│     │  ├─ DepthVisualizationActivity.kt   # Activity, session/permission wiring, UI overlay text
│     │  ├─ DepthARRenderer.kt              # GL renderer that drives ARCore frames
│     │  ├─ BackgroundRenderer.kt           # Draws camera texture
│     │  ├─ DepthRenderer.kt                # Builds and draws depth heatmap texture
│     │  ├─ DisplayRotationManager.kt       # Keeps display geometry in sync
│     │  ├─ DepthUtils.kt                   # Extra helpers (grayscale/heatmap utilities)
│     │  └─ PermissionManager.kt            # Unused helper kept for reuse
│     └─ res/
│        ├─ layout/activity_depth_visualization.xml  # GLSurfaceView + status/legend overlay
│        └─ values/{strings.xml, colors.xml}
└─ Documentation (.md files)
```

## Requirements
- Physical Android device with Google Play Services for AR
- Depth API support for best results (ToF/stereo/structured light); app still runs with depth off
- Android 5.0 (API 24) or higher
- Android Studio Hedgehog (2023.1.1) or later
- SDK 35, Kotlin 1.9.10, Gradle plugin 8.1.x

## Setup
1. Open the project in Android Studio (`File > Open > ARCoreDepthEstimation`).
2. Let Gradle sync and ensure SDK 35 is installed.
3. Connect a physical device with USB debugging enabled.
4. Run the app (`Run > Run 'app'`); grant camera permission on device.

### Command line
```bash
./gradlew installDebug
adb shell am start -n com.example.arcordepth/.DepthVisualizationActivity
```

## How it works
1. **Session configuration**  
   `DepthVisualizationActivity` checks ARCore availability, requests camera permission, and configures `Config.DepthMode.AUTOMATIC` when supported. Depth is optional in the manifest (`com.google.ar.core.depth` is not required), so the app can still start if a device lacks depth.

2. **Rendering loop**  
   `DepthARRenderer` runs on the GL thread. Each frame it:
   - Updates display geometry via `DisplayRotationManager`
   - Sets the camera texture for ARCore and calls `session.update()`
   - Draws the camera background
   - Tries `frame.acquireDepthImage16Bits()`; if available, forwards the image to `DepthRenderer`

3. **Depth processing** (`DepthRenderer`)  
   - Reads the 16-bit depth plane (millimeters) with little-endian stride handling
   - Converts to meters and maps to a heatmap:
     - `<= 0.25 m` → red/orange
     - `0.25–1.0 m` → orange → green
     - `1.0–3.0 m` → green → blue
     - `> 3.0 m` → dark blue
   - Writes pixels into a reused `Bitmap`, uploads it as a GL texture, and draws a fullscreen quad with alpha blending (`uAlpha` plus per-pixel alpha 170)

4. **UI overlay**  
   The layout overlays two `TextView`s on top of the `GLSurfaceView`. `DepthARRenderer` notifies the activity each frame to show depth availability and the latest depth resolution. A legend clarifies the heatmap colors: `Red = Near | Green/Orange = Mid | Blue = Far`.

## Key files and tunables
- `DepthRenderer.kt`
  - Color stops: `NEAR_METERS = 0.25f`, `MID_METERS = 1.0f`, `FAR_METERS = 3.0f`
  - Global overlay alpha: `OVERLAY_ALPHA = 0.75f`
  - Per-pixel alpha: `170` when depth is valid; transparent when depth is zero/invalid
- `DepthUtils.kt`
  - Grayscale and heatmap helpers for experiments; not used by the main renderer
- `AndroidManifest.xml`
  - `com.google.ar.core.depth` is marked `required="false"`; depth is opportunistic

## Troubleshooting
- **Depth Supported: OFF** — Device/Play Services lacks Depth API; the app will show only the camera feed.
- **Depth Available: Waiting...** — Move the device to help ARCore initialize tracking; depth frames may take a moment to stream.
- **Black overlay or no colors** — Depth frames not available; watch logcat for `DepthARRenderer` messages and confirm device depth support.
- **ARCore not installed** — Install/update “Google Play Services for AR” from the Play Store when prompted.

## Notes
- Rendering and depth processing run on the GL thread; there is no separate worker thread for depth.
- View binding is enabled but the activity currently uses `findViewById`.
- The app targets SDK 35, min SDK 24, and uses Java/Kotlin 1.8 bytecode.

## License
Provided as-is for learning and extension. Use freely in your own projects.
