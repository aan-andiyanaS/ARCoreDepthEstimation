# Project File Manifest — ARCore Depth Estimation

## Overview
A single-module Android app that renders ARCore depth as a heatmap overlay on the camera feed using `GLSurfaceView` and OpenGL.

## Top-level files
- `settings.gradle.kts` — Gradle settings
- `build.gradle.kts` — Root build config (Kotlin DSL)
- `.gitignore` — Standard Android/Gradle ignores
- Documentation markdown files (overview, setup, references)

## App module (`app/`)
- `build.gradle.kts` — Module config (minSdk 24, target/compile 35, ARCore 1.42.0, Kotlin 1.9.10, viewBinding enabled)
- `proguard-rules.pro` — Release rules (currently basic)

### Source (`app/src/main/java/com/example/arcordepth/`)
- `DepthVisualizationActivity.kt` — Activity wiring: ARCore install check, camera permission, session config, connects renderer callbacks to status UI
- `DepthARRenderer.kt` — GL renderer that updates the ARCore session, draws camera background, and forwards depth images to the overlay renderer
- `BackgroundRenderer.kt` — External texture renderer for the camera feed
- `DepthRenderer.kt` — Converts 16-bit depth to a heatmap bitmap/texture and draws it with alpha blending; tunables for near/mid/far stops and opacity
- `DisplayRotationManager.kt` — Keeps ARCore display geometry in sync with surface size/rotation
- `DepthUtils.kt` — Helper color-mapping utilities (grayscale/heatmap); not used in the main loop
- `PermissionManager.kt` — General permission helper (currently unused by the activity)

### Resources (`app/src/main/res/`)
- `layout/activity_depth_visualization.xml` — `GLSurfaceView` plus a top-left overlay with status and legend text
- `values/strings.xml` — App name and theme strings
- `values/colors.xml` — Basic color definitions
- `mipmap/` — Launcher icons

### Manifest
- `AndroidManifest.xml`
  - Permissions: `CAMERA`
  - Features: `android.hardware.camera.ar` required, `com.google.ar.core.depth` optional (`required="false"`), `android.hardware.camera` required, GLES2 required
  - Metadata: `com.google.ar.core` set to `required`
  - Activity: `.DepthVisualizationActivity` (portrait launcher)

## Key behaviors reflected in the files
- Depth mode is configured to `Config.DepthMode.AUTOMATIC` when supported
- Rendering uses a GLSurfaceView pipeline (no ImageView/bitmap UI widget)
- Depth overlay is a heatmap (red near → blue far) with per-pixel alpha; invalid depth becomes transparent
- Status overlay shows depth availability and the latest depth resolution
- Depth feature is opportunistic; app still runs on devices without depth (overlay absent)
