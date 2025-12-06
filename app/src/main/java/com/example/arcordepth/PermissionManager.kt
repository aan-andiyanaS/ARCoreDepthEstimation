package com.example.arcordepth

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Helper class for managing runtime permissions required by the ARCore Depth Visualization app.
 */
object PermissionManager {

    const val CAMERA_PERMISSION = Manifest.permission.CAMERA
    const val CAMERA_PERMISSION_REQUEST_CODE = 1001

    /**
     * Check if the camera permission has been granted.
     *
     * @param context The application context.
     * @return True if the permission is granted, false otherwise.
     */
    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            CAMERA_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Request the camera permission from the user (for API 23+).
     *
     * @param activity The activity to request the permission from.
     */
    fun requestCameraPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(CAMERA_PERMISSION),
                CAMERA_PERMISSION_REQUEST_CODE
            )
        }
    }

    /**
     * Check if a permission request result contains a granted permission.
     *
     * @param grantResults The grant results array from onRequestPermissionsResult.
     * @return True if the first result is PERMISSION_GRANTED, false otherwise.
     */
    fun isPermissionGranted(grantResults: IntArray): Boolean {
        return grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
    }
}
