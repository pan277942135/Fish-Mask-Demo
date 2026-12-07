package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FishEnergyBranchTessellationTest {
  @Test
  fun visibleBranchProfileWidensWaterAndGoldWithoutChangingReceiptLayers() {
    assertEquals(0.013f, FishEnergyBranchRenderer.WATER_TRACE_HALF_WIDTH_PHOTO_SCALE, 0.000001f)
    assertEquals(0.96f, FishEnergyBranchRenderer.WATER_TRACE_OPACITY, 0.000001f)
    assertEquals(0.0026f, FishEnergyBranchRenderer.GOLD_TRACE_HALF_WIDTH_PHOTO_SCALE, 0.000001f)
    assertEquals(0.55f, FishEnergyBranchRenderer.BRANCH_SOURCE_ALPHA_FLOOR, 0.000001f)
    assertTrue(FishEnergyBranchRenderer.FRAGMENT_SHADER.contains("0.44 * body + 0.32 * crest"))
    assertTrue(FishEnergyBranchRenderer.FRAGMENT_SHADER.contains("vec3(0.78, 0.98, 1.0)"))
  }

  @Test
  fun curvedCenterlineGetsAdaptiveScreenSpaceSegmentsAndKeepsProgressEndpoints() {
    val straight = listOf(Vec2(0f, 0f), Vec2(40f, 0f), Vec2(80f, 0f), Vec2(120f, 0f))
    val curved = listOf(Vec2(0f, 0f), Vec2(0f, 120f), Vec2(120f, 120f), Vec2(120f, 0f))
    val straightParameters = FishEnergyBranchRenderer.adaptiveTValues(straight, 0.72f, 0.5f, 24f)
    val curvedParameters = FishEnergyBranchRenderer.adaptiveTValues(curved, 0.72f, 0.5f, 24f)

    assertEquals(0f, curvedParameters.first(), 0f)
    assertEquals(0.72f, curvedParameters.last(), 0.0001f)
    assertTrue(curvedParameters.zipWithNext().all { (first, second) -> second > first })
    assertTrue(curvedParameters.size > straightParameters.size)
    assertTrue(curvedParameters.size - 1 <= FishEnergyBranchRenderer.MAX_ADAPTIVE_SEGMENTS + 2)
  }

  @Test
  fun adaptiveSubdivisionRejectsInvalidInputsAndNeverExceedsTheConfiguredCap() {
    val curve = listOf(Vec2(0f, 0f), Vec2(300f, 800f), Vec2(-300f, -800f), Vec2(0f, 0f))

    assertTrue(FishEnergyBranchRenderer.adaptiveTValues(curve, Float.NaN, 0.1f, 1f).isEmpty())
    assertTrue(FishEnergyBranchRenderer.adaptiveTValues(curve, 0.8f, 0f, 1f).isEmpty())
    val values = FishEnergyBranchRenderer.adaptiveTValues(curve, 1f, 0.01f, 1f)
    assertTrue(values.size - 1 <= FishEnergyBranchRenderer.MAX_ADAPTIVE_SEGMENTS + 2)
  }
}
