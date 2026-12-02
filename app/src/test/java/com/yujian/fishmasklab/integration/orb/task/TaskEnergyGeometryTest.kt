package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskEnergyGeometryTest {

  @Test
  fun mainEnergyStreamUsesTheExactOrbAndPhotoBoundaryAnchorsEvenWithAShortGap() {
    val photo = PhotoFrameGeometry(40f, 100f, 360f, 400f, 18f)
    val viewport = Tab2OrbViewportRect(
      leftPx = 188,
      bottomPx = 376,
      sidePx = 24,
      surfaceWidthPx = 400,
      surfaceHeightPx = 800,
      layoutDegraded = true,
    )
    val layout = TaskSceneLayoutSnapshot(
      surfaceWidthPx = 400,
      surfaceHeightPx = 800,
      photoFrame = photo,
      orbTransform = OrbViewportLayoutAllocator.transformFor(viewport),
      isFromLiveComposeLayout = true,
      orbViewport = viewport,
      layoutDegraded = true,
      layoutRevision = 1L,
    )
    val main = TaskEnergyGeometry.buildDefaultStreams().first()

    val start = TaskEnergyGeometry.evaluateCenterlinePx(main, layout, 0f)
    val end = TaskEnergyGeometry.evaluateCenterlinePx(main, layout, 1f)

    assertEquals(layout.orbAnchorTopPx.x, start.x, 0.001f)
    assertEquals(layout.orbAnchorTopPx.y, start.y, 0.001f)
    assertEquals(layout.photoBottomCenterPx.x, end.x, 0.001f)
    assertEquals(layout.photoBottomCenterPx.y, end.y, 0.001f)
  }
}
