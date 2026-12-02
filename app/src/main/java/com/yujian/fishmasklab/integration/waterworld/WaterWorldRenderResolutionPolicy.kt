package com.yujian.fishmasklab.integration.waterworld

/** Chooses a physical render-target size without changing canonical WaterWorld scene coordinates. */
internal object WaterWorldRenderResolutionPolicy {
    data class Decision(val size: Int, val policy: String)

    fun resolve(canonicalCanvasSize: Int, orbViewportSidePx: Int, rendererClass: String): Decision {
        require(canonicalCanvasSize > 0) { "Invalid logical canvas size: $canonicalCanvasSize" }
        if (rendererClass != "SOFTWARE_GLES" || orbViewportSidePx <= 0) {
            return Decision(canonicalCanvasSize, "CANONICAL_FULL_RESOLUTION")
        }

        val minimumUsefulSize = minOf(64, canonicalCanvasSize)
        val scaledSize = (orbViewportSidePx.toLong() * SOFTWARE_OVERSAMPLE_NUMERATOR +
            SOFTWARE_OVERSAMPLE_DENOMINATOR - 1L) / SOFTWARE_OVERSAMPLE_DENOMINATOR
        val alignedSize = ((scaledSize + RASTER_ALIGNMENT_PX - 1L) / RASTER_ALIGNMENT_PX) * RASTER_ALIGNMENT_PX
        val size = alignedSize
            .coerceIn(minimumUsefulSize.toLong(), canonicalCanvasSize.toLong())
            .toInt()
        return Decision(size, "SOFTWARE_GLES_1_25X_ORB_VIEWPORT")
    }

    private const val SOFTWARE_OVERSAMPLE_NUMERATOR = 5L
    private const val SOFTWARE_OVERSAMPLE_DENOMINATOR = 4L
    private const val RASTER_ALIGNMENT_PX = 8L
}
