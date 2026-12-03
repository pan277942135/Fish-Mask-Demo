package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FishEnergyBranchReceiptTest {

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
      "outer_halo" to 1,
      "soft_body" to 1,
      "core_ribbon" to 1,
      "gold_filament" to 1,
      "energy_head" to 1,
      "arrival_spark" to 1,
    ),
    arrivalSparkDrawn = true,
    tessellationSegments = 48,
  )
}
