package com.example.arcordepth

import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Renders grayscale depth visualization overlay on top of camera feed.
 * White = near objects (0.3m), Black = far objects (5m)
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
        
        // Fragment shader - render depth grayscale texture
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D depthTexture;
            varying vec2 texCoord;
            void main() {
              vec4 depthColor = texture2D(depthTexture, texCoord);
              // Output grayscale depth with full opacity (blending handled by GL state)
              gl_FragColor = depthColor;
            }
        """
        
        // Depth range for visualization (in meters)
        private const val NEAR_METERS = 0.3f
        private const val FAR_METERS = 5.0f
    }

    private var program: Int = 0
    private var depthTextureId: Int = 0
    private var depthBitmap: Bitmap? = null
    private var depthBuffer: IntArray? = null
    
    private var vertexBufferId: Int = 0
    private var texCoordBufferId: Int = 0
    
    private var overlayAlpha = 0.8f  // 80% opacity for depth overlay visibility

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
        val vertices = floatArrayOf(
            -1f, -1f, 0f,
            1f, -1f, 0f,
            -1f, 1f, 0f,
            1f, 1f, 0f
        )
        val vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        vertexBuffer.put(vertices)
        vertexBuffer.position(0)

        val vertexBuffers = IntArray(1)
        GLES20.glGenBuffers(1, vertexBuffers, 0)
        vertexBufferId = vertexBuffers[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, vertexBuffer, GLES20.GL_STATIC_DRAW)

        // Create texture coordinate buffer
        val texCoords = floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
        val texCoordBuffer = ByteBuffer.allocateDirect(texCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        texCoordBuffer.put(texCoords)
        texCoordBuffer.position(0)

        val texCoordBuffers = IntArray(1)
        GLES20.glGenBuffers(1, texCoordBuffers, 0)
        texCoordBufferId = texCoordBuffers[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, texCoords.size * 4, texCoordBuffer, GLES20.GL_STATIC_DRAW)

        Log.i(TAG, "DepthRenderer initialized")
    }

    /**
     * Update the depth texture from a raw 16-bit depth image.
     * Converts depth values to grayscale: Near (white) to Far (black).
     */
    fun updateDepthTexture(depthImage: Image) {
        val width = depthImage.width
        val height = depthImage.height

        // Create or reuse bitmap
        if (depthBitmap == null || depthBitmap!!.width != width || depthBitmap!!.height != height) {
            depthBitmap?.recycle()
            depthBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            depthBuffer = IntArray(width * height)
            Log.i(TAG, "Depth texture created: ${width}x${height}")
        }

        val buffer = depthImage.planes[0].buffer
        buffer.rewind()

        val depthBuf = depthBuffer!!

        // Read and convert 16-bit depth data to grayscale ARGB
        var bufferIndex = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                // Read 16-bit little-endian depth value (in millimeters)
                val byte1 = buffer.get().toInt() and 0xFF
                val byte2 = buffer.get().toInt() and 0xFF
                val depthMm = byte1 or (byte2 shl 8)
                val depthMeters = depthMm / 1000f

                // Normalize depth to [0, 1] range based on min/max
                val normalized = ((depthMeters - NEAR_METERS) / (FAR_METERS - NEAR_METERS))
                    .coerceIn(0f, 1f)

                // Map to grayscale: Near (white/255) -> Far (black/0)
                val intensity = (1f - normalized)
                val gray = (intensity * 255f).toInt().coerceIn(0, 255)

                // Create ARGB color
                depthBuf[bufferIndex] = Color.argb(255, gray, gray, gray)
                bufferIndex++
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
    fun draw() {
        // Configure blending for semi-transparent depth overlay
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        
        GLES20.glUseProgram(program)

        // Bind depth texture
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
        val textureUniform = GLES20.glGetUniformLocation(program, "depthTexture")
        GLES20.glUniform1i(textureUniform, 1)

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
