# Documentation Guide

Use this to jump to the right doc for the current code (heatmap overlay on GLSurfaceView, depth optional).

## Core docs
- `README.md` — Overview, requirements, how the GLSurfaceView + heatmap works, key tunables.
- `SETUP.md` — Install/run checklist, first-run expectations, troubleshooting basics.
- `QUICK_REFERENCE.md` — Fast commands, key code snippets, color stops, on-screen legend.
- `DEPTH_VISUALIZATION_EXPLAINED.md` — How the app renders depth (GL pipeline, heatmap mapping, sensor fusion recap).
- `FILES_MANIFEST.md` — What each file does (code/resources/manifest).
- `PROJECT_DELIVERY_SUMMARY.md` — Feature checklist and specs.
- `START_HERE.md` — 30-second orientation and next steps.

## Pick a path
- **Run it now (2–3 min)**: `START_HERE.md` → `QUICK_REFERENCE.md` → run.
- **Understand the code**: `README.md` → `DEPTH_VISUALIZATION_EXPLAINED.md` → browse `app/src/main/java/com/example/arcordepth/`.
- **Fix issues**: `SETUP.md` (troubleshooting) → `QUICK_REFERENCE.md` (fast checks).
- **Verify scope**: `FILES_MANIFEST.md` (what’s included) → `PROJECT_DELIVERY_SUMMARY.md` (checks).

## Current behavior highlights (for context)
- Depth overlay is a **heatmap** (red near → blue far) drawn on a `GLSurfaceView`.
- Depth is **optional**; if unsupported, only the camera feed shows.
- Manifest marks `com.google.ar.core.depth` as `required="false"`.
- Key tunables live in `DepthRenderer.kt` (near/mid/far stops, overlay alpha).
