package com.yujian.fishmasklab.integration.waterworld

/** Chooses a physical render-target size without changing canonical WaterWorld scene coordinates. */
internal object WaterWorldRenderResolutionPolicy {
    data class Decision(val size: Int, val policy: String)

    fun resolve(canonicalCanvasSize: Int, orbViewportSidePx: Int, rendererClass: String): Decision {
        require(canonicalCanvasSize > 0) { "Invalid logical canvas size: $canonicalCanvasSize" }
        if (rendererClass != "SOFTWARE_GLES" || orbViewportSidePx <= 0) {
            return Decision(canonicalCanvasSize, "CANONICAL_FULL_RESOLUTION")
        }

        val minimumUsefulSize = minOf(256, canonicalCanvasSize)
        val size = (orbViewportSidePx.toLong() * SOFTWARE_OVERSAMPLE_FACTOR)
            .coerceIn(minimumUsefulSize.toLong(), canonicalCanvasSize.toLong())
            .toInt()
        return Decision(size, "SOFTWARE_GLES_2X_ORB_VIEWPORT")
    }

    private const val SOFTWARE_OVERSAMPLE_FACTOR = 2L
}
