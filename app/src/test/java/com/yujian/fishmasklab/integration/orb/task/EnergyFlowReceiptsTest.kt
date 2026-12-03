package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyFlowReceiptsTest {

  @Test
  fun photoContactRequiresTheCurrentActualEnergyOutputAndRealEndpoint() {
    val identity = identity()
    val output = energyOutput(identity)
    val photo = photoDraw(identity)
    val contact = photoContact(identity, output, photo)

    assertTrue(isValidOrbEnergyOutputReceipt(identity, output))
    assertTrue(isValidPhotoEnergyContactReceipt(identity, output, photo, contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity.copy(photoGenerationId = 22L), output, photo, contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output.copy(timestampNs = 0L), photo, contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo, contact.copy(endpointErrorPx = 1.1f)))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo, contact.copy(contactEventObserved = false)))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo, contact.copy(perimeterContactHighlightCount = 0)))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo, contact.copy(perimeterContactDrawCalls = 0)))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo, contact.copy(perimeterDrawFrameId = 42L)))
    assertFalse(isValidPhotoEnergyContactReceipt(
      identity,
      output,
      photo,
      contact.copy(refractionSnapshot = contact.refractionSnapshot.copy(framebufferComplete = false)),
    ))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, photo.copy(frameId = 42L), contact))
    assertFalse(isValidPhotoEnergyContactReceipt(
      identity,
      output,
      photo,
      contact.copy(refractionSnapshot = contact.refractionSnapshot.copy(framebufferId = 0)),
    ))
  }

  @Test
  fun perimeterActivationNeedsL1ThroughL4ActualDrawEvidence() {
    val identity = identity()
    val complete = perimeterFrame(identity)
    assertTrue(isValidPerimeterFlowDrawReceipt(identity, complete))
    assertFalse(isValidPerimeterFlowDrawReceipt(identity, complete.copy(layerDrawCalls = mapOf("L1" to 1, "L2" to 1))))
    assertFalse(isValidPerimeterFlowDrawReceipt(identity, complete.copy(l4PerimeterDropletCount = 0, contactHighlightCount = 0)))
    assertFalse(isValidPerimeterFlowDrawReceipt(identity, complete.copy(contactHighlightCount = 0)))
    assertFalse(isValidPerimeterFlowDrawReceipt(identity.copy(contextEpoch = 8L), complete))
  }

  @Test
  fun continuousPerimeterReceiptRequiresContiguousAnimatedFullLayerFrames() {
    val tracker = PerimeterFlowSequenceTracker(minimumFrameCount = 3, minimumDurationNs = 2L)
    val identity = identity()

    assertEquals(null, tracker.record(perimeterFrame(identity, frameId = 1L, timestampNs = 1L, flowTime = 1f)))
    assertEquals(null, tracker.record(perimeterFrame(identity, frameId = 2L, timestampNs = 2L, flowTime = 2f)))
    val completed = tracker.record(perimeterFrame(identity, frameId = 3L, timestampNs = 3L, flowTime = 3f))

    assertNotNull(completed)
    assertEquals(3, completed?.frameCount)
    assertEquals(setOf("L1", "L2", "L3", "L4"), completed?.activeLayerIds)

    tracker.reset()
    assertEquals(null, tracker.record(perimeterFrame(identity, frameId = 10L, timestampNs = 10L, flowTime = 10f)))
    assertEquals(null, tracker.record(perimeterFrame(identity, frameId = 12L, timestampNs = 12L, flowTime = 12f)))
  }

  @Test
  fun fishBranchSequenceGateRequiresTheCurrentIdentityAndCompleteContinuousEvidence() {
    val identity = identity()
    val receipt = PerimeterFlowSequenceReceipt(
      identity = identity,
      firstFrameId = 100L,
      lastFrameId = 123L,
      frameCount = 24,
      durationNs = 250_000_000L,
      flowTimeStartSec = 2f,
      flowTimeEndSec = 2.3f,
      activeLayerIds = setOf("L1", "L2", "L3", "L4"),
      lastFrameTimestampNs = 400_000_000L,
    )
    assertTrue(isValidPerimeterFlowSequenceReceipt(identity, receipt))
    assertFalse(isValidPerimeterFlowSequenceReceipt(identity.copy(replayToken = 4L), receipt))
    assertFalse(isValidPerimeterFlowSequenceReceipt(identity, receipt.copy(frameCount = 23)))
    assertFalse(isValidPerimeterFlowSequenceReceipt(identity, receipt.copy(activeLayerIds = setOf("L1", "L2", "L3"))))
  }

  @Test
  fun acceptedPerimeterSequenceRemainsLatchedAcrossLaterFrameGapsForTheSameIdentity() {
    val identity = identity()
    val latch = PerimeterFlowSequenceReceiptLatch()
    val accepted = PerimeterFlowSequenceReceipt(
      identity = identity,
      firstFrameId = 100L,
      lastFrameId = 123L,
      frameCount = 24,
      durationNs = 11_900_000_000L,
      flowTimeStartSec = 5.1f,
      flowTimeEndSec = 7.4f,
      activeLayerIds = setOf("L1", "L2", "L3", "L4"),
      lastFrameTimestampNs = 12_000_000_000L,
    )

    assertEquals(accepted, latch.observe(identity, accepted))
    assertEquals(accepted, latch.observe(identity, null))
    assertEquals(accepted, latch.currentFor(identity))

    val nextIdentity = identity.copy(replayToken = identity.replayToken + 1L)
    assertEquals(null, latch.observe(nextIdentity, null))
    assertEquals(null, latch.currentFor(nextIdentity))
    assertEquals(null, latch.currentFor(identity))
  }

  @Test
  fun invalidPerimeterSequenceCannotReplaceAnAcceptedReceipt() {
    val identity = identity()
    val latch = PerimeterFlowSequenceReceiptLatch()
    val accepted = PerimeterFlowSequenceReceipt(
      identity = identity,
      firstFrameId = 100L,
      lastFrameId = 123L,
      frameCount = 24,
      durationNs = 300_000_000L,
      flowTimeStartSec = 5.1f,
      flowTimeEndSec = 5.4f,
      activeLayerIds = setOf("L1", "L2", "L3", "L4"),
      lastFrameTimestampNs = 400_000_000L,
    )

    latch.observe(identity, accepted)

    assertEquals(accepted, latch.observe(identity, accepted.copy(frameCount = 1)))
    assertEquals(null, latch.currentFor(identity.copy(layoutRevision = identity.layoutRevision + 1L)))
  }

  private fun identity() = OrbReceiptIdentity("gl-host", "sess_1_2_8", 7L, 21L, 8L, 3L, 15L)

  private fun energyOutput(identity: OrbReceiptIdentity) = OrbEnergyOutputReceipt(
    identity = identity,
    orbFrameId = 40L,
    volumeFrameId = 40L,
    compositeFrameId = 40L,
    energyFrameId = 40L,
    originPx = Vec2(200f, 420f),
    photoTargetPx = Vec2(200f, 400f),
    releaseProgress = 1f,
    vertexCount = 448,
    drawCalls = 4,
    timestampNs = 100L,
    glError = 0,
  )

  private fun photoDraw(identity: OrbReceiptIdentity) = PhotoDrawReceipt(
    identity = identity,
    frameId = 41L,
    textureId = 18,
    photoFrame = PhotoFrameGeometry(10f, 20f, 410f, 620f, 24f),
    sourceWidthPx = 400,
    sourceHeightPx = 600,
    drawCalls = 1,
    timestampNs = 104L,
    glError = 0,
  )

  private fun photoContact(identity: OrbReceiptIdentity, output: OrbEnergyOutputReceipt, photo: PhotoDrawReceipt) = PhotoEnergyContactReceipt(
    identity = identity,
    energyOutputTimestampNs = output.timestampNs,
    photoDrawFrameId = photo.frameId,
    perimeterDrawFrameId = photo.frameId,
    frameId = 41L,
    photoTargetPx = output.photoTargetPx,
    streamEndpointPx = output.photoTargetPx,
    endpointErrorPx = 0f,
    releaseProgress = 1f,
    contactEventObserved = true,
    perimeterContactHighlightCount = 2,
    perimeterContactDrawCalls = 1,
    refractionSnapshot = PhotoRefractionSnapshotReceipt(
      identity = identity,
      frameId = photo.frameId,
      sourcePhotoDrawFrameId = photo.frameId,
      sourceFramebufferId = 0,
      textureId = 25,
      framebufferId = 26,
      widthPx = 1080,
      heightPx = 2400,
      timestampNs = 105L,
      framebufferComplete = true,
      textureValid = true,
      framebufferValid = true,
      glError = 0,
    ),
    vertexCount = 452,
    drawCalls = 5,
    timestampNs = 106L,
    glError = 0,
  )

  private fun perimeterFrame(
    identity: OrbReceiptIdentity,
    frameId: Long = 1L,
    timestampNs: Long = 10L,
    flowTime: Float = 0.2f,
  ) = PerimeterFlowDrawReceipt(
    identity = identity,
    frameId = frameId,
    flowTimeSec = flowTime,
    leftProgress = 0.8f,
    rightProgress = 0.8f,
    layerDrawCalls = mapOf("L1" to 2, "L2" to 2, "L3" to 2),
    l4PerimeterDropletCount = 6,
    l4DrawCalls = 1,
    contactHighlightCount = 2,
    usedV2Material = true,
    refractionTextureId = 5,
    materialTextureIds = (10..19).toList(),
    timestampNs = timestampNs,
    glError = 0,
  )
}
