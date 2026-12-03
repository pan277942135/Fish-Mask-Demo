package com.yujian.fishmasklab.integration.orb.task

/** Identity shared by actual Orb render receipts in one photo/layout/context session. */
data class OrbReceiptIdentity(
  val hostInstanceId: String,
  val sessionId: String,
  val contextEpoch: Long,
  val photoGenerationId: Long,
  val taskId: Long,
  val replayToken: Long,
  val layoutRevision: Long,
)

data class OrbBaseReadyReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val timestampNs: Long,
  val passCount: Int,
  val opticalNodeCount: Int,
  val fboComplete: Boolean,
  val finalTextureId: Int,
)

data class OrbVolumeUploadReceipt(
  val identity: OrbReceiptIdentity,
  val timestampNs: Long,
  val textureId: Int,
  val width: Int,
  val height: Int,
  val depth: Int,
  val uploadAttemptCount: Int,
  val glError: Int,
)

data class OrbVolumeDrawReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val timestampNs: Long,
  val programId: Int,
  val textureId: Int,
  val width: Int,
  val height: Int,
  val depth: Int,
  val drawCalls: Int,
  val glError: Int,
)

data class OrbCompositeDrawReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val timestampNs: Long,
  val sourceTextureId: Int,
  val viewportLeftPx: Int,
  val viewportBottomPx: Int,
  val viewportSidePx: Int,
  val drawCalls: Int,
  val glError: Int,
)

data class BackgroundDrawReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val timestampNs: Long,
  val surfaceWidthPx: Int,
  val surfaceHeightPx: Int,
  val drawCalls: Int,
  val glError: Int,
)

/** Complete-scene visibility evidence: background and the real Orb composite drew in one frame. */
data class RecognitionSceneBaseDrawReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val backgroundDrawReceipt: BackgroundDrawReceipt,
  val orbBaseReadyReceipt: OrbBaseReadyReceipt,
  val orbVolumeDrawReceipt: OrbVolumeDrawReceipt,
  val orbCompositeDrawReceipt: OrbCompositeDrawReceipt,
  val timestampNs: Long,
) {
  fun isValidFor(expectedIdentity: OrbReceiptIdentity): Boolean =
    identity == expectedIdentity && frameId > 0L && timestampNs > 0L &&
      backgroundDrawReceipt.identity == expectedIdentity &&
      backgroundDrawReceipt.frameId == frameId && backgroundDrawReceipt.drawCalls > 0 &&
      backgroundDrawReceipt.glError == NO_GL_ERROR &&
      orbBaseReadyReceipt.identity == expectedIdentity && orbBaseReadyReceipt.frameId == frameId &&
      orbBaseReadyReceipt.fboComplete && orbBaseReadyReceipt.finalTextureId != 0 &&
      orbVolumeDrawReceipt.identity == expectedIdentity && orbVolumeDrawReceipt.frameId == frameId &&
      orbVolumeDrawReceipt.drawCalls > 0 && orbVolumeDrawReceipt.glError == NO_GL_ERROR &&
      orbCompositeDrawReceipt.identity == expectedIdentity && orbCompositeDrawReceipt.frameId == frameId &&
      orbCompositeDrawReceipt.drawCalls > 0 && orbCompositeDrawReceipt.glError == NO_GL_ERROR &&
      timestampNs >= orbCompositeDrawReceipt.timestampNs
}

data class OrbReadinessSnapshot(
  val baseReady: Boolean,
  val volumeUploaded: Boolean,
  val volumeDrawn: Boolean,
  val compositeReady: Boolean,
) {
  val fullOrbReady: Boolean get() = compositeReady && volumeDrawn
}

/**
 * Evaluates real render evidence. Module initialization and upload flags alone cannot satisfy
 * base/composite readiness; the base graph and screen composite must belong to the same frame.
 */
internal fun evaluateOrbReadiness(
  currentIdentity: OrbReceiptIdentity,
  baseReceipt: OrbBaseReadyReceipt?,
  uploadReceipt: OrbVolumeUploadReceipt?,
  volumeDrawReceipt: OrbVolumeDrawReceipt?,
  compositeReceipt: OrbCompositeDrawReceipt?,
): OrbReadinessSnapshot {
  val base = baseReceipt?.takeIf {
    currentIdentity.sessionId.isNotBlank() && it.identity == currentIdentity && it.timestampNs > 0L && it.fboComplete &&
      it.passCount == REQUIRED_WATER_WORLD_PASSES &&
      it.opticalNodeCount == REQUIRED_WATER_WORLD_OPTICAL_NODES && it.finalTextureId != 0
  }
  val validUpload = uploadReceipt?.takeIf {
    it.identity == currentIdentity && it.timestampNs > 0L && it.textureId != 0 &&
      it.width > 0 && it.height > 0 && it.depth > 0 && it.uploadAttemptCount > 0 && it.glError == NO_GL_ERROR
  }
  val uploaded = validUpload != null
  val drawn = validUpload != null && base != null && volumeDrawReceipt?.let {
    it.identity == currentIdentity && it.frameId == base.frameId &&
      it.timestampNs >= validUpload.timestampNs && it.timestampNs <= base.timestampNs &&
      it.programId != 0 && it.textureId != 0 &&
      it.textureId == validUpload.textureId &&
      it.width == validUpload.width && it.height == validUpload.height && it.depth == validUpload.depth &&
      it.drawCalls > 0 && it.glError == NO_GL_ERROR
  } == true
  val composite = base != null && compositeReceipt?.let {
    it.identity == currentIdentity && it.frameId == base.frameId &&
      it.timestampNs >= base.timestampNs && it.sourceTextureId == base.finalTextureId &&
      it.viewportSidePx > 0 && it.drawCalls > 0 && it.glError == NO_GL_ERROR
  } == true
  return OrbReadinessSnapshot(
    baseReady = base != null,
    volumeUploaded = uploaded,
    volumeDrawn = drawn,
    compositeReady = composite,
  )
}

private const val REQUIRED_WATER_WORLD_PASSES = 11
private const val REQUIRED_WATER_WORLD_OPTICAL_NODES = 5
private const val NO_GL_ERROR = 0
