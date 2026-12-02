package com.yujian.fishmasklab.integration.orb.task

import org.junit.Assert.assertEquals
import org.junit.Test

class OrbRenderReceiptsTest {

  @Test
  fun baseAndCompositeReadyWhileOptionalVolumeIsStillLoading() {
    val identity = identity()
    val result = evaluateOrbReadiness(
      currentIdentity = identity,
      baseReceipt = base(identity),
      uploadReceipt = null,
      volumeDrawReceipt = null,
      compositeReceipt = composite(identity),
    )

    assertEquals(OrbReadinessSnapshot(baseReady = true, volumeUploaded = false, volumeDrawn = false, compositeReady = true), result)
    assertEquals(false, result.fullOrbReady)
  }

  @Test
  fun moduleFlagsWithoutActualSameFrameCompositeDoNotClaimOrbReady() {
    val identity = identity()

    val baseOnly = evaluateOrbReadiness(identity, base(identity), upload(identity), volumeDraw(identity), null)
    val laterFrameComposite = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity),
      volumeDraw(identity),
      composite(identity).copy(frameId = 43L),
    )

    assertEquals(false, baseOnly.compositeReady)
    assertEquals(false, laterFrameComposite.compositeReady)
  }

  @Test
  fun volumeDrawMustBelongToTheBaseFrame() {
    val identity = identity()
    val staleVolumeDraw = evaluateOrbReadiness(
      currentIdentity = identity,
      baseReceipt = base(identity),
      uploadReceipt = upload(identity),
      volumeDrawReceipt = volumeDraw(identity).copy(frameId = 41L),
      compositeReceipt = composite(identity),
    )

    assertEquals(false, staleVolumeDraw.volumeDrawn)
    assertEquals(false, staleVolumeDraw.fullOrbReady)
  }

  @Test
  fun stalePhotoContextReplayOrLayoutReceiptIsRejected() {
    val identity = identity()
    val staleIdentities = listOf(
      identity.copy(photoGenerationId = identity.photoGenerationId + 1),
      identity.copy(contextEpoch = identity.contextEpoch + 1),
      identity.copy(replayToken = identity.replayToken + 1),
      identity.copy(layoutRevision = identity.layoutRevision + 1),
      identity.copy(hostInstanceId = "replacement-host"),
      identity.copy(sessionId = "replacement-session"),
    )

    staleIdentities.forEach { stale ->
      val result = evaluateOrbReadiness(
        currentIdentity = identity,
        baseReceipt = base(stale),
        uploadReceipt = upload(stale),
        volumeDrawReceipt = volumeDraw(stale),
        compositeReceipt = composite(stale),
      )
      assertEquals(false, result.baseReady)
      assertEquals(false, result.volumeUploaded)
      assertEquals(false, result.volumeDrawn)
      assertEquals(false, result.compositeReady)
    }
  }

  @Test
  fun incompleteGraphOrGlErrorCannotSatisfyReadiness() {
    val identity = identity()
    val incompleteGraph = evaluateOrbReadiness(
      identity,
      base(identity).copy(passCount = 10),
      upload(identity),
      volumeDraw(identity),
      composite(identity),
    )
    val failedUpload = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity).copy(glError = 0x0502),
      volumeDraw(identity),
      composite(identity),
    )
    val failedComposite = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity),
      volumeDraw(identity),
      composite(identity).copy(glError = 0x0502),
    )

    assertEquals(false, incompleteGraph.baseReady)
    assertEquals(false, incompleteGraph.compositeReady)
    assertEquals(false, failedUpload.volumeUploaded)
    assertEquals(false, failedUpload.volumeDrawn)
    assertEquals(false, failedComposite.compositeReady)
  }

  @Test
  fun volumeDrawRequiresValidatedCurrentUploadAndActualDraw() {
    val identity = identity()
    val pending = evaluateOrbReadiness(identity, base(identity), upload(identity), null, composite(identity))
    val actualDraw = evaluateOrbReadiness(identity, base(identity), upload(identity), volumeDraw(identity), composite(identity))
    val uploadFromOldContext = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity.copy(contextEpoch = identity.contextEpoch - 1)),
      volumeDraw(identity),
      composite(identity),
    )

    assertEquals(false, pending.volumeDrawn)
    assertEquals(true, actualDraw.volumeUploaded)
    assertEquals(true, actualDraw.volumeDrawn)
    assertEquals(true, actualDraw.fullOrbReady)
    assertEquals(false, uploadFromOldContext.volumeUploaded)
    assertEquals(false, uploadFromOldContext.volumeDrawn)
  }

  @Test
  fun volumeDrawMustConsumeTheUploadedTextureAndDimensions() {
    val identity = identity()
    val wrongTexture = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity),
      volumeDraw(identity).copy(textureId = 99),
      composite(identity),
    )
    val wrongDimensions = evaluateOrbReadiness(
      identity,
      base(identity),
      upload(identity),
      volumeDraw(identity).copy(depth = 31),
      composite(identity),
    )

    assertEquals(false, wrongTexture.volumeDrawn)
    assertEquals(false, wrongDimensions.volumeDrawn)
  }

  private fun identity() = OrbReceiptIdentity(
    hostInstanceId = "gl-host-1",
    sessionId = "sess_1_1_11",
    contextEpoch = 3L,
    photoGenerationId = 8L,
    taskId = 11L,
    replayToken = 2L,
    layoutRevision = 19L,
  )

  private fun base(identity: OrbReceiptIdentity) = OrbBaseReadyReceipt(
    identity = identity,
    frameId = 42L,
    timestampNs = 100L,
    passCount = 11,
    opticalNodeCount = 5,
    fboComplete = true,
    finalTextureId = 25,
  )

  private fun upload(identity: OrbReceiptIdentity) = OrbVolumeUploadReceipt(
    identity = identity,
    timestampNs = 80L,
    textureId = 31,
    width = 256,
    height = 256,
    depth = 32,
    uploadAttemptCount = 1,
    glError = 0,
  )

  private fun volumeDraw(identity: OrbReceiptIdentity) = OrbVolumeDrawReceipt(
    identity = identity,
    frameId = 42L,
    timestampNs = 99L,
    programId = 12,
    textureId = 31,
    width = 256,
    height = 256,
    depth = 32,
    drawCalls = 1,
    glError = 0,
  )

  private fun composite(identity: OrbReceiptIdentity) = OrbCompositeDrawReceipt(
    identity = identity,
    frameId = 42L,
    timestampNs = 102L,
    sourceTextureId = 25,
    viewportLeftPx = 10,
    viewportBottomPx = 40,
    viewportSidePx = 480,
    drawCalls = 1,
    glError = 0,
  )
}
