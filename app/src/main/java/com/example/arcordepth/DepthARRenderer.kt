package com.example.arcordepth

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import com.google.ar.core.Frame
import com.google.ar.core.Session
import com.google.ar.core.exceptions.NotYetAvailableException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Renderer for ARCore camera background and rainbow heatmap depth visualization.
 * Handles camera feed, heatmap overlay, optional raw depth, and PiP rendering.
 */
class DepthARRenderer : GLSurfaceView.Renderer {
    companion object {
        private const val TAG = "DepthARRenderer"
        private const val PIP_FRACTION = 0.27f
        private const val PIP_MARGIN_FRACTION = 0.03f
    }

    private var session: Session? = null
    private var backgroundRenderer: BackgroundRenderer? = null
    private var depthRenderer: DepthRenderer? = null
    private var displayRotationManager: DisplayRotationManager? = null
    @Volatile private var rawDepthSupported: Boolean = false
    @Volatile private var useRawDepth: Boolean = false
    @Volatile private var heatmapOnlyView: Boolean = true

    // Screen dimensions
    private var screenWidth = 1
    private var screenHeight = 1
    @Volatile private var lastDepthWidth = 0
    @Volatile private var lastDepthHeight = 0

    // Callback for depth frame updates
    var onFrameUpdate: ((Frame) -> Unit)? = null

    fun setSession(session: Session) {
        this.session = session
    }

    fun setDisplayRotationManager(manager: DisplayRotationManager) {
        this.displayRotationManager = manager
    }

    fun setRawDepthSupported(supported: Boolean) {
        rawDepthSupported = supported
    }

    fun setUseRawDepth(enabled: Boolean) {
        useRawDepth = enabled
    }

    fun setHeatmapOnlyView(enabled: Boolean) {
        heatmapOnlyView = enabled
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        Log.i(TAG, "onSurfaceCreated")
        
        // Set clear color to black
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        
        // Initialize renderers
        try {
            backgroundRenderer = BackgroundRenderer()
            backgroundRenderer?.createOnGlThread(this)
            
            depthRenderer = DepthRenderer()
            depthRenderer?.createOnGlThread(this)
            
            Log.i(TAG, "Renderers initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize renderers: ${e.message}", e)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        Log.i(TAG, "onSurfaceChanged: ${width}x${height}")
        screenWidth = width
        screenHeight = height
        
        GLES20.glViewport(0, 0, width, height)
        displayRotationManager?.onSurfaceChanged(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Clear the screen to black
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        
        val session = session ?: return
        val bgRenderer = backgroundRenderer ?: return
        val depthRend = depthRenderer ?: return
        
        try {
            // Update display rotation if needed
            displayRotationManager?.updateSessionIfNeeded(session)
            
            // Set camera texture before updating session
            session.setCameraTextureName(bgRenderer.textureId)
            
            // Get current frame
            val frame = session.update()
            
            // Decide current modes
            val useRaw = useRawDepth && rawDepthSupported
            val overlayAlpha = if (heatmapOnlyView) 1f else 0.75f

            // Draw main view: either camera+overlay or heatmap-only.
            if (!heatmapOnlyView) {
                bgRenderer.draw(frame)
            }
            val currentTransformedUvs = bgRenderer.getTransformedTexCoords()

            // Try to acquire and visualize depth (raw if enabled/supported)
            try {
                val depthImage = try {
                    if (useRaw) frame.acquireRawDepthImage16Bits() else frame.acquireDepthImage16Bits()
                } catch (e: NotYetAvailableException) {
                    null
                }

                val confidenceImage = if (useRaw) {
                    try {
                        frame.acquireRawDepthConfidenceImage()
                    } catch (e: Exception) {
                        null
                    }
                } else null

                depthImage?.use { image ->
                    if (image.width > 0 && image.height > 0) {
                        Log.d(TAG, "Depth image acquired: ${image.width}x${image.height} raw=$useRaw")
                        lastDepthWidth = image.width
                        lastDepthHeight = image.height
                        depthRend.setOverlayAlpha(overlayAlpha)
                        depthRend.updateDepthTexture(image, confidenceImage, nearMeters = 0.3f, midMeters = 1.5f, farMeters = 4.0f)
                        depthRend.draw(currentTransformedUvs, alphaOverride = overlayAlpha)
                    }
                    confidenceImage?.close()
                } ?: run {
                    lastDepthWidth = 0
                    lastDepthHeight = 0
                }
            } catch (e: Exception) {
                // Depth not available yet; continue without it
                Log.v(TAG, "Depth not available: ${e.message}")
                lastDepthWidth = 0
                lastDepthHeight = 0
            }

            // Draw PiP overlay after main view
            drawPip(frame, currentTransformedUvs, overlayAlpha)
            
            // Notify caller about frame update (for UI updates)
            onFrameUpdate?.invoke(frame)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error in onDrawFrame: ${e.message}", e)
        }
    }

    fun shutdown() {
        backgroundRenderer?.shutdown()
        depthRenderer?.shutdown()
    }

    fun getLatestDepthResolution(): Pair<Int, Int>? =
        if (lastDepthWidth > 0 && lastDepthHeight > 0) Pair(lastDepthWidth, lastDepthHeight) else null

    /**
     * Renders a small picture-in-picture preview in the top-right corner.
     * - If the main view is heatmap-only, PiP shows the camera.
     * - Otherwise PiP shows the heatmap at full opacity.
     */
    private fun drawPip(frame: Frame, transformedUvs: FloatArray, mainOverlayAlpha: Float) {
        val bgRenderer = backgroundRenderer ?: return
        val depthRend = depthRenderer ?: return

        val pipWidth = (screenWidth * PIP_FRACTION).toInt().coerceAtLeast(1)
        val pipHeight = (pipWidth * (screenHeight.toFloat() / screenWidth.toFloat())).toInt().coerceAtLeast(1)
        val marginX = (screenWidth * PIP_MARGIN_FRACTION).toInt()
        val marginY = (screenHeight * PIP_MARGIN_FRACTION).toInt()

        val viewportX = screenWidth - pipWidth - marginX
        val viewportY = screenHeight - pipHeight - marginY

        // Draw pip
        GLES20.glViewport(viewportX, viewportY, pipWidth, pipHeight)
        if (heatmapOnlyView) {
            // Main is depth, so show camera in PiP
            bgRenderer.draw(frame)
        } else {
            if (lastDepthWidth == 0 || lastDepthHeight == 0) {
                GLES20.glViewport(0, 0, screenWidth, screenHeight)
                return
            }
            // Main is camera+overlay, show pure heatmap in PiP
            depthRend.draw(transformedUvs, alphaOverride = 1f)
        }

        // Restore full viewport
        GLES20.glViewport(0, 0, screenWidth, screenHeight)
    }
}
