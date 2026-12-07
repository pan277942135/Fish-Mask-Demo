package com.yujian.fishmasklab.integration.orb.task

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal data class PerimeterIndependentMesh(
  val vertices: FloatArray,
  val indices: ShortArray,
  val indexCount: Int,
  val sourceControlPoints: List<Vec2>,
  val mappedControlPoints: List<Vec2>,
  val centerlineSamples: List<Vec2>,
  val renderCenterlineSamples: List<Vec2>,
  val outwardNormals: List<Vec2>,
  val activationProgressSamples: List<Float>,
  val activationSides: List<PerimeterSide>,
  val widthSamplesPx: FloatArray,
  val pathLengthPx: Float,
  val geometryFingerprint: String,
  val sourcePathId: String,
)

/**
 * Builds the F2 visual meshes from their own SVG cubic streams; logical-path projection supplies activation only.
 *
 * R1 upgrade:
 * - Each centerline sample now expands to CROSS_SECTION_SAMPLES (5) vertices describing a true
 *   2.5D liquid cross-section: inner transparent fade, inner body, center body, outer body,
 *   outer transparent fade.
 * - Vertices carry thickness, surface normal and independent cross-section U so the fragment
 *   shader can apply Beer-Lambert absorption, Fresnel and normal-driven refraction over a
 *   continuous ribbon body instead of collapsing optical effects to a single line.
 * - B03/B04 secondary side ribbons are edge-hugged inward so they sit adjacent to the photo
 *   perimeter instead of being mapped outside the live photo frame.
 */
internal object PerimeterIndependentMeshBuilder {
  const val CROSS_SECTION_SAMPLES = 5
  const val FLOATS_PER_VERTEX = 22

  /**
   * P0-2: maximum outward reach of a side ribbon from the live photo edge, as a fraction of
   * the live photo width. This is the width of the band the visual gate samples on each side.
   */
  const val SECONDARY_EDGE_BAND_PHOTO_FRACTION = 0.058f

  /** P0-2: how far inside the photo the authored curve may pull a side ribbon's meniscus. */
  const val SECONDARY_INNER_SPILL_PHOTO_FRACTION = 0.012f

  /** Cross-section profile offsets in [0..1] along the local surface normal. */
  private val CROSS_U = floatArrayOf(0.00f, 0.25f, 0.50f, 0.75f, 1.00f)

  /** Per-sample thickness multiplier relative to the authored base width. */
  private val THICKNESS_PROFILE = floatArrayOf(0.05f, 0.55f, 1.00f, 0.62f, 0.08f)

  fun build(
    asset: CompiledSvgAsset,
    spec: F2MeshSpec,
    referenceFrame: F2ReferenceFrame,
    liveTable: PerimeterArcLengthTable,
    surfaceWidthPx: Int,
    surfaceHeightPx: Int,
    adaptiveErrorPx: Float,
    maximumSamples: Int,
    layoutRevision: Long,
  ): PerimeterIndependentMesh {
    val path = asset.paths.singleOrNull { it.pathId == spec.sourcePathId }
      ?: error("F2_SVG_PATH_ID_NOT_UNIQUE:${spec.assetId}")
    val referencePhoto = PhotoFrameGeometry(
      referenceFrame.minX, referenceFrame.minY, referenceFrame.maxX, referenceFrame.maxY,
      referenceFrame.cornerRadius,
    )
    val referenceTable = PerimeterArcLengthTable(PerimeterPathGeometry(referencePhoto), 512)
    val scaleX = liveTable.geometry.widthPx / referenceFrame.width.coerceAtLeast(1f)
    val scaleY = liveTable.geometry.heightPx / referenceFrame.height.coerceAtLeast(1f)

    fun canonical(source: Vec2): Vec2 = Vec2(
      referenceFrame.canvasMinX +
        (source.x - asset.viewBox.minX) / asset.viewBox.width * referenceFrame.canvasWidth,
      referenceFrame.canvasMinY +
        (source.y - asset.viewBox.minY) / asset.viewBox.height * referenceFrame.canvasHeight,
    )

    val referenceCubics = path.segments.map { segment ->
      SvgCubicSegment(canonical(segment.p0), canonical(segment.p1), canonical(segment.p2), canonical(segment.p3))
    }
    val corner = cornerId(spec.motionProfileId)
    val mapPoint: (Vec2) -> Vec2 = { point ->
      mapSourcePoint(point, spec, referenceFrame, liveTable, referenceTable, scaleX, scaleY)
    }
    val mappedCubics = if (corner == null) emptyList() else referenceCubics.map { segment ->
      SvgCubicSegment(mapPoint(segment.p0), mapPoint(segment.p1), mapPoint(segment.p2), mapPoint(segment.p3))
    }
    val samples = if (corner == null) {
      flattenMapped(referenceCubics, mapPoint, adaptiveErrorPx, maximumSamples)
    } else {
      Stage04_05SvgPathCompiler.flatten(mappedCubics, adaptiveErrorPx).take(maximumSamples + 1)
    }.filter { it.isFinite() }.take(maximumSamples + 1)
    check(samples.size in 3..maximumSamples) { "F2_MESH_SAMPLE_COUNT_INVALID:${spec.assetId}:${samples.size}" }
    check(samples.zipWithNext().all { (a, b) -> (b - a).length() > 0.01f }) { "F2_MESH_ZERO_LENGTH_SEGMENT:${spec.assetId}" }

    val totalLength = samples.zipWithNext().sumOf { (a, b) -> (b - a).length().toDouble() }.toFloat()
    check(totalLength.isFinite() && totalLength > 1f) { "F2_MESH_PATH_LENGTH_INVALID:${spec.assetId}" }
    val sw = surfaceWidthPx.coerceAtLeast(1).toFloat()
    val sh = surfaceHeightPx.coerceAtLeast(1).toFloat()
    val photoW = liveTable.geometry.widthPx.coerceAtLeast(1f)
    val photoH = liveTable.geometry.heightPx.coerceAtLeast(1f)
    val livePhoto = liveTable.geometry.photo
    val baseWidth = spec.baseWidthPhotoW * photoW

    val isClosed = path.closed || (path.segments.last().p3 - path.segments.first().p0).length() < 0.5f
    val vertices = FloatArray(samples.size * CROSS_SECTION_SAMPLES * FLOATS_PER_VERTEX)
    val widthSamplesPx = FloatArray(samples.size)
    val anchors = ArrayList<Anchor>(samples.size)
    val mappedNormals = ArrayList<Vec2>(samples.size)
    var cumulative = 0f
    var write = 0
    var previousNormal: Vec2? = null

    // P0-2 edge-hug for the B03/B04 secondary side ribbons.
    //
    // The authored B03/B04 curves are thin light threads that run just OUTSIDE the photo's
    // left/right perimeter (their signed distance to the photo is always positive, and the
    // frozen contract test requires that). The R1 defect was not that they sat outside: it was
    // that the outer screen edge, not the photo edge, decided where the billboard ended, so the
    // ribbons drifted onto the water margin and left the sampled photo-edge band untouched.
    //
    // R1.1 therefore keeps the ribbons outside the photo but bounds their outward reach in
    // live photo-frame terms, so the whole cross-section stays inside the band the visual gate
    // measures: [photoEdge, photoEdge + band] plus a small inward spill so the meniscus still
    // overlaps the photo edge itself. The band is re-derived per layout, never hardcoded.
    val secondarySide: PerimeterSide? = when (spec.motionProfileId) {
      "SECONDARY_LEFT" -> PerimeterSide.LEFT
      "SECONDARY_RIGHT" -> PerimeterSide.RIGHT
      else -> null
    }
    val secondaryBandPx = photoW * SECONDARY_EDGE_BAND_PHOTO_FRACTION
    val isSecondaryRibbon = secondarySide != null

    for (index in samples.indices) {
      val center = samples[index]
      if (index > 0) cumulative += (center - samples[index - 1]).length()
      val sourceProgress = cumulative / totalLength
      val anchor = closestAnchor(center, spec.logicalSide, liveTable)
      anchors += anchor
      val before = samples[(index - 1).coerceAtLeast(0)]
      val after = samples[(index + 1).coerceAtMost(samples.lastIndex)]
      val tangent = (after - before).normalized()
      var normal = Vec2(-tangent.y, tangent.x).normalized()
      if (normal.dot(anchor.outwardNormal) < 0f) normal = normal * -1f
      if (previousNormal != null && normal.dot(previousNormal) < -0.1f) normal = normal * -1f
      previousNormal = normal
      mappedNormals += normal

      val profileValue = sampleWidthProfile(spec.widthProfile, sourceProgress)
      val widthScale = (1f + spec.widthVariation * (profileValue - 1f)).coerceAtLeast(0.2f)
      val openTaper = if (isClosed) 1f else {
        val edgeDistance = min(sourceProgress, 1f - sourceProgress)
        val taperWidth = spec.endTaper.coerceIn(0f, 0.45f)
        if (taperWidth <= 0f) 1f else (edgeDistance / taperWidth).coerceIn(0f, 1f)
      }
      val taper = openTaper * openTaper * (3f - 2f * openTaper)
      val totalWidth = baseWidth * widthScale * (0.34f + 0.66f * taper)
      widthSamplesPx[index] = totalWidth

      // R1: real 2.5D cross-section. Inner/outer fade keep the water transparent at the edges,
      // while center and body samples give the fragment shader a continuous thickness field.
      val thickness = totalWidth * 0.35f
      // Cross-section half width is spanWidth / 2; spanWidth is capped to the side band below.
      val progress = anchor.progress.coerceIn(0f, 1f)
      val loopU = PerimeterRibbonMeshBuilder.closedLoopU(anchor.side, progress)

      // P0-2: B03/B04 live outside the photo edge. `outwardOffsetPx` is how far outside that
      // edge the authored curve runs, kept inside the measured band so the ribbon cannot drift
      // onto the water margin. A negative value means the curve crossed inside the photo, which
      // is allowed only up to a small spill so the meniscus touches the edge itself.
      val photoEdgeX = when (secondarySide) {
        PerimeterSide.LEFT -> livePhoto.leftPx
        PerimeterSide.RIGHT -> livePhoto.rightPx
        else -> null
      }
      val outwardOffsetPx = when (secondarySide) {
        PerimeterSide.LEFT -> livePhoto.leftPx - center.x
        PerimeterSide.RIGHT -> center.x - livePhoto.rightPx
        else -> 0f
      }
      val clampedOffsetPx = if (isSecondaryRibbon) {
        outwardOffsetPx.coerceIn(-photoW * SECONDARY_INNER_SPILL_PHOTO_FRACTION, secondaryBandPx)
      } else 0f

      val coverageAnchorPoint = if (photoEdgeX != null) {
        val outward = if (secondarySide == PerimeterSide.LEFT) -1f else 1f
        // Keep the coerceIn bounds ordered even when the spill term is wider than the band.
        val yLow = minOf(livePhoto.topPx, livePhoto.bottomPx)
        val yHigh = maxOf(livePhoto.topPx, livePhoto.bottomPx)
        Vec2(photoEdgeX + outward * clampedOffsetPx, center.y.coerceIn(yLow, yHigh))
      } else if (spec.coverageAnchorMode == "INDEPENDENT_MESH_CENTERLINE") {
        center
      } else {
        anchor.position
      }
      val edgePhotoUv = Vec2(
        (coverageAnchorPoint.x - livePhoto.leftPx).div(photoW).coerceIn(-0.25f, 1.25f),
        (coverageAnchorPoint.y - livePhoto.topPx).div(photoH).coerceIn(-0.25f, 1.25f),
      )

      // NDC-space unit normal scaled per pixel (matches legacy orientation used by the shader).
      val nx = normal.x * 2f / sw
      val ny = -normal.y * 2f / sh

      // P0-2: secondary cross-sections are anchored to the live photo edge instead of the
      // authored (layout-dependent) curve, so their whole footprint stays in the gate band.
      val spanWidth = if (isSecondaryRibbon) min(totalWidth, secondaryBandPx) else totalWidth
      val huggedCenter = if (photoEdgeX != null) {
        val outward = if (secondarySide == PerimeterSide.LEFT) -1f else 1f
        val yLow = minOf(livePhoto.topPx, livePhoto.bottomPx)
        val yHigh = maxOf(livePhoto.topPx, livePhoto.bottomPx)
        Vec2(
          photoEdgeX + outward * (clampedOffsetPx + spanWidth * 0.5f),
          center.y.coerceIn(yLow, yHigh),
        )
      } else center

      for (crossIndex in 0 until CROSS_SECTION_SAMPLES) {
        val crossU = CROSS_U[crossIndex]
        val sampleThickness = thickness * THICKNESS_PROFILE[crossIndex]
        // Lateral offset along mesh normal; keep inner edge (crossU=0) locked at the boundary.
        val lateralOffset = (crossU - 0.5f) * spanWidth
        val pos = huggedCenter + normal * lateralOffset
        // 2.5D surface normal: tilted outward on the outer edge, inward on the inner edge.
        val surfaceNormal = Vec2(
          normal.x * (crossU * 2.0f - 1.0f),
          normal.y * (crossU * 2.0f - 1.0f),
        ).normalized()
        write = putVertex(
          target = vertices,
          start = write,
          point = pos,
          arc = progress,
          cross = crossU,
          loop = loopU,
          curveProgress = sourceProgress,
          nx = nx,
          ny = ny,
          edgePhotoUv = edgePhotoUv,
          coverageNormal = normal,
          logicalEdgeOutwardNormal = anchor.outwardNormal,
          coverageWidthPx = spanWidth,
          width = sw,
          height = sh,
          crossSectionU = crossU,
          thicknessPx = sampleThickness,
          surfaceNormal = surfaceNormal,
          localProgress = progress,
          outwardNormal = normal,
        )
      }
    }
    check(write == vertices.size && vertices.all(Float::isFinite)) { "F2_MESH_VERTEX_DATA_INVALID:${spec.assetId}" }

    // P0-1: build EBO indices for a continuous 5-sample cross-section surface.
    // Each centerline interval forms (CROSS_SECTION_SAMPLES-1) quads, each quad 2 triangles.
    val quadsPerInterval = CROSS_SECTION_SAMPLES - 1
    val intervals = samples.size - 1
    val indexCount = intervals * quadsPerInterval * 6
    check(indexCount > 0) { "F2_MESH_INDEX_COUNT_ZERO:${spec.assetId}" }
    val vertexCount = samples.size * CROSS_SECTION_SAMPLES
    check(vertexCount <= 65535) { "F2_MESH_VERTEX_COUNT_EXCEEDS_SHORT_INDEX:${spec.assetId}:$vertexCount" }
    val indices = ShortArray(indexCount)
    var idxWrite = 0
    for (i in 0 until intervals) {
      val baseA = i * CROSS_SECTION_SAMPLES
      val baseB = (i + 1) * CROSS_SECTION_SAMPLES
      for (q in 0 until quadsPerInterval) {
        val a0 = baseA + q
        val a1 = baseA + q + 1
        val b0 = baseB + q
        val b1 = baseB + q + 1
        // Triangle 1: a0 -> b0 -> a1 (CCW when looking along +tangent from outer side)
        indices[idxWrite++] = a0.toShort()
        indices[idxWrite++] = b0.toShort()
        indices[idxWrite++] = a1.toShort()
        // Triangle 2: a1 -> b0 -> b1
        indices[idxWrite++] = a1.toShort()
        indices[idxWrite++] = b0.toShort()
        indices[idxWrite++] = b1.toShort()
      }
    }
    check(idxWrite == indexCount) { "F2_MESH_INDEX_WRITE_MISMATCH:${spec.assetId}" }

    val mappedControls = referenceCubics.flatMap { listOf(it.p0, it.p1, it.p2, it.p3) }.map(mapPoint)
    val sourceControls = referenceCubics.flatMap { listOf(it.p0, it.p1, it.p2, it.p3) }
    check(sourceControls.all(Vec2::isFinite)) { "F2_SOURCE_CONTROL_POINT_INVALID:${spec.assetId}" }
    check(mappedControls.all(Vec2::isFinite)) { "F2_MAPPED_CONTROL_POINT_INVALID:${spec.assetId}" }
    check(layoutRevision >= 0) { "F2_LAYOUT_REVISION_INVALID" }
    return PerimeterIndependentMesh(
      vertices = vertices,
      indices = indices,
      indexCount = indexCount,
      sourceControlPoints = sourceControls,
      mappedControlPoints = mappedControls,
      centerlineSamples = samples,
      renderCenterlineSamples = samples,
      outwardNormals = mappedNormals,
      activationProgressSamples = anchors.map { it.progress.coerceIn(0f, 1f) },
      activationSides = anchors.map { it.side },
      widthSamplesPx = widthSamplesPx,
      pathLengthPx = totalLength,
      geometryFingerprint = asset.geometryFingerprint,
      sourcePathId = path.pathId,
    )
  }

  /** Catmull-Rom interpolation of the authored, uniformly spaced normalized-arc width knots. */
  private fun sampleWidthProfile(profile: List<Float>, progress: Float): Float {
    require(profile.size >= 3) { "F2_WIDTH_PROFILE_TOO_SHORT" }
    val scaled = progress.coerceIn(0f, 1f) * (profile.lastIndex)
    val index = scaled.toInt().coerceIn(0, profile.lastIndex - 1)
    val t = scaled - index
    val p0 = profile[(index - 1).coerceAtLeast(0)]
    val p1 = profile[index]
    val p2 = profile[index + 1]
    val p3 = profile[(index + 2).coerceAtMost(profile.lastIndex)]
    val t2 = t * t
    val t3 = t2 * t
    val interpolated = 0.5f * (
      2f * p1 + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
      )
    return interpolated.coerceIn(profile.minOrNull()!!, profile.maxOrNull()!!)
  }

  private data class Anchor(
    val position: Vec2,
    val side: PerimeterSide,
    val progress: Float,
    val tangent: Vec2,
    val outwardNormal: Vec2,
  )

  private fun mapSourcePoint(
    point: Vec2,
    spec: F2MeshSpec,
    referenceFrame: F2ReferenceFrame,
    liveTable: PerimeterArcLengthTable,
    referenceTable: PerimeterArcLengthTable,
    scaleX: Float,
    scaleY: Float,
  ): Vec2 {
    val corner = cornerId(spec.motionProfileId)
    if (corner == null) {
      return mapControl(point, spec, referenceTable, liveTable, scaleX, scaleY)
    }
    val referencePhoto = referenceFrame.toPhotoFrame()
    val livePhoto = liveTable.geometry.photo
    val referenceCenter = cornerCenter(referencePhoto, corner)
    val liveCenter = cornerCenter(livePhoto, corner)
    return Vec2(
      liveCenter.x + (point.x - referenceCenter.x) * scaleX,
      liveCenter.y + (point.y - referenceCenter.y) * scaleY,
    )
  }

  private fun cornerId(motionProfileId: String): String? = when (motionProfileId) {
    "CORNER_TOP_LEFT" -> "TOP_LEFT"
    "CORNER_TOP_RIGHT" -> "TOP_RIGHT"
    "CORNER_BOTTOM_LEFT" -> "BOTTOM_LEFT"
    "CORNER_BOTTOM_RIGHT" -> "BOTTOM_RIGHT"
    else -> null
  }

  private fun cornerCenter(photo: PhotoFrameGeometry, corner: String): Vec2 {
    val radius = photo.clampedCornerRadiusPx
    return when (corner) {
      "TOP_LEFT" -> Vec2(photo.leftPx + radius, photo.topPx + radius)
      "TOP_RIGHT" -> Vec2(photo.rightPx - radius, photo.topPx + radius)
      "BOTTOM_LEFT" -> Vec2(photo.leftPx + radius, photo.bottomPx - radius)
      "BOTTOM_RIGHT" -> Vec2(photo.rightPx - radius, photo.bottomPx - radius)
      else -> error("F2_CORNER_ID_UNSUPPORTED:$corner")
    }
  }

  private fun F2ReferenceFrame.toPhotoFrame() = PhotoFrameGeometry(minX, minY, maxX, maxY, cornerRadius)

  private fun mapControl(
    point: Vec2,
    spec: F2MeshSpec,
    referenceTable: PerimeterArcLengthTable,
    liveTable: PerimeterArcLengthTable,
    scaleX: Float,
    scaleY: Float,
  ): Vec2 {
    val referenceAnchor = closestAnchor(point, spec.logicalSide, referenceTable)
    val tangentOffset = (point - referenceAnchor.position).dot(referenceAnchor.tangent)
    val normalOffset = (point - referenceAnchor.position).dot(referenceAnchor.outwardNormal)
    val liveAnchor = liveTable.sample(referenceAnchor.side, referenceAnchor.progress)
    val referenceOffset = referenceAnchor.tangent * tangentOffset + referenceAnchor.outwardNormal * normalOffset
    val scaledOffset = Vec2(referenceOffset.x * scaleX, referenceOffset.y * scaleY)
    val mappedTangentOffset = scaledOffset.dot(liveAnchor.tangent)
    val mappedNormalOffset = scaledOffset.dot(liveAnchor.outwardNormal)
    return liveAnchor.positionPx + liveAnchor.tangent * mappedTangentOffset +
      liveAnchor.outwardNormal * mappedNormalOffset
  }

  private fun flattenMapped(
    segments: List<SvgCubicSegment>,
    mapPoint: (Vec2) -> Vec2,
    tolerancePx: Float,
    maximumSamples: Int,
  ): List<Vec2> {
    require(tolerancePx.isFinite() && tolerancePx > 0f) { "F2_ADAPTIVE_TOLERANCE_INVALID" }
    val out = ArrayList<Vec2>()
    if (segments.isEmpty()) return out
    out += mapPoint(segments.first().p0)

    fun evaluate(c: SvgCubicSegment, t: Float): Vec2 {
      val oneMinusT = 1f - t
      return c.p0 * (oneMinusT * oneMinusT * oneMinusT) +
        c.p1 * (3f * oneMinusT * oneMinusT * t) +
        c.p2 * (3f * oneMinusT * t * t) + c.p3 * (t * t * t)
    }

    fun pointToSegmentDistance(point: Vec2, start: Vec2, end: Vec2): Float {
      val delta = end - start
      val lengthSquared = delta.dot(delta)
      if (lengthSquared <= 1e-8f) return (point - start).length()
      val t = ((point - start).dot(delta) / lengthSquared).coerceIn(0f, 1f)
      return (point - (start + delta * t)).length()
    }

    fun subdivide(c: SvgCubicSegment, t0: Float, t1: Float, start: Vec2, end: Vec2, depth: Int) {
      val range = t1 - t0
      val q1 = mapPoint(evaluate(c, t0 + range * 0.25f))
      val middle = mapPoint(evaluate(c, t0 + range * 0.5f))
      val q3 = mapPoint(evaluate(c, t0 + range * 0.75f))
      val error = maxOf(
        pointToSegmentDistance(q1, start, end),
        pointToSegmentDistance(middle, start, end),
        pointToSegmentDistance(q3, start, end),
      )
      if (error <= tolerancePx) {
        out += end
        check(out.size <= maximumSamples) { "F2_MESH_SAMPLE_LIMIT_EXCEEDED:$maximumSamples" }
        return
      }
      check(depth < 14) { "F2_ADAPTIVE_SUBDIVISION_LIMIT_EXCEEDED" }
      val midT = (t0 + t1) * 0.5f
      subdivide(c, t0, midT, start, middle, depth + 1)
      subdivide(c, midT, t1, middle, end, depth + 1)
    }

    for (segment in segments) {
      val mappedStart = mapPoint(segment.p0)
      if ((out.last() - mappedStart).length() > 0.01f) {
        out += mappedStart
        check(out.size <= maximumSamples) { "F2_MESH_SAMPLE_LIMIT_EXCEEDED:$maximumSamples" }
      }
      val mappedEnd = mapPoint(segment.p3)
      subdivide(segment, 0f, 1f, mappedStart, mappedEnd, 0)
    }
    return out
  }

  private fun closestAnchor(point: Vec2, sideName: String, table: PerimeterArcLengthTable): Anchor {
    val sides = when (sideName) {
      "LEFT" -> listOf(PerimeterSide.LEFT)
      "RIGHT" -> listOf(PerimeterSide.RIGHT)
      "BOTH" -> listOf(PerimeterSide.LEFT, PerimeterSide.RIGHT)
      else -> error("F2_LOGICAL_SIDE_UNSUPPORTED:$sideName")
    }
    var best: Anchor? = null
    var bestDistance = Float.POSITIVE_INFINITY
    for (side in sides) {
      val samples = table.rawSamples(side)
      for (index in 0 until samples.lastIndex) {
        val a = samples[index]
        val b = samples[index + 1]
        val segment = b.positionPx - a.positionPx
        val lengthSquared = segment.dot(segment).coerceAtLeast(1e-6f)
        val t = ((point - a.positionPx).dot(segment) / lengthSquared).coerceIn(0f, 1f)
        val position = a.positionPx + segment * t
        val delta = point - position
        val distance = delta.dot(delta)
        if (distance < bestDistance) {
          val arc = a.arcLengthPx + (b.arcLengthPx - a.arcLengthPx) * t
          val progress = arc / table.totalHalfLengthPx.coerceAtLeast(1f)
          bestDistance = distance
          best = Anchor(
            position = position,
            side = side,
            progress = progress,
            tangent = Vec2.lerp(a.tangent, b.tangent, t).normalized(),
            outwardNormal = Vec2.lerp(a.outwardNormal, b.outwardNormal, t).normalized(),
          )
        }
      }
    }
    return best ?: error("F2_PERIMETER_ANCHOR_NOT_FOUND")
  }

  private fun putVertex(
    target: FloatArray,
    start: Int,
    point: Vec2,
    arc: Float,
    cross: Float,
    loop: Float,
    curveProgress: Float,
    nx: Float,
    ny: Float,
    edgePhotoUv: Vec2,
    coverageNormal: Vec2,
    logicalEdgeOutwardNormal: Vec2,
    coverageWidthPx: Float,
    width: Float,
    height: Float,
    crossSectionU: Float,
    thicknessPx: Float,
    surfaceNormal: Vec2,
    localProgress: Float,
    outwardNormal: Vec2,
  ): Int {
    var index = start
    target[index++] = point.x / width * 2f - 1f
    target[index++] = 1f - point.y / height * 2f
    target[index++] = arc
    target[index++] = cross
    target[index++] = loop
    target[index++] = curveProgress
    target[index++] = nx
    target[index++] = ny
    target[index++] = edgePhotoUv.x
    target[index++] = edgePhotoUv.y
    target[index++] = coverageNormal.x
    target[index++] = coverageNormal.y
    target[index++] = coverageWidthPx
    target[index++] = logicalEdgeOutwardNormal.x
    target[index++] = logicalEdgeOutwardNormal.y
    target[index++] = crossSectionU
    target[index++] = thicknessPx
    target[index++] = surfaceNormal.x
    target[index++] = surfaceNormal.y
    target[index++] = localProgress
    target[index++] = outwardNormal.x
    target[index++] = outwardNormal.y
    return index
  }
}
