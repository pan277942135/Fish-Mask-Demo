package com.yujian.fishmasklab.app

import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutState
import com.yujian.fishmasklab.integration.orb.task.Tab2SafeInsetsPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionSceneLayoutTest {
  @Test
  fun portraitReferencePhotoAndOrbShareFullResolutionSceneCoordinates() {
    val layout = requireNotNull(
      RecognitionSceneLayout.calculate(
        widthPx = 1080,
        heightPx = 2400,
        density = 3f,
        safeInsets = Tab2SafeInsetsPx(topPx = 78f, bottomPx = 84f),
        photoSourceWidthPx = 780,
        photoSourceHeightPx = 1000,
      ),
    )

    assertEquals(0.78f, layout.photoFrame.widthPx / layout.photoFrame.heightPx, 0.001f)
    assertEquals(0.52f, layout.photoFrame.centerX / layout.widthPx, 0.002f)
    assertEquals(0.710f, layout.photoFrame.bottomPx / layout.heightPx, 0.002f)
    assertTrue(layout.photoFrame.leftPx >= layout.photoSlot.leftPx)
    assertTrue(layout.photoFrame.rightPx <= layout.photoSlot.rightPx)
    assertTrue(layout.photoFrame.topPx >= layout.photoSlot.topPx - 0.01f)
    assertTrue(layout.photoFrame.bottomPx <= layout.photoSlot.bottomPx + 0.01f)
    assertTrue(layout.orbAllocation.visuallySatisfiable)
    assertEquals(0.52f, layout.orbAllocation.transform.orbCenterPx.x / layout.widthPx, 0.002f)
    assertEquals(0.856f, layout.orbAllocation.transform.orbCenterPx.y / layout.heightPx, 0.03f)
    assertFalse(layout.photoFrame.bottomPx >= layout.orbAllocation.viewport.topPxFromTopOrigin)
  }

  @Test
  fun landscapeAndExifRotatedSourcesFitWithoutChangingPhotoAspect() {
    val cases = listOf(4032 to 3024, 3024 to 4032, 4000 to 2250)
    cases.forEach { (sourceWidth, sourceHeight) ->
      val layout = requireNotNull(
        RecognitionSceneLayout.calculate(
          widthPx = 1080,
          heightPx = 2340,
          density = 2.75f,
          safeInsets = Tab2SafeInsetsPx(topPx = 80f, bottomPx = 90f),
          photoSourceWidthPx = sourceWidth,
          photoSourceHeightPx = sourceHeight,
        ),
      )
      assertEquals(sourceWidth.toFloat() / sourceHeight, layout.photoFrame.widthPx / layout.photoFrame.heightPx, 0.002f)
      assertTrue(layout.photoFrame.widthPx <= layout.photoSlot.widthPx)
      assertTrue(layout.photoFrame.heightPx <= layout.photoSlot.heightPx)
      assertEquals(RecognitionSceneLayoutState.READY, layout.layoutState)
    }
  }

  @Test
  fun referenceOrbRemainsAtFrozenSizeAcrossTargetPortraitRatios() {
    val cases = listOf(1080 to 1920, 1080 to 2340, 1080 to 2400)
    cases.forEach { (width, height) ->
      val layout = requireNotNull(
        RecognitionSceneLayout.calculate(
          widthPx = width,
          heightPx = height,
          density = 3f,
          safeInsets = Tab2SafeInsetsPx(topPx = 78f, bottomPx = 84f),
          photoSourceWidthPx = 780,
          photoSourceHeightPx = 1000,
        ),
      )
      assertEquals("${width}x$height", RecognitionSceneLayoutState.READY, layout.layoutState)
      val targetShell = width * 0.255f
      assertEquals("${width}x$height", targetShell, layout.orbAllocation.transform.orbDiameterPx, targetShell * 0.05f)
      assertEquals("${width}x$height", width * 0.52f, layout.orbAllocation.transform.orbCenterPx.x, width * 0.002f)
      assertTrue(layout.photoFrame.bottomPx < layout.orbAllocation.viewport.topPxFromTopOrigin)
      assertTrue(layout.resultActionRect.bottomPx <= height - layout.safeInsets.bottomPx)
    }
  }

  @Test
  fun statusPillClearsPhotoPerimeterProbeBandOnNativeResolutionScene() {
    val layout = requireNotNull(
      RecognitionSceneLayout.calculate(
        widthPx = 1080,
        heightPx = 2400,
        density = 2.625f,
        safeInsets = Tab2SafeInsetsPx(topPx = 128f, bottomPx = 63f),
        photoSourceWidthPx = 1440,
        photoSourceHeightPx = 1920,
      ),
    )

    assertTrue(
      layout.statusRect.topPx >=
        layout.photoFrame.bottomPx + RecognitionSceneLayout.STATUS_PHOTO_EDGE_CLEARANCE_PX - 0.01f,
    )
    assertTrue(
      layout.statusRect.centerY / layout.heightPx in 0.736f..0.761f,
    )
  }

  @Test
  fun impossibleOrbBoundsAreReportedInsteadOfShrinkingToAnAcceptedTinyViewport() {
    val layout = requireNotNull(
      RecognitionSceneLayout.calculate(
        widthPx = 1080,
        heightPx = 1200,
        density = 3f,
        safeInsets = Tab2SafeInsetsPx(bottomPx = 48f),
        photoSourceWidthPx = 1200,
        photoSourceHeightPx = 1500,
      ),
    )

    assertEquals(RecognitionSceneLayoutState.VISUAL_LAYOUT_UNSATISFIABLE, layout.layoutState)
    assertNotNull(layout.layoutFailureReason)
    assertTrue(layout.layoutFailureReason!!.contains("VISUAL_LAYOUT_UNSATISFIABLE"))
    assertTrue(layout.orbAllocation.viewport.sidePx < layout.orbAllocation.minimumRequiredSidePx)
  }
}
