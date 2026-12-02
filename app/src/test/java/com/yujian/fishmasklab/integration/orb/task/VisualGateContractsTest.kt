package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualGateContractsTest {
  @Test
  fun `foreground clock excludes pause and long frame gaps`() {
    val clock = ForegroundGateClock(maxCountedFrameGapNs = 150_000_000L)

    assertEquals(0L, clock.advance(1_000_000_000L, paused = false))
    assertEquals(50_000_000L, clock.advance(1_050_000_000L, paused = false))
    assertEquals(50_000_000L, clock.advance(6_050_000_000L, paused = true))
    assertEquals(50_000_000L, clock.advance(6_100_000_000L, paused = true))
    assertEquals(100_000_000L, clock.advance(6_150_000_000L, paused = false))
    assertEquals(100_000_000L, clock.advance(6_400_000_000L, paused = false))
  }

  @Test
  fun `only current real contour may use a failed visual path fallback`() {
    val failedBranch = status("FishEnergyBranch" to VisualModuleState.FAILED)
    assertTrue(VisualRuntimeFallbackPolicy.requiresContourFallback(true, failedBranch))
    assertFalse(VisualRuntimeFallbackPolicy.requiresContourFallback(false, failedBranch))
    assertFalse(VisualRuntimeFallbackPolicy.requiresContourFallback(true, status("WaterWorld" to VisualModuleState.FAILED)))
    assertTrue(VisualRuntimeFallbackPolicy.requiresContourFallback(true, status("Perimeter" to VisualModuleState.FAILED)))
    assertTrue(VisualRuntimeFallbackPolicy.requiresContourFallback(true, status("TaskEnergy" to VisualModuleState.CONTEXT_LOST)))
  }

  @Test
  fun `photo or host failure restores Compose photo ownership`() {
    assertTrue(VisualRuntimeFallbackPolicy.requiresComposePhoto(status("PhotoDisplay" to VisualModuleState.FAILED)))
    assertTrue(VisualRuntimeFallbackPolicy.requiresComposePhoto(status("GLHost" to VisualModuleState.CONTEXT_LOST)))
    assertFalse(VisualRuntimeFallbackPolicy.requiresComposePhoto(status("FishEnergyBranch" to VisualModuleState.FAILED)))
  }

  private fun status(vararg modules: Pair<String, VisualModuleState>): Tab2WaterWorldRuntimeStatus =
    Tab2WaterWorldRuntimeStatus(
      moduleStatuses = modules.associate { (name, state) -> name to VisualModuleStatus(state = state) },
    )
}
