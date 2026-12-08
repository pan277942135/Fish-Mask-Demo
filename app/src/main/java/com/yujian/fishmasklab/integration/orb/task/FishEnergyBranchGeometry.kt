package com.yujian.fishmasklab.integration.orb.task

import com.yujian.fishmasklab.domain.BoundaryTerminationReason
import com.yujian.fishmasklab.domain.ContourData
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import kotlin.math.max
import kotlin.math.min

data class FishEnergyBranchSnapshot(
  val photoGenerationId: Long,
  val sessionId: String,
  val contourIdentity: String,
  val branchId: String,
  val sourcePerimeterSide: PerimeterSide,
  val sourcePerimeterFraction: Float,
  val sourcePosition: Vec2,
  val targetContourIndex: Int,
  val targetContourPosition: Vec2,
  val curveControlPoints: List<Vec2>,
  val branchProgress: Float,
  val arrivalReached: Boolean,
  val frameTimestampNs: Long,
  val frameId: Long = 0L,
  val hostInstanceId: String = "unknown",
  val contextEpoch: Long = 0L,
  val taskId: Long = 0L,
  val layoutRevision: Long = 0L,
  val replayToken: Long = 0L,
  val targetSegmentIndex: Int = -1,
  val targetCurveT: Float = Float.NaN,
  val anchorErrorPx: Float = Float.NaN,
  val renderProgress: Float = branchProgress,
  val motionPhase: FishEnergyBranchMotionPhase =
    if (arrivalReached) FishEnergyBranchMotionPhase.ARRIVAL else FishEnergyBranchMotionPhase.EXTENDING,
) {
  val targetPositionPx: Vec2 get() = targetContourPosition
}

data class PerimeterActivationReceipt(
  val photoGenerationId: Long,
  val sessionId: String,
  val contextEpoch: Long,
  val layoutRevision: Long,
  val taskId: Long,
  val replayToken: Long,
  val leftActiveProgress: Float,
  val rightActiveProgress: Float,
  val taskEnergySnapshot: TaskEnergySnapshot,
  val drawStatus: String,
  val drawCalls: Int,
  val timestampNs: Long,
)

data class FishEnergyBranchDrawReceipt(
  val branchId: String,
  val contourIdentity: String,
  val hostInstanceId: String,
  val sessionId: String,
  val photoGenerationId: Long,
  val contextEpoch: Long,
  val layoutRevision: Long,
  val taskId: Long,
  val replayToken: Long,
  val drawTimestampNs: Long,
  val frameId: Long = 0L,
  val vertexCount: Int,
  val drawCalls: Int,
  val branchProgress: Float,
  val sourcePositionPx: Vec2,
  val targetPositionPx: Vec2,
  val anchorErrorPx: Float,
  val glError: Int,
  val arrivedAtRealAnchor: Boolean,
  val layerDrawCalls: Map<String, Int> = emptyMap(),
  val arrivalSparkDrawn: Boolean = false,
  val tessellationSegments: Int = 0,
  val receiptSchemaVersion: Int = 2,
  val motionPhase: FishEnergyBranchMotionPhase = FishEnergyBranchMotionPhase.EXTENDING,
  val renderProgress: Float = branchProgress,
  val dropletDrawCount: Int = 0,
)

/** Keeps the accepted arrival evidence stable while later frames render the local retract. */
internal class FishEnergyBranchArrivalReceiptLatch {
  private var accepted: FishEnergyBranchDrawReceipt? = null

  fun update(candidate: FishEnergyBranchDrawReceipt?): FishEnergyBranchDrawReceipt? {
    val isArrivalCandidate = candidate != null &&
      candidate.arrivedAtRealAnchor && candidate.arrivalSparkDrawn &&
      candidate.receiptSchemaVersion == 2 && candidate.motionPhase == FishEnergyBranchMotionPhase.ARRIVAL &&
      candidate.branchProgress >= 0.999f && candidate.renderProgress >= 0.999f &&
      candidate.anchorErrorPx.isFinite() && candidate.anchorErrorPx <= MAX_BRANCH_ANCHOR_ERROR_PX &&
      candidate.glError == NO_GL_ERROR && candidate.dropletDrawCount > 0
    if (isArrivalCandidate) accepted = candidate
    return accepted
  }

  fun clear() {
    accepted = null
  }
}

internal fun isValidFishEnergyBranchArrivalReceipt(
  receipt: FishEnergyBranchDrawReceipt?,
  hostInstanceId: String?,
  sessionId: String,
  contextEpoch: Long,
  photoGenerationId: Long,
  taskId: Long,
  layoutRevision: Long,
  replayToken: Long,
  contourIdentity: String?,
  contourTraceClosed: Boolean,
  branchModuleReady: Boolean,
): Boolean = receipt?.let {
  hostInstanceId != null && hostInstanceId.isNotBlank() && sessionId.isNotBlank() && branchModuleReady && contourTraceClosed &&
    it.branchId.isNotBlank() && it.contourIdentity.isNotBlank() &&
    it.hostInstanceId == hostInstanceId && it.sessionId == sessionId && it.contextEpoch == contextEpoch &&
    it.photoGenerationId == photoGenerationId && it.taskId == taskId &&
    it.layoutRevision == layoutRevision && it.replayToken == replayToken &&
    it.contourIdentity == contourIdentity && it.drawTimestampNs > 0L && it.frameId > 0L &&
    it.vertexCount > 0 && it.drawCalls > 0 && it.branchProgress >= 0.999f && it.branchProgress.isFinite() &&
    it.sourcePositionPx.isFinite() && it.targetPositionPx.isFinite() &&
    it.anchorErrorPx.isFinite() && it.anchorErrorPx <= MAX_BRANCH_ANCHOR_ERROR_PX &&
    it.glError == NO_GL_ERROR && it.arrivedAtRealAnchor && it.arrivalSparkDrawn &&
    it.receiptSchemaVersion == 2 && it.motionPhase == FishEnergyBranchMotionPhase.ARRIVAL &&
    it.renderProgress >= 0.999f && it.dropletDrawCount > 0 &&
    it.tessellationSegments > 0 && REQUIRED_FISH_BRANCH_LAYERS.all { layer -> (it.layerDrawCalls[layer] ?: 0) > 0 }
} == true

private const val MAX_BRANCH_ANCHOR_ERROR_PX = 0.5f
private const val NO_GL_ERROR = 0
// P1-2: include the middle energy_glow layer in the arrival receipt gate. Without this,
// a receipt that skipped the third layer still validated as a complete three-layer path,
// letting the soft glow silently disappear from the accepted visual record.
private val REQUIRED_FISH_BRANCH_LAYERS = setOf(
  "energy_glow", "water_trace", "gold_filament", "path_droplets", "arrival_spark",
)

/** The arrival gate remains accepted while that same branch plays its local retraction. */
internal fun resolveFishEnergyBranchGateStatus(
  proposedStatus: String,
  branchId: String?,
  acceptedArrivalBranchId: String?,
): String = if (
  !branchId.isNullOrBlank() && branchId == acceptedArrivalBranchId
) "REAL_BRANCH_ARRIVED" else proposedStatus

/** Derives a perimeter-to-mask branch exclusively from a quality-gated closed true contour. */
object FishEnergyBranchGeometry {
  private data class ActivePerimeterPoint(
    val side: PerimeterSide,
    val fraction: Float,
    val sample: PathSample,
  )

  fun create(
    layout: PhotoFrameGeometry,
    perimeter: PerimeterArcLengthTable,
    contour: ContourData,
    mapper: ImageCoordinateMapper,
    photoGenerationId: Long,
    contourIdentity: String,
    frameTimestampNs: Long,
    frameId: Long = 0L,
    sessionId: String = "",
    progress: Float = 0f,
    activeLeftProgress: Float = 1f,
    activeRightProgress: Float = 1f,
    hostInstanceId: String = "unknown",
    contextEpoch: Long = 0L,
    taskId: Long = 0L,
    layoutRevision: Long = 0L,
    replayToken: Long = 0L,
    preferredTargetPositionPx: Vec2? = null,
  ): FishEnergyBranchSnapshot? {
    if (!layout.isValid() || photoGenerationId <= 0L || contourIdentity.isBlank() ||
      !contour.traceClosed || contour.terminationReason != BoundaryTerminationReason.RETURNED_TO_START ||
      mapper.origWidth <= 0 || mapper.origHeight <= 0 || contour.simplifiedPoints.size < 3 ||
      contour.bezierSegments.isEmpty() ||
      frameTimestampNs <= 0L
    ) return null

    val transform = PhotoDisplayTransform.forFit(layout, mapper.origWidth, mapper.origHeight) ?: return null
    val curves = buildDisplayedCurves(contour, transform) ?: return null
    val sampledCurve = sampleCurves(curves)
    if (sampledCurve.size < 2) return null
    val leftLimit = activeLeftProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val rightLimit = activeRightProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    if (leftLimit <= 0f && rightLimit <= 0f) return null

    // Only points inside the current activation receipts can supply energy to a branch.
    val samplesPerSide = 220
    val activePerimeterPoints = ArrayList<ActivePerimeterPoint>(samplesPerSide * 2)
    for (side in PerimeterSide.entries) {
      val activeLimit = if (side == PerimeterSide.LEFT) leftLimit else rightLimit
      if (activeLimit <= 0f) continue
      val lastSampleIndex = kotlin.math.ceil(activeLimit * samplesPerSide).toInt()
      for (sampleIndex in 0..lastSampleIndex) {
        val fraction = (sampleIndex / samplesPerSide.toFloat()).coerceAtMost(activeLimit)
        activePerimeterPoints += ActivePerimeterPoint(side, fraction, perimeter.sample(side, fraction))
      }
    }

    // Candidate anchors always come from the closed production Bezier. When the scene Orb anchor
    // is available, prefer its nearest point on that contour so arrival follows the actual scene
    // geometry toward the body instead of selecting a same-height tip. This uses no fixed fish
    // coordinate or synthetic target. The bounded candidate set keeps this one-time GL setup cheap.
    val candidateStride = max(1, sampledCurve.size / MAX_BRANCH_ANCHOR_CANDIDATES)
    val contourCandidates = buildList {
      for (index in sampledCurve.indices step candidateStride) add(sampledCurve[index])
      if (lastOrNull() != sampledCurve.last()) add(sampledCurve.last())
    }
    val preferredTarget = preferredTargetPositionPx?.takeIf { it.isFinite() }
    val activePointsBySide = activePerimeterPoints.groupBy { it.side }
    fun activeSourceSide(target: Vec2): PerimeterSide =
      if (target.x <= (layout.leftPx + layout.rightPx) * 0.5f) PerimeterSide.RIGHT else PerimeterSide.LEFT
    fun activeSourcePool(target: Vec2): List<ActivePerimeterPoint> =
      if (preferredTarget == null) activePerimeterPoints
      else activePointsBySide[activeSourceSide(target)].orEmpty().ifEmpty { activePerimeterPoints }
    val minimumPreferredBranchPx = max(24f, layout.widthPx * MIN_PREFERRED_BRANCH_LENGTH_RATIO)
    val minimumPreferredLateralOffsetPx = max(16f, layout.widthPx * MIN_PREFERRED_BRANCH_LATERAL_RATIO)
    val minimumPreferredVerticalOffsetPx = max(16f, layout.widthPx * MIN_PREFERRED_BRANCH_VERTICAL_RATIO)
    val minimumFallbackBranchPx = max(24f, layout.widthPx * MIN_FALLBACK_BRANCH_LENGTH_RATIO)
    fun preferredSource(target: Vec2, requireAngledConnection: Boolean = false): ActivePerimeterPoint? {
      val sources = activeSourcePool(target)
      val clearlyAngledSources = sources.filter { source ->
        val dx = target.x - source.sample.positionPx.x
        val dy = target.y - source.sample.positionPx.y
        dx * dx + dy * dy >= minimumPreferredBranchPx * minimumPreferredBranchPx &&
          kotlin.math.abs(dx) >= minimumPreferredLateralOffsetPx &&
          kotlin.math.abs(dy) >= minimumPreferredVerticalOffsetPx
      }
      if (clearlyAngledSources.isNotEmpty()) {
        // Start from the active frontier opposite the real contour anchor. This retains the
        // Orb-proximal lower perimeter source while creating the diagonal, body-directed path
        // visible in the frozen reference instead of a nearly vertical beam on the fish's near side.
        val energyEntryPosition = preferredTarget ?: target
        return clearlyAngledSources.minWithOrNull(
          compareBy<ActivePerimeterPoint> { distanceSquared(energyEntryPosition, it.sample.positionPx) }
            .thenBy { distanceSquared(target, it.sample.positionPx) },
        )
      }
      if (requireAngledConnection) return null

      // Some real masks touch the photo's lower edge. If no source can provide the full visual
      // offset, retain the longest real active-side connection rather than silently choosing a
      // short point on the perimeter. This bounded fallback keeps small/edge-touching masks live.
      return sources
        .filter { distanceSquared(target, it.sample.positionPx) >= minimumFallbackBranchPx * minimumFallbackBranchPx }
        .maxWithOrNull(
          compareBy<ActivePerimeterPoint> {
            min(
              kotlin.math.abs(target.x - it.sample.positionPx.x),
              kotlin.math.abs(target.y - it.sample.positionPx.y),
            )
          }.thenBy { distanceSquared(target, it.sample.positionPx) },
        )
    }

    var requireAngledConnection = false
    val targetSeed = if (preferredTarget != null) {
      data class CandidateWithClearance(val sample: CurveSample, val clearanceSquared: Float)

      fun candidatesWithSource(requireAngled: Boolean): List<CandidateWithClearance> = contourCandidates.mapNotNull { candidate ->
        if (preferredSource(candidate.point, requireAngledConnection = requireAngled) == null) return@mapNotNull null
        val nearestActiveDistanceSquared = activeSourcePool(candidate.point).minOfOrNull { activePoint ->
          distanceSquared(candidate.point, activePoint.sample.positionPx)
        } ?: return@mapNotNull null
        CandidateWithClearance(candidate, nearestActiveDistanceSquared)
      }

      // Aim into the widest real part of the detected fish silhouette instead of stopping at the
      // contour tip nearest the Orb. The score is clearance from the receipt-active perimeter,
      // with Orb proximity used only to break equal-clearance ties. This keeps the anchor on the
      // closed production Bezier and makes the stream traverse visible photo area without fixed
      // fish coordinates or synthetic geometry.
      val stronglyAngledCandidates = candidatesWithSource(requireAngled = true)
      val candidates = stronglyAngledCandidates.ifEmpty { candidatesWithSource(requireAngled = false) }
      requireAngledConnection = stronglyAngledCandidates.isNotEmpty()
      candidates
        .minWithOrNull(
          compareByDescending<CandidateWithClearance> { it.clearanceSquared }
            .thenBy { distanceSquared(it.sample.point, preferredTarget) },
        )
        ?.sample?.point
        ?: return null
    } else {
      // Keep a clearance-based fallback for callers without a scene Orb anchor. It avoids the
      // short nearest-head stub that originally hid the branch on portrait fish photos.
      var deepestContourSample: CurveSample? = null
      var maximumClearanceSquared = -1f
      for (candidate in contourCandidates) {
        var nearestActiveDistanceSquared = Float.POSITIVE_INFINITY
        for (activePoint in activePerimeterPoints) {
          nearestActiveDistanceSquared = min(
            nearestActiveDistanceSquared,
            distanceSquared(candidate.point, activePoint.sample.positionPx),
          )
        }
        if (nearestActiveDistanceSquared > maximumClearanceSquared) {
          maximumClearanceSquared = nearestActiveDistanceSquared
          deepestContourSample = candidate
        }
      }
      deepestContourSample?.point ?: return null
    }
    val closest = closestPointOnCurves(targetSeed, curves, sampledCurve) ?: return null
    val activeSource = if (preferredTarget != null) {
      preferredSource(closest.position, requireAngledConnection = requireAngledConnection)
    } else {
      activePerimeterPoints.minByOrNull { distanceSquared(it.sample.positionPx, closest.position) }
    } ?: return null
    val sourceSample = activeSource.sample
    val source = sourceSample.positionPx
    val bestSide = activeSource.side
    val bestFraction = activeSource.fraction
    val targetIndex = closest.segmentIndex
    val target = closest.position
    val distance = (target - source).length()
    if (!distance.isFinite() || distance < 1f || !target.isFinite() ||
      target.x !in layout.leftPx..layout.rightPx || target.y !in layout.topPx..layout.bottomPx
    ) return null

    val inset = max(1f, min(distance * 0.28f, min(layout.widthPx, layout.heightPx) * 0.18f))
    val chord = (target - source).normalized()
    val chordNormal = Vec2(-chord.y, chord.x)
    val inwardSweep = if (bestSide == PerimeterSide.RIGHT) -1f else 1f
    val lateralBendPx = min(distance * 0.50f, layout.widthPx * 0.30f)
    val c1 = clampInside(
      source + sourceSample.outwardNormal * -inset + chordNormal * (lateralBendPx * inwardSweep),
      layout,
    )
    val tangent = curves[targetIndex].tangent(closest.t).normalized()
    val c2 = clampInside(target - tangent * max(1f, min(distance * 0.18f, 72f)), layout)
    val controls = listOf(source, c1, c2, target)
    if (controls.any { !it.isFinite() || it.x < layout.leftPx - 0.01f || it.x > layout.rightPx + 0.01f || it.y < layout.topPx - 0.01f || it.y > layout.bottomPx + 0.01f }) return null

    val p = progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    return FishEnergyBranchSnapshot(
      photoGenerationId = photoGenerationId,
      sessionId = sessionId,
      contourIdentity = contourIdentity,
      branchId = "$photoGenerationId:$contourIdentity:perimeter-${bestSide.name.lowercase()}-${"%.4f".format(java.util.Locale.US, bestFraction)}",
      sourcePerimeterSide = bestSide,
      sourcePerimeterFraction = bestFraction,
      sourcePosition = source,
      targetContourIndex = targetIndex,
      targetContourPosition = target,
      curveControlPoints = controls,
      branchProgress = p,
      arrivalReached = p >= 1f,
      frameTimestampNs = frameTimestampNs,
      frameId = frameId,
      hostInstanceId = hostInstanceId,
      contextEpoch = contextEpoch,
      taskId = taskId,
      layoutRevision = layoutRevision,
      replayToken = replayToken,
      targetSegmentIndex = closest.segmentIndex,
      targetCurveT = closest.t,
      // target is computed by evaluating this exact curve at targetCurveT; this value records
      // the numerical residual of that evaluation, not a GPU pixel-coverage measurement.
      anchorErrorPx = (curves[targetIndex].evaluate(closest.t) - target).length(),
    )
  }

  fun cubic(points: List<Vec2>, t: Float): Vec2? {
    if (points.size != 4 || !t.isFinite()) return null
    val u = t.coerceIn(0f, 1f)
    val inv = 1f - u
    return points[0] * (inv * inv * inv) +
      points[1] * (3f * inv * inv * u) +
      points[2] * (3f * inv * u * u) +
      points[3] * (u * u * u)
  }

  private data class DisplayedBezier(
    val start: Vec2,
    val control1: Vec2,
    val control2: Vec2,
    val end: Vec2,
  ) {
    fun evaluate(t: Float): Vec2 {
      val u = t.coerceIn(0f, 1f)
      val inv = 1f - u
      return start * (inv * inv * inv) +
        control1 * (3f * inv * inv * u) +
        control2 * (3f * inv * u * u) +
        end * (u * u * u)
    }

    fun tangent(t: Float): Vec2 {
      val u = t.coerceIn(0f, 1f)
      val a = (control1 - start) * (3f * (1f - u) * (1f - u))
      val b = (control2 - control1) * (6f * (1f - u) * u)
      val c = (end - control2) * (3f * u * u)
      return a + b + c
    }
  }

  private data class CurveSample(val segmentIndex: Int, val t: Float, val point: Vec2)
  private data class ClosestCurvePoint(val segmentIndex: Int, val t: Float, val position: Vec2)

  private fun buildDisplayedCurves(
    contour: ContourData,
    transform: PhotoDisplayTransform,
  ): List<DisplayedBezier>? {
    val start = contour.startPoint
    if (!start.x.isFinite() || !start.y.isFinite()) return null
    var segmentStart = transform.originalToSurface(Vec2(start.x, start.y))
    val curves = ArrayList<DisplayedBezier>(contour.bezierSegments.size + 1)
    for (segment in contour.bezierSegments) {
      val sourcePoints = listOf(
        Vec2(segment.cp1x, segment.cp1y),
        Vec2(segment.cp2x, segment.cp2y),
        Vec2(segment.endX, segment.endY),
      )
      if (sourcePoints.any { !it.isFinite() }) return null
      val curve = DisplayedBezier(
        start = segmentStart,
        control1 = transform.originalToSurface(sourcePoints[0]),
        control2 = transform.originalToSurface(sourcePoints[1]),
        end = transform.originalToSurface(sourcePoints[2]),
      )
      if (listOf(curve.start, curve.control1, curve.control2, curve.end).any { !it.isFinite() }) return null
      curves += curve
      segmentStart = curve.end
    }

    // FishContourGlowCanvas closes its Path after the listed cubic segments. Match Path.close()
    // exactly when a producer returns a final endpoint that is not already the start point.
    val displayedStart = transform.originalToSurface(Vec2(start.x, start.y))
    if ((segmentStart - displayedStart).length() > 1e-4f) {
      val delta = displayedStart - segmentStart
      curves += DisplayedBezier(
        start = segmentStart,
        control1 = segmentStart + delta * (1f / 3f),
        control2 = segmentStart + delta * (2f / 3f),
        end = displayedStart,
      )
    }
    return curves.takeIf { it.isNotEmpty() }
  }

  private fun sampleCurves(curves: List<DisplayedBezier>): List<CurveSample> {
    val result = ArrayList<CurveSample>(curves.size * CURVE_SAMPLES_PER_SEGMENT)
    for ((segmentIndex, curve) in curves.withIndex()) {
      for (step in 0..CURVE_SAMPLES_PER_SEGMENT) {
        val t = step / CURVE_SAMPLES_PER_SEGMENT.toFloat()
        val point = curve.evaluate(t)
        if (!point.isFinite()) return emptyList()
        if (result.lastOrNull()?.point != point) result += CurveSample(segmentIndex, t, point)
      }
    }
    return result
  }

  private fun closestPointOnCurves(
    point: Vec2,
    curves: List<DisplayedBezier>,
    samples: List<CurveSample>,
  ): ClosestCurvePoint? {
    val nearest = samples.minByOrNull { distanceSquared(it.point, point) } ?: return null
    val segment = curves.getOrNull(nearest.segmentIndex) ?: return null
    val halfStep = 1f / CURVE_SAMPLES_PER_SEGMENT
    var low = (nearest.t - halfStep).coerceAtLeast(0f)
    var high = (nearest.t + halfStep).coerceAtMost(1f)
    // Golden-section refinement narrows the nearest point on the actual cubic, instead of using
    // the sampled chord or a simplified contour vertex as the branch endpoint.
    repeat(32) {
      val left = low + (high - low) * GOLDEN_SECTION_LEFT
      val right = low + (high - low) * GOLDEN_SECTION_RIGHT
      if (distanceSquared(segment.evaluate(left), point) <= distanceSquared(segment.evaluate(right), point)) {
        high = right
      } else {
        low = left
      }
    }
    val t = ((low + high) * 0.5f).coerceIn(0f, 1f)
    val target = segment.evaluate(t)
    if (!target.isFinite()) return null
    return ClosestCurvePoint(nearest.segmentIndex, t, target)
  }

  private fun distanceSquared(a: Vec2, b: Vec2): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
  }

  private fun clampInside(point: Vec2, rect: PhotoFrameGeometry): Vec2 = Vec2(
    point.x.coerceIn(rect.leftPx + 0.5f, rect.rightPx - 0.5f),
    point.y.coerceIn(rect.topPx + 0.5f, rect.bottomPx - 0.5f),
  )

  private const val CURVE_SAMPLES_PER_SEGMENT = 32
  private const val MAX_BRANCH_ANCHOR_CANDIDATES = 320
  private const val MIN_PREFERRED_BRANCH_LENGTH_RATIO = 0.28f
  private const val MIN_PREFERRED_BRANCH_LATERAL_RATIO = 0.20f
  private const val MIN_PREFERRED_BRANCH_VERTICAL_RATIO = 0.24f
  private const val MIN_FALLBACK_BRANCH_LENGTH_RATIO = 0.12f
  private const val GOLDEN_SECTION_LEFT = 0.38196602f
  private const val GOLDEN_SECTION_RIGHT = 0.618034f
}

/** One ContentScale.Fit mapping shared by the GL photo frame and Bezier branch geometry. */
class PhotoDisplayTransform private constructor(
  val leftPx: Float,
  val topPx: Float,
  val scale: Float,
) {
  fun originalToSurface(point: Vec2): Vec2 = Vec2(leftPx + point.x * scale, topPx + point.y * scale)

  companion object {
    fun forFit(frame: PhotoFrameGeometry, originalWidth: Int, originalHeight: Int): PhotoDisplayTransform? {
      if (!frame.isValid() || originalWidth <= 0 || originalHeight <= 0) return null
      val scale = min(frame.widthPx / originalWidth.toFloat(), frame.heightPx / originalHeight.toFloat())
      if (!scale.isFinite() || scale <= 0f) return null
      val width = originalWidth * scale
      val height = originalHeight * scale
      return PhotoDisplayTransform(
        leftPx = frame.leftPx + (frame.widthPx - width) * 0.5f,
        topPx = frame.topPx + (frame.heightPx - height) * 0.5f,
        scale = scale,
      )
    }
  }
}
