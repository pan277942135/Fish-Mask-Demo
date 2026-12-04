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
}
