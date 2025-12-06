package com.example.arcordepth

import android.graphics.Color

/**
 * Utility class for depth-related conversions and helpers.
 */
object DepthUtils {

    // Depth range constants (in meters)
    const val NEAR_PLANE_METERS = 0.3f  // 30 cm - minimum depth for visualization
    const val FAR_PLANE_METERS = 5.0f   // 5 m - maximum depth for visualization

    /**
     * Convert a 16-bit depth value (in millimeters from ARCore) to a grayscale ARGB color.
     *
     * @param depthMm Depth value in millimeters (as provided by ARCore 16-bit depth image).
     * @param nearMeters Near plane distance in meters (objects closer are whiter).
     * @param farMeters Far plane distance in meters (objects farther are darker).
     * @return ARGB color as a 32-bit integer (fully opaque, grayscale).
     */
    fun depthToGrayscaleColor(
        depthMm: Int,
        nearMeters: Float = NEAR_PLANE_METERS,
        farMeters: Float = FAR_PLANE_METERS
    ): Int {
        // Convert millimeters to meters
        val depthMeters = depthMm / 1000f

        // Normalize to [0, 1] range
        val normalized = ((depthMeters - nearMeters) / (farMeters - nearMeters))
            .coerceIn(0f, 1f)

        // Map: Near = white (1), Far = black (0)
        // We invert because closer objects should be brighter
        val intensity = 1f - normalized

        // Convert to 8-bit grayscale value
        val grayValue = (intensity * 255f).toInt().coerceIn(0, 255)

        // Return ARGB: fully opaque, R=G=B=gray
        return Color.argb(255, grayValue, grayValue, grayValue)
    }

    /**
     * Convert a normalized depth value [0, 1] to a grayscale ARGB color.
     *
     * @param normalized Normalized depth value in [0, 1]. 0 = far (black), 1 = near (white).
     * @return ARGB color as a 32-bit integer (fully opaque, grayscale).
     */
    fun normalizedDepthToGrayscaleColor(normalized: Float): Int {
        val clamped = normalized.coerceIn(0f, 1f)
        // Invert: closer = whiter
        val intensity = 1f - clamped
        val grayValue = (intensity * 255f).toInt()
        return Color.argb(255, grayValue, grayValue, grayValue)
    }

    /**
     * Apply a color map to a depth value for more sophisticated visualization.
     * This example implements a simple heat map: blue (far) -> green -> red (near).
     *
     * @param normalized Normalized depth value in [0, 1]. 0 = far, 1 = near.
     * @return ARGB color as a 32-bit integer.
     */
    fun depthToHeatmapColor(normalized: Float): Int {
        val clamped = normalized.coerceIn(0f, 1f)
        val r: Int
        val g: Int
        val b: Int

        when {
            clamped < 0.33f -> {
                // Blue to green (far range)
                val t = clamped / 0.33f
                r = 0
                g = (t * 255).toInt()
                b = (255 * (1 - t)).toInt()
            }

            clamped < 0.66f -> {
                // Green to red (middle range)
                val t = (clamped - 0.33f) / 0.33f
                r = (t * 255).toInt()
                g = (255 * (1 - t)).toInt()
                b = 0
            }

            else -> {
                // Red intensity (near range)
                val t = (clamped - 0.66f) / 0.34f
                r = 255
                g = 0
                b = (t * 128).toInt()
            }
        }

        return Color.argb(255, r, g, b)
    }

    /**
     * Create a legend/info text describing the depth visualization.
     */
    fun getDepthVisualizationInfo(isDepthSupported: Boolean): String {
        return if (isDepthSupported) {
            "Depth API: SUPPORTED\n" +
                    "Range: ${NEAR_PLANE_METERS}m - ${FAR_PLANE_METERS}m\n" +
                    "White = Near | Black = Far"
        } else {
            "Depth API: NOT SUPPORTED on this device"
        }
    }
}
