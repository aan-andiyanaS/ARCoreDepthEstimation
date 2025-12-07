package com.example.arcordepth

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.Surface
import com.google.ar.core.Session

/**
 * Manages display rotation changes for ARCore session.
 * Ensures the camera background is oriented correctly based on device rotation.
 */
class DisplayRotationManager(private val activity: Activity?) {
    companion object {
        private const val TAG = "DisplayRotationManager"
    }

    private val displayManager: DisplayManager? =
        activity?.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    private var viewportWidth = 0
    private var viewportHeight = 0
    private var viewportChanged = false
    private var deviceRotation = Surface.ROTATION_0

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                // Mark viewport dirty so the next frame updates display geometry.
                viewportChanged = true
            }
        }
    }

    fun onResume() {
        displayManager?.registerDisplayListener(displayListener, null)
    }

    fun onPause() {
        displayManager?.unregisterDisplayListener(displayListener)
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        viewportWidth = width
        viewportHeight = height
        viewportChanged = true
    }

    /**
     * Update ARCore session display geometry based on device rotation and surface size.
     * This ensures the camera background is rendered with the correct orientation.
     */
    fun updateSessionIfNeeded(session: Session) {
        if (activity == null) return

        val rotation = activity.display?.rotation
            ?: activity.windowManager.defaultDisplay.rotation
        if (rotation != deviceRotation) {
            deviceRotation = rotation
            viewportChanged = true
        }

        if (viewportChanged && viewportWidth > 0 && viewportHeight > 0) {
            // Inform ARCore about the current display geometry (rotation + viewport).
            session.setDisplayGeometry(rotation, viewportWidth, viewportHeight)
            viewportChanged = false
            Log.d(TAG, "Display geometry updated: rotation=$rotation size=${viewportWidth}x$viewportHeight")
        }
    }
}
