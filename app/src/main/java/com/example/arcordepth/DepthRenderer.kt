package com.example.arcordepth

import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Renders a rainbow heatmap depth visualization over the camera feed.
 * Near = red/orange, Mid = yellow/green/cyan, Far = blue.
 */
class DepthRenderer {
    companion object {
        private const val TAG = "DepthRenderer"
        
        // Vertex shader - fullscreen quad
        private const val VERTEX_SHADER = """
            attribute vec4 vPosition;
            attribute vec2 vTexCoord;
            varying vec2 texCoord;
            void main() {
              gl_Position = vPosition;
              texCoord = vTexCoord;
            }
        """
        
        // Fragment shader - render depth heatmap texture
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D depthTexture;
            uniform float uAlpha;
            varying vec2 texCoord;
            void main() {
              vec4 depthColor = texture2D(depthTexture, texCoord);
              // Use texture alpha per pixel; modulate by global uAlpha for overall strength.
              gl_FragColor = vec4(depthColor.rgb, depthColor.a * uAlpha);
            }
        """
        
        // Depth range for visualization (in meters)
        private const val NEAR_METERS = 0.3f
        private const val MID_METERS = 1.5f
        private const val FAR_METERS = 4.0f
        private const val OVERLAY_ALPHA = 0.8f // Global opacity multiplier for the heatmap
    }

    private var program: Int = 0
    private var depthTextureId: Int = 0
    private var depthBitmap: Bitmap? = null
    private var depthBuffer: IntArray? = null

    // Quad data
    private val quadVertices = floatArrayOf(
        -1f, -1f, 0f,
        1f, -1f, 0f,
        -1f, 1f, 0f,
        1f, 1f, 0f
    )
    private val quadTexCoords = floatArrayOf(
        0f, 1f,
        1f, 1f,
        0f, 0f,
        1f, 0f
    )
    private val texCoordBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(quadTexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
    
    private var vertexBufferId: Int = 0
    private var texCoordBufferId: Int = 0
    
    private var overlayAlpha = OVERLAY_ALPHA  // Global blend factor; per-pixel alpha comes from the texture.
    private var alphaUniformLocation: Int = -1

    fun createOnGlThread(renderer: DepthARRenderer) {
        // Create shader program
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            throw RuntimeException("Failed to create depth renderer program")
        }

        // Create texture for depth visualization
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        depthTextureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        // Create vertex buffer (fullscreen quad)
        val vertexBuffer = ByteBuffer.allocateDirect(quadVertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        vertexBuffer.put(quadVertices)
        vertexBuffer.position(0)

        val vertexBuffers = IntArray(1)
        GLES20.glGenBuffers(1, vertexBuffers, 0)
        vertexBufferId = vertexBuffers[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quadVertices.size * 4, vertexBuffer, GLES20.GL_STATIC_DRAW)

        // Create texture coordinate buffer
        texCoordBuffer.put(quadTexCoords)
        texCoordBuffer.position(0)

        val texCoordBuffers = IntArray(1)
        GLES20.glGenBuffers(1, texCoordBuffers, 0)
        texCoordBufferId = texCoordBuffers[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quadTexCoords.size * 4, texCoordBuffer, GLES20.GL_DYNAMIC_DRAW)

        alphaUniformLocation = GLES20.glGetUniformLocation(program, "uAlpha")

        Log.i(TAG, "DepthRenderer initialized")
    }

    /**
     * Update the depth texture from a raw 16-bit depth image.
     * Converts depth values to grayscale: Near (white) to Far (black).
     */
    fun updateDepthTexture(
        depthImage: Image,
        confidenceImage: Image?,
        nearMeters: Float = NEAR_METERS,
        midMeters: Float = MID_METERS,
        farMeters: Float = FAR_METERS
    ) {
        val width = depthImage.width
        val height = depthImage.height

        // Create or reuse bitmap
        if (depthBitmap == null || depthBitmap!!.width != width || depthBitmap!!.height != height) {
            depthBitmap?.recycle()
            depthBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            depthBuffer = IntArray(width * height)
            Log.i(TAG, "Depth texture created: ${width}x${height}")
        }

        val plane = depthImage.planes[0]
        val buffer = plane.buffer.order(ByteOrder.LITTLE_ENDIAN)
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val confidencePlane = confidenceImage?.planes?.getOrNull(0)
        val confidenceBuffer = confidencePlane?.buffer?.order(ByteOrder.nativeOrder())
        val confidenceRowStride = confidencePlane?.rowStride ?: 0
        val confidencePixelStride = confidencePlane?.pixelStride ?: 0

        val depthBuf = depthBuffer!!

        // Read depth, convert to meters, and map to heatmap color per pixel.
        var bufferIndex = 0
        for (y in 0 until height) {
            var rowOffset = y * rowStride
            for (x in 0 until width) {
                // Read 16-bit little-endian depth value (millimeters)
                val depthMm = buffer.getShort(rowOffset).toInt() and 0xFFFF
                val depthMeters = depthMm / 1000f

                // If depth is invalid/zero, make pixel transparent.
                if (depthMeters <= 0f) {
                    depthBuf[bufferIndex] = 0 // alpha = 0
                    bufferIndex++
                    rowOffset += pixelStride
                    continue
                }

                // Skip low-confidence raw depth pixels (confidence==0 means unreliable).
                if (confidenceBuffer != null) {
                    val conf = confidenceBuffer.get(confidenceRowStride * y + confidencePixelStride * x).toInt() and 0xFF
                    if (conf == 0) {
                        depthBuf[bufferIndex] = 0
                        bufferIndex++
                        rowOffset += pixelStride
                        continue
                    }
                }

                // Normalize to [0,1] within configured range.
                val normalized = ((depthMeters - nearMeters) / (farMeters - nearMeters)).coerceIn(0f, 1f)

                // Rainbow key colors: red/orange -> yellow -> green -> cyan -> blue.
                val keyColors = arrayOf(
                    floatArrayOf(1f, 0.16f, 0f),   // deep orange-red
                    floatArrayOf(1f, 1f, 0f),      // yellow
                    floatArrayOf(0f, 1f, 0f),      // green
                    floatArrayOf(0f, 1f, 1f),      // cyan
                    floatArrayOf(0f, 0f, 1f)       // blue
                )

                val segment = normalized * (keyColors.size - 1)
                val idx = segment.toInt().coerceIn(0, keyColors.size - 2)
                val t = segment - idx
                val c0 = keyColors[idx]
                val c1 = keyColors[idx + 1]

                val r = ((c0[0] + (c1[0] - c0[0]) * t) * 255f).toInt()
                val g = ((c0[1] + (c1[1] - c0[1]) * t) * 255f).toInt()
                val b = ((c0[2] + (c1[2] - c0[2]) * t) * 255f).toInt()

                val alpha = 220 // per-pixel alpha; modulated by uAlpha in shader.
                depthBuf[bufferIndex] = Color.argb(
                    alpha,
                    r.coerceIn(0, 255),
                    g.coerceIn(0, 255),
                    b.coerceIn(0, 255)
                )
                bufferIndex++
                rowOffset += pixelStride
            }
        }

        // Copy buffer data to bitmap
        depthBitmap?.let {
            it.setPixels(depthBuf, 0, width, 0, 0, width, height)
            
            // Upload bitmap to texture
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, it, 0)
            Log.d(TAG, "Depth texture updated: ${width}x${height}")
        }
    }

    /**
     * Draw the depth overlay on top of the camera feed.
     */
    fun setOverlayAlpha(alpha: Float) {
        overlayAlpha = alpha
    }

    fun draw(transformedTexCoords: FloatArray?, alphaOverride: Float? = null) {
        // Update UVs so the depth overlay matches the rotated/scaled camera background.
        transformedTexCoords?.let { coords ->
            if (coords.size == quadTexCoords.size) {
                texCoordBuffer.put(coords)
                texCoordBuffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
                GLES20.glBufferSubData(
                    GLES20.GL_ARRAY_BUFFER,
                    0,
                    coords.size * 4,
                    texCoordBuffer
                )
            }
        }

        // Configure blending for semi-transparent depth overlay
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        
        GLES20.glUseProgram(program)

        // Bind depth texture
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
        val textureUniform = GLES20.glGetUniformLocation(program, "depthTexture")
        GLES20.glUniform1i(textureUniform, 1)
        if (alphaUniformLocation >= 0) {
            GLES20.glUniform1f(alphaUniformLocation, alphaOverride ?: overlayAlpha)
        }

        // Enable vertex attributes
        val positionHandle = GLES20.glGetAttribLocation(program, "vPosition")
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBufferId)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, 0)

        val texCoordHandle = GLES20.glGetAttribLocation(program, "vTexCoord")
        GLES20.glEnableVertexAttribArray(texCoordHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 8, 0)

        // Draw fullscreen quad
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        // Disable vertex attributes
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
        
        // Keep blending enabled for subsequent renders
    }

    fun shutdown() {
        depthBitmap?.recycle()
        depthBitmap = null
        depthBuffer = null
        
        if (depthTextureId > 0) {
            GLES20.glDeleteTextures(1, intArrayOf(depthTextureId), 0)
        }
        if (vertexBufferId > 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vertexBufferId), 0)
        }
        if (texCoordBufferId > 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(texCoordBufferId), 0)
        }
        if (program > 0) {
            GLES20.glDeleteProgram(program)
        }
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)

        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Could not link program: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Could not compile shader $type: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }

        return shader
    }
}
