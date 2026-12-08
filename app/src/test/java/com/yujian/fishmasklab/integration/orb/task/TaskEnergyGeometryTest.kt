package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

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

  /**
   * P0-3 regression: released energy must START at the Orb top pole and sweep OUTWARD
   * toward the shell side as progress grows. The prior `1f - s` formula contracted from
   * the side back to the top (the frozen 03 reference shows the opposite fan-out).
   */
  @Test
  fun orbSurfaceReleaseSweepsOutwardFromTopPoleAsProgressGrows() {
    val photo = PhotoFrameGeometry(40f, 100f, 360f, 400f, 18f)
    val viewport = Tab2OrbViewportRect(
      leftPx = 188, bottomPx = 376, sidePx = 24,
      surfaceWidthPx = 400, surfaceHeightPx = 800,
      layoutDegraded = true,
    )
    val transform = OrbViewportLayoutAllocator.transformFor(viewport)
    val layout = TaskSceneLayoutSnapshot(
      surfaceWidthPx = 400, surfaceHeightPx = 800,
      photoFrame = photo, orbTransform = transform,
      isFromLiveComposeLayout = true, orbViewport = viewport,
      layoutDegraded = true, layoutRevision = 1L,
    )
    val center = transform.orbCenterPx
    val atStart = TaskEnergyGeometry.orbSurfacePointPx(layout, 0f, 1f)
    val atMid = TaskEnergyGeometry.orbSurfacePointPx(layout, 0.5f, 1f)
    val atEnd = TaskEnergyGeometry.orbSurfacePointPx(layout, 1f, 1f)

    // Outward sweep: drift from the vertical release axis (orb center x) grows
    // monotonically with progress because lateral = sin(angle) and angle = 8° -> 54°.
    // The prior `1f - s` formula produced the exact reverse (54° -> 8°).
    val startDrift = abs(atStart.x - center.x)
    val midDrift = abs(atMid.x - center.x)
    val endDrift = abs(atEnd.x - center.x)
    assertTrue(startDrift < midDrift)
    assertTrue(midDrift < endDrift)
    // The pole release (s=0) sits higher on screen than the detaching edge (s=1):
    // -cos(angle) shrinks in magnitude as the angle opens outward.
    assertTrue(atStart.y < atEnd.y)
  }
}
