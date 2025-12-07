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
 * Depth visualization activity with ARCore Depth/Raw Depth and a rainbow heatmap UI.
 *
 * Keeps the ARCore pipeline but upgrades visualization, adds PiP camera preview,
 * and provides UI toggles for raw-depth ("ToF") mode and depth-only/overlay mode.
 */
class DepthVisualizationActivity : AppCompatActivity() {

    private companion object {
        private const val TAG = "DepthVisualization"
        private const val CAMERA_PERMISSION_CODE = 1001
    }

    private enum class DepthSourceMode { AUTO, RAW }
    private enum class ViewMode { HEATMAP_ONLY, OVERLAY }

    // ARCore session
    private var arSession: Session? = null
    private val arCoreInstalled = AtomicBoolean(false)

    // UI Elements
    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var statusTextView: TextView
    private lateinit var depthStateLabel: TextView
    private lateinit var btnModeToggle: TextView
    private lateinit var btnViewToggle: TextView
    private lateinit var btnShutter: TextView

    // Renderer
    private var depthARRenderer: DepthARRenderer? = null
    private var displayRotationManager: DisplayRotationManager? = null

    // State
    private var cameraPermissionGranted = false
    private var rawDepthSupported = false
    private var depthSourceMode = DepthSourceMode.AUTO
    private var viewMode = ViewMode.HEATMAP_ONLY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_depth_visualization)

        // Initialize UI elements
        glSurfaceView = findViewById(R.id.gl_surface_view)
        statusTextView = findViewById(R.id.status_text_view)
        depthStateLabel = findViewById(R.id.depth_state_label)
        btnModeToggle = findViewById(R.id.btn_mode_toggle)
        btnViewToggle = findViewById(R.id.btn_view_toggle)
        btnShutter = findViewById(R.id.btn_shutter)

        setupButtons()
        setupGLSurfaceView()
        checkArCoreAndRequestPermissions()
        refreshUiState()
    }

    private fun setupButtons() {
        btnModeToggle.setOnClickListener {
            if (!rawDepthSupported) {
                statusTextView.text = "Raw Depth not supported; using ARCore Depth."
                return@setOnClickListener
            }
            depthSourceMode = if (depthSourceMode == DepthSourceMode.RAW) DepthSourceMode.AUTO else DepthSourceMode.RAW
            arSession?.let { configureDepthMode(it) }
            pushRendererModes()
            refreshUiState()
        }

        btnViewToggle.setOnClickListener {
            viewMode = if (viewMode == ViewMode.HEATMAP_ONLY) ViewMode.OVERLAY else ViewMode.HEATMAP_ONLY
            pushRendererModes()
            refreshUiState()
        }

        btnShutter.setOnClickListener {
            Log.i(TAG, "Shutter pressed - TODO: implement capture/screenshot saving.")
        }
    }

    private fun setupGLSurfaceView() {
        glSurfaceView.setEGLContextClientVersion(2)

        depthARRenderer = DepthARRenderer()
        displayRotationManager = DisplayRotationManager(this)

        glSurfaceView.setRenderer(depthARRenderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

        // Callback for frame updates (to update UI)
        depthARRenderer?.onFrameUpdate = {
            runOnUiThread {
                val depthResolution = depthARRenderer?.getLatestDepthResolution()
                statusTextView.text = if (depthResolution != null) {
                    "Depth Available: YES\nResolution: ${depthResolution.first}x${depthResolution.second}"
                } else {
                    "Depth Available: Waiting...\n(Move device to initialize)"
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        displayRotationManager?.onResume()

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
                    pushRendererModes()
                } catch (e: Exception) {
                    Log.e(TAG, "ARCore Session error: ${e.message}")
                    showErrorDialog(
                        "ARCore Session",
                        "Failed to initialize ARCore: ${e.message}\n\nThis device may not support the required features."
                    )
                    return
                }
            } else {
                // Reconfigure on resume in case mode changed while paused
                arSession?.let { configureDepthMode(it) }
            }

            // Always resume the session before rendering
            arSession?.resume()
            glSurfaceView.onResume()
            refreshUiState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume ARCore session", e)
            showErrorDialog("ARCore Error", "Failed to start ARCore: ${e.message}")
        }
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
        displayRotationManager?.onPause()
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
     * Configure the ARCore session to use Depth or Raw Depth if supported.
     * Enables RAW_DEPTH_ONLY when "ToF" mode is active and supported, otherwise AUTOMATIC.
     */
    private fun configureDepthMode(session: Session) {
        val config = session.config
        rawDepthSupported = session.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY)
        val wantsRaw = depthSourceMode == DepthSourceMode.RAW && rawDepthSupported

        config.depthMode = if (wantsRaw) {
            Config.DepthMode.RAW_DEPTH_ONLY
        } else {
            Config.DepthMode.AUTOMATIC
        }
        session.configure(config)

        // Inform renderer of capabilities + current choice
        glSurfaceView.queueEvent {
            depthARRenderer?.setRawDepthSupported(rawDepthSupported)
            depthARRenderer?.setUseRawDepth(wantsRaw)
        }

        Log.i(TAG, "Depth mode configured. rawSupported=$rawDepthSupported useRaw=$wantsRaw")
    }

    private fun pushRendererModes() {
        val wantsRaw = depthSourceMode == DepthSourceMode.RAW && rawDepthSupported
        val heatmapOnly = viewMode == ViewMode.HEATMAP_ONLY
        glSurfaceView.queueEvent {
            depthARRenderer?.setRawDepthSupported(rawDepthSupported)
            depthARRenderer?.setUseRawDepth(wantsRaw)
            depthARRenderer?.setHeatmapOnlyView(heatmapOnly)
        }
    }

    private fun refreshUiState() {
        val depthText = when {
            rawDepthSupported && depthSourceMode == DepthSourceMode.RAW -> "Depth: ON (ToF / ARCore)"
            !rawDepthSupported -> "Depth: ON (ARCore)"
            else -> "Depth: ON (Depth API)"
        }
        depthStateLabel.text = depthText

        btnModeToggle.text = if (depthSourceMode == DepthSourceMode.RAW && rawDepthSupported) {
            "Mode: ToF"
        } else {
            if (rawDepthSupported) "Mode: Depth" else "Mode: Depth (only)"
        }

        btnViewToggle.text = if (viewMode == ViewMode.HEATMAP_ONLY) "Depth View" else "Overlay View"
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
