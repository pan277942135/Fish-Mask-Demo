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
    val contact = photoContact(identity, output)

    assertTrue(isValidOrbEnergyOutputReceipt(identity, output))
    assertTrue(isValidPhotoEnergyContactReceipt(identity, output, contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity.copy(photoGenerationId = 22L), output, contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output.copy(timestampNs = 0L), contact))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, contact.copy(endpointErrorPx = 1.1f)))
    assertFalse(isValidPhotoEnergyContactReceipt(identity, output, contact.copy(contactEventObserved = false)))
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

  private fun photoContact(identity: OrbReceiptIdentity, output: OrbEnergyOutputReceipt) = PhotoEnergyContactReceipt(
    identity = identity,
    energyOutputTimestampNs = output.timestampNs,
    frameId = 41L,
    photoTargetPx = output.photoTargetPx,
    streamEndpointPx = output.photoTargetPx,
    endpointErrorPx = 0f,
    releaseProgress = 1f,
    contactEventObserved = true,
    vertexCount = 448,
    drawCalls = 4,
    timestampNs = 102L,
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
