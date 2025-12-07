package com.example.arcordepth

import android.opengl.GLES20
import android.util.Log
import com.google.ar.core.Frame
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Renders the ARCore camera background using the external texture.
 * Draws a fullscreen quad with the camera feed.
 */
class BackgroundRenderer {
    companion object {
        private const val TAG = "BackgroundRenderer"
        private const val GL_TEXTURE_EXTERNAL_OES = 0x8D65
        
        // Vertex shader for fullscreen quad
        private const val VERTEX_SHADER = """
            attribute vec4 vPosition;
            attribute vec2 vTexCoord;
            varying vec2 texCoord;
            void main() {
              gl_Position = vPosition;
              texCoord = vTexCoord;
            }
        """
        
        // Fragment shader for external texture
        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES sTexture;
            varying vec2 texCoord;
            void main() {
              gl_FragColor = texture2D(sTexture, texCoord);
            }
        """
    }

    private var program: Int = 0
    private var textures = IntArray(1)
    val textureId: Int
        get() = textures[0]

    // Quad data
    private val quadVertices = floatArrayOf(
        -1f, -1f, 0f,  // bottom-left
        1f, -1f, 0f,   // bottom-right
        -1f, 1f, 0f,   // top-left
        1f, 1f, 0f     // top-right
    )

    // Base camera UVs (will be transformed by ARCore to handle rotation/aspect)
    private val quadTexCoords = floatArrayOf(
        0f, 1f,
        1f, 1f,
        0f, 0f,
        1f, 0f
    )
    private val quadTexCoordsBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(quadTexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadTexCoords)
                position(0)
            }
    private val transformedTexCoordsBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(quadTexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
    private val transformedTexCoords = FloatArray(quadTexCoords.size)

    private var vertexBufferId: Int = 0
    private var texCoordBufferId: Int = 0

    fun createOnGlThread(renderer: DepthARRenderer) {
        // Create shader program
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            throw RuntimeException("Failed to create background renderer program")
        }

        // Create texture
        GLES20.glGenTextures(1, textures, 0)
        GLES20.glBindTexture(GL_TEXTURE_EXTERNAL_OES, textures[0])
        GLES20.glTexParameteri(
            GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )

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

        val texCoordBuffers = IntArray(1)
        GLES20.glGenBuffers(1, texCoordBuffers, 0)
        texCoordBufferId = texCoordBuffers[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            quadTexCoords.size * 4,
            quadTexCoordsBuffer,
            GLES20.GL_DYNAMIC_DRAW
        )

        Log.i(TAG, "BackgroundRenderer initialized with texture=$textureId")
    }

    fun draw(frame: Frame) {
        // Use the background program
        GLES20.glUseProgram(program)

        // Transform camera UVs to match the current display rotation/aspect.
        quadTexCoordsBuffer.position(0)
        transformedTexCoordsBuffer.position(0)
        frame.transformDisplayUvCoords(quadTexCoordsBuffer, transformedTexCoordsBuffer)
        transformedTexCoordsBuffer.position(0)
        transformedTexCoordsBuffer.get(transformedTexCoords, 0, transformedTexCoords.size)
        transformedTexCoordsBuffer.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texCoordBufferId)
        GLES20.glBufferSubData(
            GLES20.GL_ARRAY_BUFFER,
            0,
            transformedTexCoords.size * 4,
            transformedTexCoordsBuffer
        )

        // Bind camera texture
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GL_TEXTURE_EXTERNAL_OES, textureId)
        val textureUniform = GLES20.glGetUniformLocation(program, "sTexture")
        GLES20.glUniform1i(textureUniform, 0)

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
    }

    fun getTransformedTexCoords(): FloatArray = transformedTexCoords

    fun shutdown() {
        if (textures[0] > 0) {
            GLES20.glDeleteTextures(1, textures, 0)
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
