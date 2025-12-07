# Depth Visualization Explained (Current Implementation)

## What this app shows
- ARCore Depth API in **AUTOMATIC** mode (depth is opportunistic; app still runs without it).
- Live camera feed rendered via `GLSurfaceView` + OpenGL.
- Depth heatmap overlay (not grayscale):
  - Near (~≤0.25 m): red/orange
  - Mid (~0.25–1.0 m): orange → green
  - Far (~1.0–3.0 m): green → blue
  - Beyond ~3 m: dark blue
  - Invalid/zero depth: fully transparent
- Overlay alpha: per-pixel 170 with global multiplier `OVERLAY_ALPHA = 0.75`.
- On-screen legend: `Red = Near | Green/Orange = Mid | Blue = Far`.

## Sensor fusion recap (ARCore)
1. Detects available sensors (camera + IMU; ToF/stereo/structured light if present).
2. If supported, fuses hardware depth with motion and RGB to output a 16-bit depth image (millimeters).
3. If unsupported, app still runs but no depth overlay appears.

## App pipeline (per frame)
1. `DepthARRenderer.onDrawFrame`  
   - Updates display geometry via `DisplayRotationManager`.  
   - Binds camera texture, calls `session.update()`.  
   - Draws camera background (`BackgroundRenderer`).
2. Depth acquisition  
   - Tries `frame.acquireDepthImage16Bits()`.  
   - If available, forwards the `Image` to `DepthRenderer.updateDepthTexture`.
3. Heatmap conversion (`DepthRenderer`)  
   - Reads plane 0 as little-endian 16-bit millimeters with row/pixel stride handling.  
   - Converts to meters, maps to heatmap stops (`NEAR_METERS = 0.25f`, `MID_METERS = 1.0f`, `FAR_METERS = 3.0f`).  
   - Invalid/zero → transparent; valid → ARGB with per-pixel alpha 170.  
   - Writes into a reused `Bitmap`, uploads to a GL texture.
4. Drawing overlay  
   - Fullscreen quad with `uAlpha` (global overlay alpha) and the per-pixel alpha from the texture.  
   - Uses transformed UVs from the camera to keep alignment.
5. UI overlay  
   - `DepthARRenderer` invokes `onFrameUpdate` so `DepthVisualizationActivity` can show depth availability and the latest depth resolution in the status TextView.

## Threading and performance
- All rendering and depth processing happen on the GL thread (no separate worker thread).
- Buffers and the bitmap are reused to avoid allocations.
- Depth texture updates only when a depth image is available; otherwise the overlay is skipped.

## Key files for this behavior
- `DepthVisualizationActivity.kt` — session config (`Config.DepthMode.AUTOMATIC` when supported), permission + ARCore install checks, status UI updates.
- `DepthARRenderer.kt` — orchestrates per-frame updates, background draw, depth acquisition, overlay draw.
- `DepthRenderer.kt` — depth→heatmap conversion and GL texture upload; tunables for near/mid/far and alpha.
- `BackgroundRenderer.kt` — draws the camera stream.
- `DisplayRotationManager.kt` — keeps ARCore display geometry in sync with rotation/size.

## Known limitations and behaviors
- Devices without Depth API support: camera feed only (no overlay).
- Depth can take a moment to initialize; status shows “Depth Available: Waiting...” until frames arrive.
- Depth image resolution comes from ARCore; values are displayed in the status text when available.
- Emulator is not supported for the Depth API.

## Quick color mapping reference (DepthRenderer)
```
<= 0.25 m          : red → orange
0.25 m – 1.0 m     : orange → green
1.0 m – 3.0 m      : green → blue
> 3.0 m            : dark blue
invalid / zero     : transparent
per-pixel alpha    : 170
global overlay     : OVERLAY_ALPHA = 0.75
```
