# ARCore Depth Visualization — Setup & Deployment

## Quick checklist
- Android Studio Hedgehog (2023.1.1+) with SDK 35 installed
- Physical Android device with Google Play Services for AR
- Depth API support recommended (app still runs without the overlay)
- USB debugging enabled on the device

## Step-by-step
1. **Open project**: `File > Open > ARCoreDepthEstimation`
2. **Wait for sync**: install any SDK/platform prompts (compile/target SDK 35)
3. **Build**: `Build > Rebuild Project`
4. **Connect device**: verify it appears in **Run > Select Device**
5. **Run**: click **Run 'app'** (or use CLI below) and accept the camera permission prompt

### Command line deploy
```bash
cd ARCoreDepthEstimation
./gradlew installDebug
adb shell am start -n com.example.arcordepth/.DepthVisualizationActivity
```

## First run expectations
- App opens to a black background with the camera feed
- Legend shows: `Red = Near | Green/Orange = Mid | Blue = Far`
- Status text reads "Depth Supported: ON/OFF" based on capability, then updates to "Depth Available: YES" with resolution once frames arrive
- On devices without Depth API support you will only see the camera feed (no overlay)

## Device compatibility tips
- Best results: devices with ToF/stereo/structured-light depth (Pixel 5+/recent flagships)
- Depth feature is **not required** in the manifest; installation is allowed on devices without depth
- Emulator does not support the Depth API

## Troubleshooting
- **Depth Supported: OFF**: Device/Play Services lacks Depth API; overlay disabled
- **Depth Available: Waiting...**: Move the device so ARCore can initialize tracking
- **Only camera, no colors**: Depth frames not available; confirm device support and watch logcat
- **ARCore missing**: Install/update "Google Play Services for AR" when prompted
- **ADB/device not visible**: `adb devices`, reinstall drivers (Windows), restart ADB (`adb kill-server && adb start-server`)

## Where to tweak visualization
- `DepthRenderer.kt`: adjust `NEAR_METERS`, `MID_METERS`, `FAR_METERS`, `OVERLAY_ALPHA`, or per-pixel alpha
- `DepthUtils.kt`: extra grayscale/heatmap helpers for experiments (not used in the main loop)
- `activity_depth_visualization.xml`: update status/legend text or styling

## Version info
- Kotlin 1.9.10, ARCore 1.42.0
- minSdk 24, target/compileSdk 35
- OpenGL ES 2.0 required; depth feature optional (`com.google.ar.core.depth` required="false")
