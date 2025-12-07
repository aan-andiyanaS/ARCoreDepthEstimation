# ARCore Depth Visualization — Quick Reference

## Getting started (2 minutes)
- Android Studio Hedgehog+ with SDK 35
- Physical Android device with ARCore; Depth API recommended for the overlay
- Steps: open project → let Gradle sync → connect device → Run → grant camera permission → move device to initialize depth

### CLI run
```bash
./gradlew installDebug
adb shell am start -n com.example.arcordepth/.DepthVisualizationActivity
```

## Project structure (essentials)
- `DepthVisualizationActivity.kt` — Activity setup, permission + ARCore install checks, connects renderer and UI overlay text
- `DepthARRenderer.kt` — GL renderer driving session updates and camera/depth drawing
- `BackgroundRenderer.kt` — Draws the camera texture
- `DepthRenderer.kt` — Converts 16-bit depth to a heatmap texture and draws it with alpha blending
- `DisplayRotationManager.kt` — Keeps display geometry in sync with device rotation
- `DepthUtils.kt` — Optional grayscale/heatmap helpers (not used in the main loop)
- `res/layout/activity_depth_visualization.xml` — `GLSurfaceView` with status + legend overlay
- `AndroidManifest.xml` — Depth feature is optional (`com.google.ar.core.depth` required="false")

## Key code snippets

### Enable depth mode
```kotlin
val session = Session(context)
if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
    val config = session.config
    config.depthMode = Config.DepthMode.AUTOMATIC
    session.configure(config)
}
```

### Acquire depth each frame
```kotlin
val frame = session.update()
val depthImage = try {
    frame.acquireDepthImage16Bits()
} catch (_: NotYetAvailableException) {
    null
}
depthImage?.use { image ->
    // Forward to DepthRenderer.updateDepthTexture(image)
}
```

### Heatmap stops (DepthRenderer)
- `NEAR_METERS = 0.25f` → red/orange
- `MID_METERS = 1.0f` → orange → green
- `FAR_METERS = 3.0f` → green → blue, darker beyond
- Invalid/zero depth → transparent
- Overlay alpha: `OVERLAY_ALPHA = 0.75f`, per-pixel alpha 170

## On-screen legend
- Legend text (top-left): `Red = Near | Green/Orange = Mid | Blue = Far`
- Status text updates with depth availability and latest resolution when frames arrive

## Troubleshooting quick reference
| Issue | Likely cause | Fix |
| --- | --- | --- |
| "Depth Supported: OFF" | Device/Play Services lacks Depth API | Use a Depth-capable device or update ARCore |
| "Depth Available: Waiting..." | Depth frames not ready yet | Move device; give ARCore time to initialize |
| Camera only, no overlay | Depth not available/unsupported | Confirm depth support; watch logcat for errors |
| Permission dialog reappears | Permission denied | Grant camera permission in system settings |

## Tunables
- Adjust heatmap range/alpha in `DepthRenderer.kt`
- Change legend/status text in `activity_depth_visualization.xml` or `DepthVisualizationActivity.kt`
- Depth feature is optional in the manifest; leave as-is unless you want to block unsupported installs

## Device compatibility
- Best: devices with ToF/stereo/structured light (Pixel 5+/many flagships)
- Will run without depth: camera feed only, no heatmap
- Emulator: not supported for Depth API

## Debug commands
```bash
adb logcat | findstr DepthARRenderer
adb logcat | findstr DepthVisualization
```

## Pre-launch checks
- ARCore/Google Play Services for AR installed on device
- Camera permission granted
- Device reports depth support if you expect the overlay
- Status text switches to "Depth Available: YES" after moving the device
