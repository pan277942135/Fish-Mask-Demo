package com.yujian.fishmasklab.integration.waterworld

import org.junit.Assert.assertEquals
import org.junit.Test

class WaterWorldRenderResolutionPolicyTest {
    @Test
    fun softwareGlesUsesAtLeastTwoTimesTheActualOrbViewport() {
        val decision = WaterWorldRenderResolutionPolicy.resolve(
            canonicalCanvasSize = 1254,
            orbViewportSidePx = 126,
            rendererClass = "SOFTWARE_GLES",
        )

        assertEquals(256, decision.size)
        assertEquals("SOFTWARE_GLES_2X_ORB_VIEWPORT", decision.policy)
    }

    @Test
    fun softwareGlesScalesWithViewportAndNeverExceedsCanonicalCanvas() {
        assertEquals(
            720,
            WaterWorldRenderResolutionPolicy.resolve(1254, 360, "SOFTWARE_GLES").size,
        )
        assertEquals(
            1254,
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
        assertEquals(100, WaterWorldRenderResolutionPolicy.resolve(100, 24, "SOFTWARE_GLES").size)
    }
}
