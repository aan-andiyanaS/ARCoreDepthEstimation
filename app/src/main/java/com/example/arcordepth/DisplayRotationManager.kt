package com.example.arcordepth

import android.app.Activity
import android.view.Surface
import android.util.Log
import com.google.ar.core.Session

/**
 * Manages display rotation changes for ARCore session.
 * Ensures the camera background is oriented correctly based on device rotation.
 */
class DisplayRotationManager(private val activity: Activity?) {
    companion object {
        private const val TAG = "DisplayRotationManager"
    }
    
    private var prevRotation = -1

    fun onSurfaceChanged(width: Int, height: Int) {
        // Will be called after surface changes; rotation logic in updateSessionIfNeeded
    }

    /**
     * Update ARCore session display geometry based on device rotation.
     * This ensures the camera background is rendered with the correct orientation.
     */
    fun updateSessionIfNeeded(session: Session) {
        if (activity == null) return
        
        val rotation = activity.display?.rotation ?: Surface.ROTATION_0
        if (rotation == prevRotation) return
        
        prevRotation = rotation
        
        // Set ARCore session display geometry to match device rotation
        session.setDisplayGeometry(rotation)
        Log.d(TAG, "Display rotation updated to: $rotation")
    }
}
