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
 * Renderer for ARCore camera background and depth visualization overlay.
 * Handles all OpenGL rendering including camera feed and grayscale depth overlay.
 */
class DepthARRenderer : GLSurfaceView.Renderer {
    companion object {
        private const val TAG = "DepthARRenderer"
    }

    private var session: Session? = null
    private var backgroundRenderer: BackgroundRenderer? = null
    private var depthRenderer: DepthRenderer? = null
    private var displayRotationManager: DisplayRotationManager? = null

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
            
            // Draw camera background
            bgRenderer.draw(frame)
            val currentTransformedUvs = bgRenderer.getTransformedTexCoords()
            
            // Try to acquire and visualize depth
            try {
                val depthImage = try {
                    frame.acquireDepthImage16Bits()
                } catch (e: NotYetAvailableException) {
                    null
                }

                depthImage?.use { image ->
                    if (image.width > 0 && image.height > 0) {
                        Log.d(TAG, "Depth image acquired: ${image.width}x${image.height}")
                        lastDepthWidth = image.width
                        lastDepthHeight = image.height
                        depthRend.updateDepthTexture(image)
                        depthRend.draw(currentTransformedUvs)
                    }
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
}
