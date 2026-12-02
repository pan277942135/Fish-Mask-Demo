package com.yujian.fishmasklab.integration.waterworld

import org.junit.Assert.assertEquals
import org.junit.Test

class WaterWorldRenderResolutionPolicyTest {
    @Test
    fun softwareGlesAddsSmallSupersamplingHeadroomToTheActualOrbViewport() {
        val decision = WaterWorldRenderResolutionPolicy.resolve(
            canonicalCanvasSize = 1254,
            orbViewportSidePx = 126,
            rendererClass = "SOFTWARE_GLES",
        )

        assertEquals(160, decision.size)
        assertEquals("SOFTWARE_GLES_1_25X_ORB_VIEWPORT", decision.policy)
    }

    @Test
    fun softwareGlesScalesWithViewportAndNeverExceedsCanonicalCanvas() {
        assertEquals(
            456,
            WaterWorldRenderResolutionPolicy.resolve(1254, 360, "SOFTWARE_GLES").size,
        )
        assertEquals(
            1128,
            WaterWorldRenderResolutionPolicy.resolve(1254, 900, "SOFTWARE_GLES").size,
        )
    }

    @Test
    fun hardwareAndUnknownViewportKeepCanonicalResolution() {
        assertEquals(
            WaterWorldRenderResolutionPolicy.Decision(1254, "CANONICAL_FULL_RESOLUTION"),
            WaterWorldRenderResolutionPolicy.resolve(1254, 126, "HARDWARE_GPU_VERIFIED"),
        )
        assertEquals(
            WaterWorldRenderResolutionPolicy.Decision(1254, "CANONICAL_FULL_RESOLUTION"),
            WaterWorldRenderResolutionPolicy.resolve(1254, 0, "SOFTWARE_GLES"),
        )
    }

    @Test
    fun smallCanonicalCanvasRemainsValid() {
        assertEquals(64, WaterWorldRenderResolutionPolicy.resolve(100, 24, "SOFTWARE_GLES").size)
    }
}
