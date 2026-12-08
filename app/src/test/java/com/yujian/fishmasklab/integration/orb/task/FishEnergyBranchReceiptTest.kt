package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FishEnergyBranchReceiptTest {

  @Test
  fun acceptedArrivalReceiptSurvivesRetractDrawsUntilBranchReset() {
    val latch = FishEnergyBranchArrivalReceiptLatch()
    val arrival = receipt()
    val retractDraw = arrival.copy(
      frameId = arrival.frameId + 1,
      motionPhase = FishEnergyBranchMotionPhase.LOCAL_RETRACTING,
      renderProgress = 0.8f,
      arrivedAtRealAnchor = false,
      arrivalSparkDrawn = false,
    )

    assertEquals(arrival, latch.update(arrival))
    assertEquals(arrival, latch.update(null))
    assertEquals(arrival, latch.update(retractDraw))
    latch.clear()
    assertNull(latch.update(null))
  }

  @Test
  fun acceptedArrivalGateIsNotOverwrittenByLaterMotionStates() {
    val branchId = "21:mask:perimeter-right-0.8200"

    assertEquals(
      "REAL_BRANCH_ARRIVED",
      resolveFishEnergyBranchGateStatus(
        proposedStatus = "BRANCH_STARTING_FROM_ACTIVE_PERIMETER",
        branchId = branchId,
        acceptedArrivalBranchId = branchId,
      ),
    )
    assertEquals(
      "REAL_BRANCH_ARRIVED",
      resolveFishEnergyBranchGateStatus(
        proposedStatus = "BRANCH_RETRACT_COMPLETED",
        branchId = branchId,
        acceptedArrivalBranchId = branchId,
      ),
    )
    assertEquals(
      "BRANCH_STARTING_FROM_ACTIVE_PERIMETER",
      resolveFishEnergyBranchGateStatus(
        proposedStatus = "BRANCH_STARTING_FROM_ACTIVE_PERIMETER",
        branchId = "21:mask:perimeter-left-0.2400",
        acceptedArrivalBranchId = branchId,
      ),
    )
  }

  @Test
  fun arrivalRequiresCurrentHostIdentityAndAnActualContourAnchorDraw() {
    val receipt = receipt()

    assertTrue(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt,
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt,
      hostInstanceId = "replacement-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(anchorErrorPx = 0.6f),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(frameId = 0L),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(receiptSchemaVersion = 1),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(motionPhase = FishEnergyBranchMotionPhase.LOCAL_RETRACTING),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(dropletDrawCount = 0),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(layerDrawCalls = receipt.layerDrawCalls - "gold_filament"),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt.copy(sessionId = "stale-session"),
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt,
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = false,
      branchModuleReady = true,
    ))
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = receipt,
      hostInstanceId = "gl-host",
      sessionId = "",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
  }

  /**
   * P1-2 regression: the middle energy_glow layer must be part of the required receipt gate.
   * A frame that dropped the glow layer previously still validated, letting the third layer
   * vanish from the accepted visual record without any signal.
   */
  @Test
  fun arrivalReceiptRejectsMissingEnergyGlowLayer() {
    val base = receipt()
    assertTrue(isValidFishEnergyBranchArrivalReceipt(
      receipt = base,
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
    val withoutGlow = base.copy(layerDrawCalls = base.layerDrawCalls - "energy_glow")
    assertFalse(isValidFishEnergyBranchArrivalReceipt(
      receipt = withoutGlow,
      hostInstanceId = "gl-host",
      sessionId = "sess_1_2_8",
      contextEpoch = 7L,
      photoGenerationId = 21L,
      taskId = 8L,
      layoutRevision = 15L,
      replayToken = 3L,
      contourIdentity = "21:mask",
      contourTraceClosed = true,
      branchModuleReady = true,
    ))
  }

  private fun receipt() = FishEnergyBranchDrawReceipt(
    branchId = "21:mask:perimeter-right-0.8200",
    contourIdentity = "21:mask",
    hostInstanceId = "gl-host",
    sessionId = "sess_1_2_8",
    photoGenerationId = 21L,
    contextEpoch = 7L,
    layoutRevision = 15L,
    taskId = 8L,
    replayToken = 3L,
    drawTimestampNs = 300L,
    frameId = 42L,
    vertexCount = 98,
    drawCalls = 6,
    branchProgress = 1f,
    sourcePositionPx = Vec2(300f, 400f),
    targetPositionPx = Vec2(290f, 370f),
    anchorErrorPx = 0.1f,
    glError = 0,
    arrivedAtRealAnchor = true,
    layerDrawCalls = mapOf(
      "energy_glow" to 1,
      "water_trace" to 1,
      "gold_filament" to 1,
      "path_droplets" to 1,
      "arrival_spark" to 1,
    ),
    arrivalSparkDrawn = true,
    tessellationSegments = 48,
    receiptSchemaVersion = FishEnergyBranchRenderer.RECEIPT_SCHEMA_VERSION,
    motionPhase = FishEnergyBranchMotionPhase.ARRIVAL,
    renderProgress = 1f,
    dropletDrawCount = 3,
  )
}
