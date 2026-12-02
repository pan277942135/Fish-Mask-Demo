package com.yujian.fishmasklab.integration.orb.task

data class OrbEnergyOutputReceipt(
  val identity: OrbReceiptIdentity,
  val orbFrameId: Long,
  val volumeFrameId: Long,
  val compositeFrameId: Long,
  val energyFrameId: Long,
  val originPx: Vec2,
  val photoTargetPx: Vec2,
  val releaseProgress: Float,
  val vertexCount: Int,
  val drawCalls: Int,
  val timestampNs: Long,
  val glError: Int,
)

internal fun isValidOrbEnergyOutputReceipt(
  currentIdentity: OrbReceiptIdentity,
  receipt: OrbEnergyOutputReceipt?,
): Boolean = receipt?.let {
  it.identity == currentIdentity && it.orbFrameId > 0L && it.volumeFrameId == it.orbFrameId &&
    it.compositeFrameId == it.orbFrameId && it.energyFrameId == it.orbFrameId &&
    it.originPx.isFinite() && it.photoTargetPx.isFinite() &&
    it.releaseProgress > 0f && it.releaseProgress.isFinite() && it.vertexCount > 0 && it.drawCalls > 0 &&
    it.timestampNs > 0L && it.glError == NO_GL_ERROR
} == true

data class PhotoEnergyContactReceipt(
  val identity: OrbReceiptIdentity,
  val energyOutputTimestampNs: Long,
  val frameId: Long,
  val photoTargetPx: Vec2,
  val streamEndpointPx: Vec2,
  val endpointErrorPx: Float,
  val releaseProgress: Float,
  val contactEventObserved: Boolean,
  val vertexCount: Int,
  val drawCalls: Int,
  val timestampNs: Long,
  val glError: Int,
)

internal fun isValidPhotoEnergyContactReceipt(
  currentIdentity: OrbReceiptIdentity,
  energyOutputReceipt: OrbEnergyOutputReceipt?,
  receipt: PhotoEnergyContactReceipt?,
): Boolean = receipt?.let { contact ->
  isValidOrbEnergyOutputReceipt(currentIdentity, energyOutputReceipt) &&
    energyOutputReceipt != null && contact.identity == currentIdentity &&
    contact.energyOutputTimestampNs == energyOutputReceipt.timestampNs && contact.frameId >= energyOutputReceipt.energyFrameId &&
    contact.photoTargetPx.x == energyOutputReceipt.photoTargetPx.x &&
    contact.photoTargetPx.y == energyOutputReceipt.photoTargetPx.y && contact.timestampNs > energyOutputReceipt.timestampNs &&
    contact.frameId > 0L &&
    contact.photoTargetPx.isFinite() && contact.streamEndpointPx.isFinite() && contact.endpointErrorPx.isFinite() &&
    contact.endpointErrorPx <= MAX_PHOTO_CONTACT_ERROR_PX && contact.releaseProgress >= CONTACT_RELEASE_PROGRESS &&
    contact.contactEventObserved && contact.vertexCount > 0 && contact.drawCalls > 0 && contact.timestampNs > 0L && contact.glError == NO_GL_ERROR
} == true

data class PerimeterFlowDrawReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val flowTimeSec: Float,
  val leftProgress: Float,
  val rightProgress: Float,
  val layerDrawCalls: Map<String, Int>,
  val l4PerimeterDropletCount: Int,
  val l4DrawCalls: Int,
  val contactHighlightCount: Int,
  val usedV2Material: Boolean,
  val refractionTextureId: Int,
  val materialTextureIds: List<Int>,
  val timestampNs: Long,
  val glError: Int,
)

internal fun isValidPerimeterFlowDrawReceipt(
  currentIdentity: OrbReceiptIdentity,
  receipt: PerimeterFlowDrawReceipt?,
): Boolean = receipt?.let {
  it.identity == currentIdentity && it.frameId > 0L && it.timestampNs > 0L &&
    it.flowTimeSec.isFinite() && it.leftProgress > 0f && it.rightProgress > 0f &&
    REQUIRED_PERIMETER_LAYERS.all { layer -> (it.layerDrawCalls[layer] ?: 0) > 0 } &&
    (it.l4PerimeterDropletCount > 0 || it.contactHighlightCount > 0) && it.l4DrawCalls > 0 && it.contactHighlightCount > 0 &&
    it.usedV2Material && it.refractionTextureId != 0 && it.materialTextureIds.size >= 10 &&
    it.glError == NO_GL_ERROR
} == true

data class PerimeterFlowSequenceReceipt(
  val identity: OrbReceiptIdentity,
  val firstFrameId: Long,
  val lastFrameId: Long,
  val frameCount: Int,
  val durationNs: Long,
  val flowTimeStartSec: Float,
  val flowTimeEndSec: Float,
  val activeLayerIds: Set<String>,
  val lastFrameTimestampNs: Long,
)

/** Counts only contiguous, successful animated frames that submitted all four perimeter layers. */
internal class PerimeterFlowSequenceTracker(
  private val minimumFrameCount: Int = MIN_CONTINUOUS_PERIMETER_FRAMES,
  private val minimumDurationNs: Long = MIN_CONTINUOUS_PERIMETER_DURATION_NS,
) {
  private var first: PerimeterFlowDrawReceipt? = null
  private var previous: PerimeterFlowDrawReceipt? = null
  private var frameCount = 0

  fun record(receipt: PerimeterFlowDrawReceipt): PerimeterFlowSequenceReceipt? {
    if (!isValidPerimeterFlowDrawReceipt(receipt.identity, receipt)) {
      reset()
      return null
    }
    val prior = previous
    val contiguous = prior != null && prior.identity == receipt.identity &&
      receipt.frameId == prior.frameId + 1L && receipt.timestampNs > prior.timestampNs &&
      receipt.timestampNs - prior.timestampNs <= MAX_PERIMETER_FRAME_GAP_NS &&
      receipt.flowTimeSec > prior.flowTimeSec
    if (!contiguous) {
      first = receipt
      frameCount = 1
    } else {
      frameCount++
    }
    previous = receipt
    val start = first ?: return null
    val durationNs = receipt.timestampNs - start.timestampNs
    if (frameCount < minimumFrameCount || durationNs < minimumDurationNs) return null
    return PerimeterFlowSequenceReceipt(
      identity = receipt.identity,
      firstFrameId = start.frameId,
      lastFrameId = receipt.frameId,
      frameCount = frameCount,
      durationNs = durationNs,
      flowTimeStartSec = start.flowTimeSec,
      flowTimeEndSec = receipt.flowTimeSec,
      activeLayerIds = REQUIRED_PERIMETER_LAYERS + "L4",
      lastFrameTimestampNs = receipt.timestampNs,
    )
  }

  fun reset() {
    first = null
    previous = null
    frameCount = 0
  }

  companion object {
    const val MIN_CONTINUOUS_PERIMETER_FRAMES = 24
    const val MIN_CONTINUOUS_PERIMETER_DURATION_NS = 250_000_000L
    private const val MAX_PERIMETER_FRAME_GAP_NS = 750_000_000L
  }
}

private const val NO_GL_ERROR = 0
private const val CONTACT_RELEASE_PROGRESS = 0.999f
private const val MAX_PHOTO_CONTACT_ERROR_PX = 1.0f
private val REQUIRED_PERIMETER_LAYERS = setOf("L1", "L2", "L3")
