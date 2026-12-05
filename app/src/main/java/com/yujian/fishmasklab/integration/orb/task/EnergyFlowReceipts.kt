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
  val photoDrawFrameId: Long,
  val perimeterDrawFrameId: Long,
  val frameId: Long,
  val photoTargetPx: Vec2,
  val streamEndpointPx: Vec2,
  val endpointErrorPx: Float,
  val releaseProgress: Float,
  val contactEventObserved: Boolean,
  val perimeterContactHighlightCount: Int,
  val perimeterContactDrawCalls: Int,
  val refractionSnapshot: PhotoRefractionSnapshotReceipt,
  val vertexCount: Int,
  val drawCalls: Int,
  val timestampNs: Long,
  val glError: Int,
)

data class PhotoRefractionSnapshotReceipt(
  val identity: OrbReceiptIdentity,
  val frameId: Long,
  val sourcePhotoDrawFrameId: Long,
  val sourceFramebufferId: Int,
  val textureId: Int,
  val framebufferId: Int,
  val widthPx: Int,
  val heightPx: Int,
  val timestampNs: Long,
  val framebufferComplete: Boolean,
  val textureValid: Boolean,
  val framebufferValid: Boolean,
  val glError: Int,
)

internal fun isValidPhotoRefractionSnapshotReceipt(
  currentIdentity: OrbReceiptIdentity,
  photoDrawReceipt: PhotoDrawReceipt?,
  receipt: PhotoRefractionSnapshotReceipt?,
): Boolean = receipt?.let { snapshot ->
  photoDrawReceipt != null && photoDrawReceipt.isValidFor(currentIdentity) &&
    snapshot.identity == currentIdentity && snapshot.frameId > 0L && snapshot.frameId == photoDrawReceipt.frameId &&
    snapshot.sourcePhotoDrawFrameId == photoDrawReceipt.frameId && snapshot.sourceFramebufferId == 0 &&
    snapshot.textureId > 0 && snapshot.framebufferId > 0 && snapshot.widthPx > 0 && snapshot.heightPx > 0 &&
    snapshot.timestampNs > photoDrawReceipt.timestampNs && snapshot.framebufferComplete &&
    snapshot.textureValid && snapshot.framebufferValid && snapshot.glError == NO_GL_ERROR
} == true

internal fun isValidPhotoEnergyContactReceipt(
  currentIdentity: OrbReceiptIdentity,
  energyOutputReceipt: OrbEnergyOutputReceipt?,
  photoDrawReceipt: PhotoDrawReceipt?,
  receipt: PhotoEnergyContactReceipt?,
): Boolean = receipt?.let { contact ->
  isValidOrbEnergyOutputReceipt(currentIdentity, energyOutputReceipt) &&
    energyOutputReceipt != null && photoDrawReceipt != null && contact.identity == currentIdentity &&
    isValidPhotoRefractionSnapshotReceipt(currentIdentity, photoDrawReceipt, contact.refractionSnapshot) &&
    contact.energyOutputTimestampNs == energyOutputReceipt.timestampNs && contact.frameId >= energyOutputReceipt.energyFrameId &&
    contact.frameId == photoDrawReceipt.frameId && contact.photoDrawFrameId == photoDrawReceipt.frameId &&
    contact.perimeterDrawFrameId == contact.frameId && contact.refractionSnapshot.frameId == contact.frameId &&
    contact.photoTargetPx.x == energyOutputReceipt.photoTargetPx.x &&
    contact.photoTargetPx.y == energyOutputReceipt.photoTargetPx.y && contact.timestampNs > energyOutputReceipt.timestampNs &&
    contact.frameId > 0L &&
    contact.photoTargetPx.isFinite() && contact.streamEndpointPx.isFinite() && contact.endpointErrorPx.isFinite() &&
    contact.endpointErrorPx <= MAX_PHOTO_CONTACT_ERROR_PX && contact.releaseProgress >= CONTACT_RELEASE_PROGRESS &&
    contact.contactEventObserved && contact.perimeterContactHighlightCount > 0 && contact.perimeterContactDrawCalls > 0 &&
    contact.vertexCount > 0 && contact.drawCalls >= contact.perimeterContactDrawCalls &&
    contact.timestampNs > contact.refractionSnapshot.timestampNs && contact.glError == NO_GL_ERROR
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
  val coverageComplete: Boolean = false,
  val independentMeshIds: Set<String> = emptySet(),
  val geometryFingerprints: Map<String, String> = emptyMap(),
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
    (!it.coverageComplete || (it.independentMeshIds == REQUIRED_F2_MESH_IDS &&
      it.geometryFingerprints.keys == REQUIRED_F2_MESH_IDS && it.geometryFingerprints.values.all { value -> value.isNotBlank() })) &&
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

internal fun isValidPerimeterFlowSequenceReceipt(
  currentIdentity: OrbReceiptIdentity,
  receipt: PerimeterFlowSequenceReceipt?,
): Boolean = receipt?.let {
  it.identity == currentIdentity &&
    it.firstFrameId > 0L && it.lastFrameId >= it.firstFrameId &&
    it.lastFrameId - it.firstFrameId + 1L >= PerimeterFlowSequenceTracker.MIN_CONTINUOUS_PERIMETER_FRAMES &&
    it.frameCount >= PerimeterFlowSequenceTracker.MIN_CONTINUOUS_PERIMETER_FRAMES &&
    it.durationNs >= PerimeterFlowSequenceTracker.MIN_CONTINUOUS_PERIMETER_DURATION_NS &&
    it.flowTimeStartSec.isFinite() && it.flowTimeEndSec.isFinite() && it.flowTimeEndSec > it.flowTimeStartSec &&
    it.lastFrameTimestampNs > 0L && it.activeLayerIds.containsAll(REQUIRED_PERIMETER_LAYERS + "L4")
} == true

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

/** Keeps the latest accepted full-cover interval as a durable branch trigger for its receipt identity. */
internal class PerimeterFlowSequenceReceiptLatch {
  private var acceptedReceipt: PerimeterFlowSequenceReceipt? = null

  fun observe(
    currentIdentity: OrbReceiptIdentity,
    candidate: PerimeterFlowSequenceReceipt?,
  ): PerimeterFlowSequenceReceipt? {
    acceptedReceipt = acceptedReceipt?.takeIf {
      isValidPerimeterFlowSequenceReceipt(currentIdentity, it)
    }
    if (candidate != null && isValidPerimeterFlowSequenceReceipt(currentIdentity, candidate)) {
      acceptedReceipt = candidate
    }
    return acceptedReceipt
  }

  fun currentFor(currentIdentity: OrbReceiptIdentity): PerimeterFlowSequenceReceipt? =
    acceptedReceipt?.takeIf { isValidPerimeterFlowSequenceReceipt(currentIdentity, it) }

  fun reset() {
    acceptedReceipt = null
  }
}

private const val NO_GL_ERROR = 0
private const val CONTACT_RELEASE_PROGRESS = 0.999f
private const val MAX_PHOTO_CONTACT_ERROR_PX = 1.0f
private val REQUIRED_PERIMETER_LAYERS = setOf("L1", "L2", "L3")
private val REQUIRED_F2_MESH_IDS = (2..10).mapTo(linkedSetOf()) { "B" + it.toString().padStart(2, '0') }
