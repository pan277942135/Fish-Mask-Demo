package com.yujian.fishmasklab.renderer

import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContourStabilityTrackerTest {
  private val rect = ImageCoordinateMapper.DisplayPhotoRect(
    left = 0f,
    top = 20f,
    width = 400f,
    height = 300f,
    scale = 1f,
  )

  @Test
  fun `completion requires one second of successive actual draw receipts and fires once`() {
    val tracker = ContourStabilityTracker()
    val start = 10_000_000_000L
    assertTrue(tracker.update("draw-a", receipt("draw-a", start), start).justStarted)

    var t = start + 50_000_000L
    while (t < start + 999_000_000L) {
      assertNull(tracker.update("draw-a", receipt("draw-a", t), t).completedAtNs)
      t += 50_000_000L
    }
    val at999ms = start + 999_000_000L
    assertNull(tracker.update("draw-a", receipt("draw-a", at999ms), at999ms).completedAtNs)

    val at1000ms = start + 1_000_000_000L
    assertEquals(at1000ms, tracker.update("draw-a", receipt("draw-a", at1000ms), at1000ms).completedAtNs)
    assertNull(tracker.update("draw-a", receipt("draw-a", at1000ms + 50_000_000L), at1000ms + 50_000_000L).completedAtNs)
  }

  @Test
  fun `native resolution 2 fps frames require both one second and eight actual draws`() {
    val tracker = ContourStabilityTracker()
    val start = 30_000_000_000L
    var completion: ContourStabilityProgress? = null

    repeat(8) { frame ->
      val frameNs = start + frame * 500_000_000L
      val progress = tracker.update("draw-slow", receipt("draw-slow", frameNs), frameNs)
      if (frame < 7) assertNull(progress.completedAtNs)
      completion = progress
    }

    assertEquals(start, completion?.stableStartNs)
    assertEquals(start + 3_500_000_000L, completion?.completedAtNs)
    assertEquals(8, completion?.frameCount)
  }

  @Test
  fun `one second with fewer than eight draws does not consume the completion callback`() {
    val tracker = ContourStabilityTracker()
    val start = 35_000_000_000L

    repeat(3) { frame ->
      val frameNs = start + frame * 500_000_000L
      val progress = tracker.update("draw-slow", receipt("draw-slow", frameNs), frameNs)
      assertNull(progress.completedAtNs)
    }

    var final: ContourStabilityProgress? = null
    repeat(5) { frame ->
      val frameNs = start + (frame + 3) * 500_000_000L
      final = tracker.update("draw-slow", receipt("draw-slow", frameNs), frameNs)
    }
    assertEquals(start + 3_500_000_000L, final?.completedAtNs)
    assertEquals(8, final?.frameCount)
  }

  @Test
  fun `missing stale replaced or geometrically changed draw resets the stability window`() {
    val tracker = ContourStabilityTracker()
    val start = 20_000_000_000L
    tracker.update("draw-a", receipt("draw-a", start), start)
    val staleFrame = start + 800_000_000L
    assertNull(tracker.update("draw-a", receipt("draw-a", start), staleFrame).stableStartNs)

    val replacementStart = start + 300_000_000L
    assertTrue(tracker.update("draw-b", receipt("draw-b", replacementStart), replacementStart).justStarted)
    val changedRect = rect.copy(left = rect.left + 1f)
    val geometryChangeNs = replacementStart + 50_000_000L
    val progress = tracker.update(
      "draw-b",
      ContourDrawReceiptRecord("draw-b", geometryChangeNs, changedRect),
      geometryChangeNs,
    )
    assertTrue(progress.justStarted)
    assertEquals(geometryChangeNs, progress.stableStartNs)
  }

  @Test
  fun `stale render session draw cannot continue a new session stability window`() {
    val tracker = ContourStabilityTracker()
    val firstIdentity = gateIdentity(sessionId = "session-a")
    val replacementIdentity = gateIdentity(sessionId = "session-b")
    val firstFrameNs = 40_000_000_000L
    val firstDraw = receipt("draw-a", firstFrameNs).copy(gateIdentity = firstIdentity)
    assertTrue(tracker.update("draw-a", firstDraw, firstFrameNs, firstIdentity).justStarted)

    val staleFrameNs = firstFrameNs + 50_000_000L
    val staleDraw = receipt("draw-a", staleFrameNs).copy(gateIdentity = firstIdentity)
    assertNull(tracker.update("draw-a", staleDraw, staleFrameNs, replacementIdentity).stableStartNs)

    val replacementDraw = receipt("draw-a", staleFrameNs + 50_000_000L).copy(gateIdentity = replacementIdentity)
    val replacementProgress = tracker.update(
      "draw-a",
      replacementDraw,
      replacementDraw.frameTimestampNs,
      replacementIdentity,
    )
    assertTrue(replacementProgress.justStarted)
    assertEquals(replacementDraw.frameTimestampNs, replacementProgress.stableStartNs)
  }

  private fun receipt(identity: String, timestampNs: Long) =
    ContourDrawReceiptRecord(identity, timestampNs, rect)

  private fun gateIdentity(sessionId: String) = ContourGateIdentity(
    photoGenerationId = 17L,
    taskId = 9L,
    contourIdentity = "17:9",
    drawIdentity = "draw-a",
    replayToken = 2L,
    layoutRevision = 11L,
    sessionId = sessionId,
    hostInstanceId = "host-a",
    contextEpoch = 3L,
  )
}
