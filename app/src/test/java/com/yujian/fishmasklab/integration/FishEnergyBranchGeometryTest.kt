package com.yujian.fishmasklab.integration

import com.yujian.fishmasklab.domain.BoundaryTerminationReason
import com.yujian.fishmasklab.domain.CubicBezierSegment
import com.yujian.fishmasklab.domain.ContourData
import com.yujian.fishmasklab.domain.ContourPoint
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchGeometry
import com.yujian.fishmasklab.integration.orb.task.PerimeterArcLengthTable
import com.yujian.fishmasklab.integration.orb.task.PerimeterPathGeometry
import com.yujian.fishmasklab.integration.orb.task.PerimeterSide
import com.yujian.fishmasklab.integration.orb.task.PhotoFrameGeometry
import com.yujian.fishmasklab.integration.orb.task.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FishEnergyBranchGeometryTest {
  private val photo = PhotoFrameGeometry(0f, 0f, 400f, 200f, 18f)
  private val perimeter = PerimeterArcLengthTable(PerimeterPathGeometry(photo))
  private val mapper = ImageCoordinateMapper.create(1000, 500)

  @Test
  fun `branch uses a deep true contour anchor instead of collapsing at a nearby contour tip`() {
    val contour = contour(
      listOf(
        ContourPoint(930f, 180f), ContourPoint(970f, 180f),
        ContourPoint(970f, 230f), ContourPoint(930f, 230f),
      ),
    )

    val branch = FishEnergyBranchGeometry.create(
      layout = photo,
      perimeter = perimeter,
      contour = contour,
      mapper = mapper,
      photoGenerationId = 7L,
      contourIdentity = "7:mask-1",
      frameTimestampNs = 10L,
    )

    assertNotNull(branch)
    assertTrue((branch!!.targetPositionPx - branch.sourcePosition).length() >= 27f)
    val targetSegment = contour.bezierSegments[branch.targetSegmentIndex]
    val exactOriginalX = cubicX(
      segmentStart(contour, branch.targetSegmentIndex).x,
      targetSegment.cp1x,
      targetSegment.cp2x,
      targetSegment.endX,
      branch.targetCurveT,
    )
    val exactOriginalY = cubicY(
      segmentStart(contour, branch.targetSegmentIndex).y,
      targetSegment.cp1y,
      targetSegment.cp2y,
      targetSegment.endY,
      branch.targetCurveT,
    )
    assertTrue(kotlin.math.hypot(
      branch.targetPositionPx.x - exactOriginalX * 0.4f,
      branch.targetPositionPx.y - exactOriginalY * 0.4f,
    ) <= 0.5f)
    assertTrue(branch.anchorErrorPx <= 0.5f)
    assertEquals(4, branch.curveControlPoints.size)
    assertTrue(branch.curveControlPoints.all { it.x in photo.leftPx..photo.rightPx && it.y in photo.topPx..photo.bottomPx })
    assertEquals(branch.targetContourPosition, FishEnergyBranchGeometry.cubic(branch.curveControlPoints, 1f))
  }

  @Test
  fun `scene Orb preference selects a real body anchor with opposite-side diagonal curvature`() {
    val tallPhoto = PhotoFrameGeometry(0f, 0f, 400f, 300f, 18f)
    val tallPerimeter = PerimeterArcLengthTable(PerimeterPathGeometry(tallPhoto))
    val uprightFishContour = contour(
      listOf(
        ContourPoint(500f, 40f), ContourPoint(600f, 80f),
        ContourPoint(560f, 380f), ContourPoint(530f, 460f),
        ContourPoint(440f, 380f), ContourPoint(400f, 80f),
      ),
    )

    val branch = FishEnergyBranchGeometry.create(
      layout = tallPhoto,
      perimeter = tallPerimeter,
      contour = uprightFishContour,
      mapper = mapper,
      photoGenerationId = 9L,
      contourIdentity = "9:orb-directed-mask",
      frameTimestampNs = 20L,
      preferredTargetPositionPx = Vec2(200f, 280f),
    )

    assertNotNull(branch)
    assertTrue(
      "Anchor should reach the true body contour instead of the lower tip; target=${branch!!.targetPositionPx}",
      branch.targetPositionPx.y in 100f..220f,
    )
    val expectedOppositeSide = if (branch.targetPositionPx.x <= tallPhoto.centerX) {
      PerimeterSide.RIGHT
    } else {
      PerimeterSide.LEFT
    }
    assertEquals(expectedOppositeSide, branch.sourcePerimeterSide)
    assertTrue((branch.targetPositionPx - branch.sourcePosition).length() >= tallPhoto.widthPx * 0.28f)
    assertTrue(kotlin.math.abs(branch.targetPositionPx.x - branch.sourcePosition.x) >= tallPhoto.widthPx * 0.20f)
    assertTrue(kotlin.math.abs(branch.targetPositionPx.y - branch.sourcePosition.y) >= tallPhoto.widthPx * 0.24f)
    assertTrue("The source should follow the Orb-fed lower perimeter frontier", branch.sourcePosition.y > branch.targetPositionPx.y)
    val curveMidpoint = FishEnergyBranchGeometry.cubic(branch.curveControlPoints, 0.5f)!!
    val chordMidpoint = (branch.sourcePosition + branch.targetPositionPx) * 0.5f
    val bendRatio = (curveMidpoint - chordMidpoint).length() / tallPhoto.widthPx
    assertTrue(
      "The real Bezier must bow visibly toward the fish body: bendRatio=$bendRatio controls=${branch.curveControlPoints}",
      bendRatio >= 0.08f,
    )
    assertTrue(branch.anchorErrorPx <= 0.5f)
    assertEquals(branch.targetContourPosition, FishEnergyBranchGeometry.cubic(branch.curveControlPoints, 1f))
  }

  @Test
  fun `open or non-finite contours fail closed`() {
    val open = contour(listOf(ContourPoint(100f, 100f), ContourPoint(120f, 100f), ContourPoint(110f, 120f)))
      .copy(traceClosed = false, terminationReason = BoundaryTerminationReason.MAX_STEPS)
    assertNull(FishEnergyBranchGeometry.create(photo, perimeter, open, mapper, 1L, "open", 1L))

    val invalid = contour(listOf(ContourPoint(Float.NaN, 100f), ContourPoint(120f, 100f), ContourPoint(110f, 120f)))
    assertNull(FishEnergyBranchGeometry.create(photo, perimeter, invalid, mapper, 1L, "invalid", 1L))
  }

  @Test
  fun `perimeter activation receipt bounds source to actually active side`() {
    val contour = contour(
      listOf(
        ContourPoint(930f, 180f), ContourPoint(970f, 180f),
        ContourPoint(970f, 230f), ContourPoint(930f, 230f),
      ),
    )
    assertNull(
      FishEnergyBranchGeometry.create(
        photo, perimeter, contour, mapper, 7L, "7:mask-1", 10L,
        activeLeftProgress = 0f,
        activeRightProgress = 0f,
      ),
    )
    val leftOnly = FishEnergyBranchGeometry.create(
      photo, perimeter, contour, mapper, 7L, "7:mask-1", 10L,
      activeLeftProgress = 0.35f,
      activeRightProgress = 0f,
    )
    assertNotNull(leftOnly)
    assertEquals(PerimeterSide.LEFT, leftOnly!!.sourcePerimeterSide)
    assertTrue(leftOnly.sourcePerimeterFraction <= 0.35f)

    val rightOnly = FishEnergyBranchGeometry.create(
      photo, perimeter, contour, mapper, 7L, "7:mask-1", 10L,
      activeLeftProgress = 0f,
      activeRightProgress = 0.35f,
    )
    assertNotNull(rightOnly)
    assertEquals(PerimeterSide.RIGHT, rightOnly!!.sourcePerimeterSide)
    assertTrue(rightOnly.sourcePerimeterFraction <= 0.35f)
  }

  @Test
  fun `fit transform preserves portrait aspect ratio inside landscape photo frame`() {
    val portraitMapper = ImageCoordinateMapper.create(500, 1000)
    val portrait = contour(
      listOf(
        ContourPoint(400f, 400f), ContourPoint(450f, 400f),
        ContourPoint(450f, 600f), ContourPoint(400f, 600f),
      ),
    )
    val branch = FishEnergyBranchGeometry.create(
      layout = photo,
      perimeter = perimeter,
      contour = portrait,
      mapper = portraitMapper,
      photoGenerationId = 2L,
      contourIdentity = "portrait-mask",
      frameTimestampNs = 11L,
    )
    assertNotNull(branch)
    val transform = com.yujian.fishmasklab.integration.orb.task.PhotoDisplayTransform
      .forFit(photo, portraitMapper.origWidth, portraitMapper.origHeight)!!
    assertEquals(150f, transform.originalToSurface(
      com.yujian.fishmasklab.integration.orb.task.Vec2(0f, 0f),
    ).x, 0.01f)
    assertEquals(250f, transform.originalToSurface(
      com.yujian.fishmasklab.integration.orb.task.Vec2(500f, 1000f),
    ).x, 0.01f)
    assertTrue(branch!!.targetPositionPx.x in 150f..250f)
  }

  @Test
  fun `curved Bezier anchor is evaluated on the displayed cubic within half a pixel`() {
    val base = contour(
      listOf(
        ContourPoint(880f, 160f), ContourPoint(970f, 170f),
        ContourPoint(960f, 270f), ContourPoint(890f, 260f),
      ),
    )
    val curves = base.bezierSegments.toMutableList()
    curves[0] = curves[0].copy(cp1x = 910f, cp1y = 80f, cp2x = 960f, cp2y = 120f)
    val contour = base.copy(bezierSegments = curves)
    val branch = FishEnergyBranchGeometry.create(
      photo, perimeter, contour, mapper, 3L, "curved-mask", 12L,
    )
    assertNotNull(branch)
    val curve = contour.bezierSegments[branch!!.targetSegmentIndex]
    val segmentStart = if (branch.targetSegmentIndex == 0) contour.startPoint else {
      val previous = contour.bezierSegments[branch.targetSegmentIndex - 1]
      ContourPoint(previous.endX, previous.endY)
    }
    val expectedX = cubicX(segmentStart.x, curve.cp1x, curve.cp2x, curve.endX, branch.targetCurveT) * 0.4f
    val expectedY = cubicY(segmentStart.y, curve.cp1y, curve.cp2y, curve.endY, branch.targetCurveT) * 0.4f
    assertTrue(kotlin.math.hypot(branch.targetPositionPx.x - expectedX, branch.targetPositionPx.y - expectedY) <= 0.5f)
  }

  private fun contour(points: List<ContourPoint>) = ContourData(
    rawPoints = points,
    simplifiedPoints = points,
    startPoint = points.first(),
    bezierSegments = points.indices.map { index ->
      val start = points[index]
      val end = points[(index + 1) % points.size]
      CubicBezierSegment(
        cp1x = start.x + (end.x - start.x) / 3f,
        cp1y = start.y + (end.y - start.y) / 3f,
        cp2x = start.x + 2f * (end.x - start.x) / 3f,
        cp2y = start.y + 2f * (end.y - start.y) / 3f,
        endX = end.x,
        endY = end.y,
      )
    },
    totalLength = 1f,
    rawPointCount = points.size,
    simplifiedPointCount = points.size,
    extractionTimeMs = 0L,
    traceClosed = true,
    terminationReason = BoundaryTerminationReason.RETURNED_TO_START,
  )

  private fun cubicX(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val inv = 1f - t
    return p0 * inv * inv * inv + 3f * p1 * inv * inv * t + 3f * p2 * inv * t * t + p3 * t * t * t
  }

  private fun cubicY(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float =
    cubicX(p0, p1, p2, p3, t)

  private fun segmentStart(contour: ContourData, segmentIndex: Int): ContourPoint =
    if (segmentIndex == 0) contour.startPoint else {
      val previous = contour.bezierSegments[segmentIndex - 1]
      ContourPoint(previous.endX, previous.endY)
    }
}
