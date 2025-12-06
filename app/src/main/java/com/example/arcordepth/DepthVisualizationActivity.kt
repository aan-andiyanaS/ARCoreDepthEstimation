package com.example.arcordepth

import android.Manifest
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Main activity for real-time depth estimation visualization using ARCore Depth API.
 * 
 * Architecture:
 * - GLSurfaceView is the primary rendering surface
 * - DepthARRenderer handles all OpenGL rendering (camera feed + depth overlay)
 * - BackgroundRenderer draws the camera feed texture
 * - DepthRenderer converts 16-bit depth to grayscale and overlays it
 * - UI updates happen via callbacks from the renderer
 */
class DepthVisualizationActivity : AppCompatActivity() {

    private companion object {
        private const val TAG = "DepthVisualization"
        private const val CAMERA_PERMISSION_CODE = 1001
    }

    // ARCore session
    private var arSession: Session? = null
    private val arCoreInstalled = AtomicBoolean(false)

    // UI Elements
    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var statusTextView: TextView
    private lateinit var legendTextView: TextView

    // Renderer
    private var depthARRenderer: DepthARRenderer? = null
    private var displayRotationManager: DisplayRotationManager? = null

    // State
    private var cameraPermissionGranted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_depth_visualization)

        // Initialize UI elements
        glSurfaceView = findViewById(R.id.gl_surface_view)
        statusTextView = findViewById(R.id.status_text_view)
        legendTextView = findViewById(R.id.legend_text_view)

        // Set up legend text
        legendTextView.text = "White = Near | Black = Far"

        // Configure GLSurfaceView for rendering
        setupGLSurfaceView()

        // Check for ARCore availability and request permissions
        checkArCoreAndRequestPermissions()
    }

    private fun setupGLSurfaceView() {
        glSurfaceView.setEGLContextClientVersion(2)
        
        depthARRenderer = DepthARRenderer()
        displayRotationManager = DisplayRotationManager(this)
        
        glSurfaceView.setRenderer(depthARRenderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        
        // Callback for frame updates (to update UI)
        depthARRenderer?.onFrameUpdate = { frame ->
            runOnUiThread {
                try {
                    frame.acquireDepthImage16Bits().use { depthImage ->
                        if (depthImage.width > 0) {
                            statusTextView.text =
                                "Depth Available: YES\nResolution: ${depthImage.width}x${depthImage.height}"
                        }
                    }
                } catch (e: Exception) {
                    statusTextView.text = "Depth Available: Waiting...\n(Move device to initialize)"
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()

        if (!arCoreInstalled.get()) {
            checkArCoreAndRequestPermissions()
            return
        }

        if (!cameraPermissionGranted) {
            requestCameraPermission()
            return
        }

        try {
            // Create or resume ARCore session
            if (arSession == null) {
                try {
                    arSession = Session(this)
                    configureDepthMode(arSession!!)
                    
                    // Connect session to renderer
                    depthARRenderer?.setSession(arSession!!)
                    depthARRenderer?.setDisplayRotationManager(displayRotationManager!!)
                } catch (e: Exception) {
                    Log.e(TAG, "ARCore Session error: ${e.message}")
                    showErrorDialog(
                        "ARCore Session",
                        "Failed to initialize ARCore: ${e.message}\n\nThis device may not support the required features."
                    )
                    return
                }
            }
            
            // Always resume the session before rendering
            arSession?.resume()
            
            glSurfaceView.onResume()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume ARCore session", e)
            showErrorDialog("ARCore Error", "Failed to start ARCore: ${e.message}")
        }
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
        arSession?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        depthARRenderer?.shutdown()
        arSession?.close()
        arSession = null
    }

    /**
     * Check if ARCore is installed and available.
     */
    private fun checkArCoreAndRequestPermissions() {
        when (ArCoreApk.getInstance().requestInstall(this, !arCoreInstalled.get())) {
            ArCoreApk.InstallStatus.INSTALL_REQUESTED -> {
                arCoreInstalled.set(false)
                return
            }

            ArCoreApk.InstallStatus.INSTALLED -> {
                arCoreInstalled.set(true)
                requestCameraPermission()
            }

            else -> {
                showErrorDialog(
                    "ARCore Not Installed",
                    "ARCore is required to run this app. Please install it from Google Play."
                )
            }
        }
    }

    /**
     * Request CAMERA permission from the user.
     */
    private fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            cameraPermissionGranted = true
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                cameraPermissionGranted = true
                // Resume will be called automatically
            } else {
                showErrorDialog(
                    "Permission Denied",
                    "Camera permission is required to use this app."
                )
            }
        }
    }

    /**
     * Configure the ARCore session to use the Depth API.
     * Enables automatic depth mode if supported by the device.
     */
    private fun configureDepthMode(session: Session) {
        val config = session.config
        val isDepthSupported = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)

        statusTextView.text = if (isDepthSupported) {
            config.depthMode = Config.DepthMode.AUTOMATIC
            session.configure(config)
            "Depth Supported: ON"
        } else {
            "Depth Supported: OFF"
        }

        Log.i(TAG, "Depth mode configured. Supported: $isDepthSupported")
    }

    /**
     * Show an error dialog and exit the app.
     */
    private fun showErrorDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Exit") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }
}
