package com.yujian.fishmasklab.app

import com.yujian.fishmasklab.renderer.ContourGateIdentity
import com.yujian.fishmasklab.renderer.ContourStabilityReceipt
import com.yujian.fishmasklab.integration.orb.task.Tab2RectPx
import com.yujian.fishmasklab.runtime.FishClassificationStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualFlowReceiptValidationTest {

  @Test
  fun contourStabilityRequiresOneSecondAndEnoughFramesForTheSameIdentity() {
    val identity = identity()
    val valid = ContourStabilityReceipt(identity, 1_000_000_000L, 2_000_000_000L, 60)

    assertTrue(isValidContourStabilityReceipt(valid, identity))
    assertFalse(isValidContourStabilityReceipt(valid.copy(stableEndNs = 1_999_999_999L), identity))
    assertFalse(isValidContourStabilityReceipt(valid.copy(frameCount = 7), identity))
    assertFalse(isValidContourStabilityReceipt(valid, identity.copy(sessionId = "stale-session")))
    assertFalse(isValidContourStabilityReceipt(valid, null))
  }

  @Test
  fun contourDrawReceiptMustUseTheCurrentRenderIdentity() {
    val identity = identity()
    val receipt = ContourDrawCompleteReceipt(identity, frameTimestampNs = 1_000_000_000L)

    assertTrue(isValidContourDrawCompleteReceipt(receipt, identity))
    assertFalse(isValidContourDrawCompleteReceipt(receipt, identity.copy(hostInstanceId = "replacement-host")))
    assertFalse(isValidContourDrawCompleteReceipt(receipt.copy(frameTimestampNs = 0L), identity))
  }

  @Test
  fun speciesRevealRequiresCurrentTerminalClassifierEvidence() {
    val identity = identity()
    val success = SpeciesRevealReceipt(
      identity = identity,
      classifierStatus = FishClassificationStatus.SUCCESS,
      speciesKey = "common_carp",
      displayNameZh = "鲤鱼",
      score = 0.94f,
      classifierCropIdentity = "crop-17",
      timestampNs = 3_000_000_000L,
    )
    val unknown = success.copy(
      classifierStatus = FishClassificationStatus.UNKNOWN,
      speciesKey = null,
      displayNameZh = null,
      score = null,
    )

    assertTrue(isValidSpeciesRevealReceipt(success, identity))
    assertTrue(isValidSpeciesRevealReceipt(unknown, identity))
    assertFalse(isValidSpeciesRevealReceipt(success, identity.copy(replayToken = 4L)))
    assertFalse(isValidSpeciesRevealReceipt(success.copy(displayNameZh = null), identity))
    assertFalse(isValidSpeciesRevealReceipt(success.copy(classifierStatus = FishClassificationStatus.CLASSIFYING), identity))
    assertFalse(isValidSpeciesRevealReceipt(unknown.copy(speciesKey = "invented_species"), identity))
  }

  @Test
  fun resultHandoffRequiresAFrameFromTheCurrentResultIdentity() {
    val identity = identity()
    val receipt = ResultHandoffReceipt(identity, frameTimestampNs = 4_000_000_000L)

    assertTrue(isValidResultHandoffReceipt(receipt, identity))
    assertFalse(isValidResultHandoffReceipt(receipt, identity.copy(contextEpoch = 5L)))
    assertFalse(isValidResultHandoffReceipt(receipt.copy(frameTimestampNs = 0L), identity))
    assertFalse(isValidResultHandoffReceipt(receipt, null))
  }

  @Test
  fun resultActionsRequireAnIdentityBoundFrameCommittedAfterHandoff() {
    val identity = identity()
    val handoff = ResultHandoffReceipt(identity, frameTimestampNs = 4_000_000_000L)
    val receipt = ResultActionsPresentationReceipt(
      identity = identity,
      drawTimestampNs = 4_100_000_000L,
      frameCommitTimestampNs = 4_200_000_000L,
      boundsPx = Tab2RectPx(10f, 20f, 110f, 60f),
    )

    assertTrue(isValidResultActionsPresentationReceipt(receipt, handoff, identity))
    assertFalse(isValidResultActionsPresentationReceipt(receipt.copy(drawTimestampNs = 3_999_999_999L), handoff, identity))
    assertFalse(isValidResultActionsPresentationReceipt(receipt.copy(frameCommitTimestampNs = 4_100_000_000L), handoff, identity))
    assertFalse(isValidResultActionsPresentationReceipt(receipt, handoff, identity.copy(sessionId = "stale-session")))
    assertFalse(isValidResultActionsPresentationReceipt(
      receipt.copy(boundsPx = Tab2RectPx(10f, 20f, 10f, 20f)), handoff, identity,
    ))
  }

  @Test
  fun speciesRevealPresentationRequiresItsRealTextBoundsInsideTheCurrentStatusRegion() {
    val identity = identity()
    val reveal = SpeciesRevealReceipt(
      identity = identity,
      classifierStatus = FishClassificationStatus.SUCCESS,
      speciesKey = "common_carp",
      displayNameZh = "鲤鱼",
      score = 0.94f,
      classifierCropIdentity = "crop-17",
      timestampNs = 3_000_000_000L,
    )
    val statusRect = Tab2RectPx(10f, 20f, 110f, 60f)
    val drawnText = SpeciesRevealPresentationReceipt(
      identity = identity,
      displayText = "鲤鱼",
      textBoundsPx = Tab2RectPx(40f, 30f, 80f, 50f),
      statusRectPx = statusRect,
      timestampNs = 3_100_000_000L,
      frameCommitTimestampNs = 3_200_000_000L,
    )

    assertTrue(isValidSpeciesRevealPresentationReceipt(drawnText, reveal, identity))
    assertTrue(drawnText.visibleSinceTimestampNs == drawnText.frameCommitTimestampNs)
    assertTrue(drawnText.copy(frameCommitTimestampNs = 0L).visibleSinceTimestampNs == drawnText.timestampNs)
    assertFalse(isValidSpeciesRevealPresentationReceipt(drawnText, reveal, identity.copy(layoutRevision = 12L)))
    assertFalse(isValidSpeciesRevealPresentationReceipt(drawnText.copy(displayText = "草鱼"), reveal, identity))
    assertFalse(isValidSpeciesRevealPresentationReceipt(
      drawnText.copy(textBoundsPx = Tab2RectPx(100f, 30f, 120f, 50f)), reveal, identity,
    ))
    assertFalse(isValidSpeciesRevealPresentationReceipt(
      drawnText.copy(timestampNs = reveal.timestampNs - 1L), reveal, identity,
    ))
    assertFalse(isValidSpeciesRevealPresentationReceipt(
      drawnText.copy(frameCommitTimestampNs = drawnText.timestampNs - 1L), reveal, identity,
    ))
  }

  @Test
  fun resultHandoffWaitsOneSecondAfterTheSpeciesTextFrameWasCommitted() {
    val revealTimestampNs = 3_000_000_000L
    val textFrameCommitTimestampNs = 3_200_000_000L

    assertFalse(isSpeciesRevealDwellSatisfied(revealTimestampNs, textFrameCommitTimestampNs, 4_449_999_999L))
    assertTrue(isSpeciesRevealDwellSatisfied(revealTimestampNs, textFrameCommitTimestampNs, 4_450_000_000L))
    assertFalse(isSpeciesRevealDwellSatisfied(0L, textFrameCommitTimestampNs, 4_450_000_000L))
    assertFalse(isSpeciesRevealDwellSatisfied(revealTimestampNs, 0L, 4_450_000_000L))
    assertFalse(isSpeciesRevealDwellSatisfied(revealTimestampNs, textFrameCommitTimestampNs, 3_199_999_999L))
  }

  private fun identity() = ContourGateIdentity(
    photoGenerationId = 17L,
    taskId = 9L,
    contourIdentity = "17:9",
    drawIdentity = "draw-a",
    replayToken = 3L,
    layoutRevision = 11L,
    sessionId = "session-a",
    hostInstanceId = "host-a",
    contextEpoch = 4L,
  )
}
