package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage04_05PerimeterLaneTest {
  @Test
  fun `revised lane candidates stay on their live photo sides`() {
    assertTrue(isStage04_05PerimeterLaneActiveOnSide("B05", PerimeterSide.LEFT))
    assertFalse(isStage04_05PerimeterLaneActiveOnSide("B05", PerimeterSide.RIGHT))
    assertFalse(isStage04_05PerimeterLaneActiveOnSide("B06", PerimeterSide.LEFT))
    assertTrue(isStage04_05PerimeterLaneActiveOnSide("B06", PerimeterSide.RIGHT))
    assertTrue(isStage04_05PerimeterLaneActiveOnSide("B02", PerimeterSide.LEFT))
    assertTrue(isStage04_05PerimeterLaneActiveOnSide("B02", PerimeterSide.RIGHT))
  }

  @Test
  fun `emerald lane stays outside the primary ice ribbon without exceeding its slender bound`() {
    for (photoWidth in listOf(320f, 918f, 1440f)) {
      val photo = PhotoFrameGeometry(
        leftPx = 40f,
        topPx = 20f,
        rightPx = 40f + photoWidth,
        bottomPx = 20f + photoWidth * 1.65f,
        cornerRadiusPx = photoWidth * 0.06f,
      )
      val geometry = PerimeterPathGeometry(photo)
      for (side in PerimeterSide.entries) {
        for (step in 0..100) {
          val progress = step / 100f
          val arcPx = geometry.totalHalfLengthPx * progress
          val l1Outer = PerimeterRibbonMeshBuilder.evaluateRibbonOffsetsPx(
            geometry, side, PerimeterRibbonLayer.L1_ICE_BLUE_BODY,
            progress, arcPx, PerimeterRibbonWidthProfile.TAB2_V22_SLENDER,
          ).second
          val l2 = PerimeterRibbonMeshBuilder.evaluateRibbonOffsetsPx(
            geometry, side, PerimeterRibbonLayer.L2_EMERALD_VEIL,
            progress, arcPx, PerimeterRibbonWidthProfile.TAB2_V22_SLENDER,
          )

          assertTrue("B05 overlaps B02 at width=$photoWidth side=$side progress=$progress", l2.first >= l1Outer + 0.74f)
          assertTrue("B05 exceeds its 0.8% width bound", l2.second - l2.first <= photoWidth * 0.0081f)
          assertTrue("B05 extends beyond the 1.7% outer envelope", l2.second <= 0.5f + photoWidth * 0.0171f)
        }
      }
    }
  }
}
