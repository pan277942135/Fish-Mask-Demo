package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbViewportLayoutTest {

  @Test
  fun glesViewportAndEnergyTransformShareTheSamePhysicalBounds() {
    val photo = photoFrame(width = 1080, top = 120f, bottom = 1040f)
    val allocation = OrbViewportLayoutAllocator.compute(photo, 1080, 2400)
    val rect = allocation.viewport

    assertFalse(allocation.layoutDegraded)
    assertTrue(allocation.visuallySatisfiable)
    assertTrue(rect.leftPx >= 0)
    assertTrue(rect.leftPx + rect.sidePx <= rect.surfaceWidthPx)
    assertTrue(rect.topPxFromTopOrigin >= photo.bottomPx)
    assertTrue(rect.bottomPxFromTopOrigin <= rect.surfaceHeightPx)
    assertEquals(rect.leftPx + rect.sidePx * 0.5f, allocation.transform.orbCenterPx.x, 0.01f)
    assertEquals(rect.topPxFromTopOrigin + rect.sidePx * 0.5f, allocation.transform.orbCenterPx.y, 0.01f)
    assertEquals(
      rect.sidePx * OrbViewportLayoutAllocator.WATERWORLD_SPHERE_DIAMETER_RATIO,
      allocation.transform.orbDiameterPx,
      0.01f,
    )
    assertEquals(rect, Tab2OrbViewportRect.compute(1080, 2400, photo))
    assertEquals(allocation.transform, OrbViewportTransform.forPhotoAndSurface(photo, 1080, 2400))
  }

  @Test
  fun impossiblePhotoSafeAreaReturnsExplicitUnsatisfiableLayout() {
    val photo = photoFrame(width = 2400, top = 80f, bottom = 1060f)
    val allocation = OrbViewportLayoutAllocator.compute(
      photoFrame = photo,
      surfaceWidthPx = 2400,
      surfaceHeightPx = 1080,
      bottomSafeInsetPx = 80f,
    )
    val rect = allocation.viewport

    assertTrue(allocation.layoutDegraded)
    assertFalse(allocation.visuallySatisfiable)
    assertTrue(rect.sidePx < allocation.minimumRequiredSidePx)
    assertTrue(rect.leftPx >= 0)
    assertTrue(rect.leftPx + rect.sidePx <= rect.surfaceWidthPx)
    assertTrue(rect.bottomPx >= 0)
    assertTrue(rect.bottomPx + rect.sidePx <= rect.surfaceHeightPx)
    assertTrue(allocation.transform.orbCenterPx.isFinite())
    assertTrue(allocation.transform.orbDiameterPx.isFinite())
  }

  @Test
  fun referenceOrbCenterAndShellSizeAreSharedAcrossTargetPhoneRatios() {
    val cases = listOf(1080 to 1920, 1080 to 2340, 1080 to 2400)
    cases.forEach { (width, height) ->
      val photo = PhotoFrameGeometry(
        leftPx = width * 0.095f,
        topPx = height * 0.221f,
        rightPx = width * 0.945f,
        bottomPx = height * 0.704f,
        cornerRadiusPx = width * 0.05f,
      )
      val allocation = OrbViewportLayoutAllocator.compute(
        photoFrame = photo,
        surfaceWidthPx = width,
        surfaceHeightPx = height,
        bottomSafeInsetPx = height * 0.04f,
      )

      assertTrue("${width}x$height should fit the reference Orb", allocation.visuallySatisfiable)
      assertEquals(width * OrbViewportLayoutAllocator.TARGET_ORB_CENTER_X_RATIO,
        allocation.transform.orbCenterPx.x, 1f)
      assertTrue(allocation.transform.orbCenterPx.y <= height * 0.856f + 1f)
      assertTrue(allocation.transform.orbCenterPx.y >= height * 0.82f)
      val targetShell = width * OrbViewportLayoutAllocator.DESIRED_SHELL_DIAMETER_OF_WIDTH
      assertEquals(targetShell, allocation.transform.orbDiameterPx, targetShell * 0.05f)
      assertTrue(allocation.transform.orbAnchorTopPx.y > photo.bottomPx)
    }
  }

  @Test
  fun composeSnapshotCarriesOneMonotonicLayoutRevisionAndSharedOrbLayout() {
    val first = snapshot(photoBottom = 520f)
    val second = snapshot(photoBottom = 540f)

    assertTrue(first.isValid())
    assertTrue(second.isValid())
    assertTrue(second.layoutRevision > first.layoutRevision)
    assertEquals(first.orbViewport.leftPx + first.orbViewport.sidePx * 0.5f, first.orbTransform.orbCenterPx.x, 0.01f)
    assertEquals(first.orbViewport.topPxFromTopOrigin + first.orbViewport.sidePx * 0.5f, first.orbTransform.orbCenterPx.y, 0.01f)
  }

  private fun snapshot(photoBottom: Float) = requireNotNull(
    TaskSceneLayoutSnapshot.fromComposeWindowBounds(
      surfaceWindowLeftPx = 0f,
      surfaceWindowTopPx = 0f,
      surfaceWidthPx = 400,
      surfaceHeightPx = 800,
      photoWindowLeftPx = 40f,
      photoWindowTopPx = 80f,
      photoWindowRightPx = 360f,
      photoWindowBottomPx = photoBottom,
      photoCornerRadiusPx = 18f,
    ),
  )

  private fun photoFrame(width: Int, top: Float, bottom: Float) = PhotoFrameGeometry(
    leftPx = width * 0.1f,
    topPx = top,
    rightPx = width * 0.9f,
    bottomPx = bottom,
    cornerRadiusPx = 18f,
  )
}
