# Start Here — ARCore Depth Visualization

## TL;DR (30 seconds)
1. Open `ARCoreDepthEstimation` in Android Studio.
2. Connect a physical device with Google Play Services for AR.
3. Click **Run**; grant camera permission.
4. Move the device; status turns to "Depth Available: YES" with resolution when depth frames arrive.
5. Watch the **heatmap colors** appear:
   - 🔴 **Red** = Very close (≤ 0.25m)
   - 🟠 **Orange** = Close distance (0.25m – 1.0m)
   - 🟢 **Green** = Medium distance (around 1.0m)
   - 🔵 **Blue** = Far (1.0m – 3.0m+)
   - If the device lacks Depth API, you'll just see the camera feed.

## What you have
- GLSurfaceView-based app that overlays ARCore depth as a heatmap.
- Depth is optional (`com.google.ar.core.depth` marked `required="false"`).
- Key code: `DepthVisualizationActivity`, `DepthARRenderer`, `DepthRenderer` (heatmap), `BackgroundRenderer`, `DisplayRotationManager`.
- Docs to read next:  
  - 2 min: `QUICK_REFERENCE.md`  
  - Setup/troubleshooting: `SETUP.md`  
  - Behavior details: `README.md`, `DEPTH_VISUALIZATION_EXPLAINED.md`

## If something looks off
- Status stuck at “Depth Available: Waiting...” → move device; ensure Depth API support.
- No colors, only camera → device likely lacks Depth API; behavior is expected.
- ARCore missing prompt → install/update “Google Play Services for AR”.

## Tunables to know
- `DepthRenderer.kt`: `NEAR_METERS`, `MID_METERS`, `FAR_METERS`, `OVERLAY_ALPHA`, per-pixel alpha (170).
- `activity_depth_visualization.xml`: status/legend text styling.
- `AndroidManifest.xml`: depth feature stays optional unless you need to block unsupported installs.
