package com.yujian.fishmasklab.integration.orb.task

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.ceil

enum class RecognitionSceneLayoutState { READY, VISUAL_LAYOUT_UNSATISFIABLE }

data class ComposeToGlPixelTransform(
  val translateXpx: Float = 0f,
  val translateYpx: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
) {
  fun map(point: Vec2): Vec2 = Vec2(
    translateXpx + point.x * scaleX,
    translateYpx + point.y * scaleY,
  )
}

/**
 * Sole RecognitionScene geometry snapshot shared by Compose, GLES, perimeter and branch paths.
 * Every rectangle and point is in full-scene physical pixels; the GL origin is top-left, +X right,
 * +Y down. Photo, Orb, perimeter and branch data are all derived from this immutable revision.
 */
data class TaskSceneLayoutSnapshot(
  val surfaceWidthPx: Int,
  val surfaceHeightPx: Int,
  val photoFrame: PhotoFrameGeometry,
  val orbTransform: OrbViewportTransform,
  val isFromLiveComposeLayout: Boolean,
  val orbViewport: Tab2OrbViewportRect = Tab2OrbViewportRect.compute(
    surfaceWidthPx = surfaceWidthPx,
    surfaceHeightPx = surfaceHeightPx,
    photoFrame = photoFrame,
  ),
  val layoutDegraded: Boolean = orbViewport.layoutDegraded,
  val layoutRevision: Long = 0L,
  val density: Float = 1f,
  val safeInsets: Tab2SafeInsetsPx = Tab2SafeInsetsPx(),
  val sceneRect: Tab2RectPx = Tab2RectPx(0f, 0f, surfaceWidthPx.toFloat(), surfaceHeightPx.toFloat()),
  val photoSourceWidthPx: Int = 0,
  val photoSourceHeightPx: Int = 0,
  val photoUvTransform: PhotoUvRect = PhotoUvRect.IDENTITY,
  val statusRect: Tab2RectPx = Tab2RectPx(0f, 0f, surfaceWidthPx.toFloat(), surfaceHeightPx.toFloat()),
  val resultActionRect: Tab2RectPx = Tab2RectPx(0f, 0f, surfaceWidthPx.toFloat(), surfaceHeightPx.toFloat()),
  val composeToGlTransform: ComposeToGlPixelTransform = ComposeToGlPixelTransform(),
  val layoutState: RecognitionSceneLayoutState = RecognitionSceneLayoutState.READY,
  val layoutFailureReason: String? = null,
) {
  val orbAnchorTopPx: Vec2 get() = orbTransform.orbAnchorTopPx
  val photoBottomCenterPx: Vec2 get() = photoFrame.bottomCenterPx
  val photoTopCenterPx: Vec2 get() = photoFrame.topCenterPx

  /** Vertical pixel span between Orb top anchor and Photo bottom center (Task Energy channel). */
  val taskChannelHeightPx: Float
    get() = (orbAnchorTopPx.y - photoBottomCenterPx.y).coerceAtLeast(24f)

  /** These geometries derive from the exact same photo frame and source transform. */
  val perimeterGeometry: PerimeterPathGeometry get() = PerimeterPathGeometry(photoFrame)
  val fishBranchPhotoTransform: PhotoDisplayTransform?
    get() = PhotoDisplayTransform.forFit(photoFrame, photoSourceWidthPx, photoSourceHeightPx)
  val isVisuallySatisfiable: Boolean get() = layoutState == RecognitionSceneLayoutState.READY

  fun isValid(): Boolean =
    surfaceWidthPx >= 64 &&
      surfaceHeightPx >= 120 &&
      density.isFinite() && density > 0f &&
      sceneRect.isValid() &&
      abs(sceneRect.leftPx) <= 0.01f && abs(sceneRect.topPx) <= 0.01f &&
      abs(sceneRect.rightPx - surfaceWidthPx) <= 0.01f &&
      abs(sceneRect.bottomPx - surfaceHeightPx) <= 0.01f &&
      photoFrame.isValid() &&
      photoFrame.leftPx >= -0.01f && photoFrame.topPx >= -0.01f &&
      photoFrame.rightPx <= surfaceWidthPx + 0.01f && photoFrame.bottomPx <= surfaceHeightPx + 0.01f &&
      statusRect.isWithinScene(surfaceWidthPx, surfaceHeightPx) &&
      resultActionRect.isWithinScene(surfaceWidthPx, surfaceHeightPx) &&
      safeInsets.let { it.topPx.isFinite() && it.bottomPx.isFinite() && it.leftPx.isFinite() && it.rightPx.isFinite() } &&
      safeInsets.topPx + safeInsets.bottomPx < surfaceHeightPx &&
      safeInsets.leftPx + safeInsets.rightPx < surfaceWidthPx &&
      ((photoSourceWidthPx == 0 && photoSourceHeightPx == 0) ||
        (photoSourceWidthPx > 0 && photoSourceHeightPx > 0)) &&
      photoUvTransform.let {
        it.uMin.isFinite() && it.vMin.isFinite() && it.uMax.isFinite() && it.vMax.isFinite() &&
          it.uMin >= 0f && it.vMin >= 0f && it.uMax <= 1f && it.vMax <= 1f &&
          it.uMax > it.uMin && it.vMax > it.vMin
      } &&
      composeToGlTransform.let {
        it.translateXpx.isFinite() && it.translateYpx.isFinite() &&
          it.scaleX.isFinite() && it.scaleY.isFinite() && it.scaleX > 0f && it.scaleY > 0f
      } &&
      layoutState == RecognitionSceneLayoutState.READY &&
      layoutFailureReason == null &&
      layoutRevision >= 0L &&
      (!isFromLiveComposeLayout || layoutRevision > 0L) &&
      orbTransform.orbDiameterPx > 16f &&
      orbViewport.surfaceWidthPx == surfaceWidthPx &&
      orbViewport.surfaceHeightPx == surfaceHeightPx &&
      layoutDegraded == orbViewport.layoutDegraded &&
      orbViewport.sidePx >= minimumRequiredOrbSidePx(surfaceWidthPx) &&
      orbViewport.leftPx >= 0 && orbViewport.leftPx + orbViewport.sidePx <= surfaceWidthPx &&
      orbViewport.bottomPx >= 0 && orbViewport.bottomPx + orbViewport.sidePx <= surfaceHeightPx &&
      abs(orbTransform.orbCenterPx.x - (orbViewport.leftPx + orbViewport.sidePx * 0.5f)) <= 0.01f &&
      abs(orbTransform.orbCenterPx.y - (orbViewport.topPxFromTopOrigin + orbViewport.sidePx * 0.5f)) <= 0.01f &&
      abs(
        orbTransform.orbDiameterPx -
          orbViewport.sidePx * OrbViewportLayoutAllocator.WATERWORLD_SPHERE_DIAMETER_RATIO
      ) <= 0.01f &&
      orbAnchorTopPx.y > photoBottomCenterPx.y

  private fun minimumRequiredOrbSidePx(widthPx: Int): Int = ceil(
    (widthPx * OrbViewportLayoutAllocator.DESIRED_SHELL_DIAMETER_OF_WIDTH /
      OrbViewportLayoutAllocator.WATERWORLD_SPHERE_DIAMETER_RATIO) *
      OrbViewportLayoutAllocator.MINIMUM_ORB_SIZE_TOLERANCE_RATIO,
  ).toInt()

  private fun Tab2RectPx.isWithinScene(widthPx: Int, heightPx: Int): Boolean =
    isValid() && leftPx >= -0.01f && topPx >= -0.01f &&
      rightPx <= widthPx + 0.01f && bottomPx <= heightPx + 0.01f

  companion object {
    private val nextRevision = AtomicLong(0L)

    internal fun nextLayoutRevision(): Long = nextRevision.incrementAndGet()

    /** Converts window-space Compose geometry to the full-scene GLSurfaceView's local pixels. */
    fun fromComposeWindowBounds(
      surfaceWindowLeftPx: Float,
      surfaceWindowTopPx: Float,
      surfaceWidthPx: Int,
      surfaceHeightPx: Int,
      photoWindowLeftPx: Float,
      photoWindowTopPx: Float,
      photoWindowRightPx: Float,
      photoWindowBottomPx: Float,
      photoCornerRadiusPx: Float,
      density: Float = 1f,
      safeInsets: Tab2SafeInsetsPx = Tab2SafeInsetsPx(),
      photoSourceWidthPx: Int = 0,
      photoSourceHeightPx: Int = 0,
      photoUvTransform: PhotoUvRect = PhotoUvRect.IDENTITY,
      statusRect: Tab2RectPx? = null,
      resultActionRect: Tab2RectPx? = null,
    ): TaskSceneLayoutSnapshot? {
      val localPhoto = PhotoFrameGeometry(
        leftPx = photoWindowLeftPx - surfaceWindowLeftPx,
        topPx = photoWindowTopPx - surfaceWindowTopPx,
        rightPx = photoWindowRightPx - surfaceWindowLeftPx,
        bottomPx = photoWindowBottomPx - surfaceWindowTopPx,
        cornerRadiusPx = photoCornerRadiusPx,
      )
      if (!localPhoto.isValid() || surfaceWidthPx < 64 || surfaceHeightPx < 120) return null
      val safe = safeInsets.sanitized()
      val orbLayout = OrbViewportLayoutAllocator.compute(
        photoFrame = localPhoto,
        surfaceWidthPx = surfaceWidthPx,
        surfaceHeightPx = surfaceHeightPx,
        bottomSafeInsetPx = safe.bottomPx,
      )
      val surfaceRect = Tab2RectPx(0f, 0f, surfaceWidthPx.toFloat(), surfaceHeightPx.toFloat())
      return TaskSceneLayoutSnapshot(
        surfaceWidthPx = surfaceWidthPx,
        surfaceHeightPx = surfaceHeightPx,
        photoFrame = localPhoto,
        orbTransform = orbLayout.transform,
        isFromLiveComposeLayout = true,
        orbViewport = orbLayout.viewport,
        layoutDegraded = orbLayout.layoutDegraded,
        layoutRevision = nextLayoutRevision(),
        density = density,
        safeInsets = safe,
        sceneRect = surfaceRect,
        photoSourceWidthPx = photoSourceWidthPx,
        photoSourceHeightPx = photoSourceHeightPx,
        photoUvTransform = photoUvTransform,
        statusRect = statusRect ?: surfaceRect,
        resultActionRect = resultActionRect ?: surfaceRect,
        composeToGlTransform = ComposeToGlPixelTransform(
          translateXpx = -surfaceWindowLeftPx,
          translateYpx = -surfaceWindowTopPx,
        ),
        layoutState = if (orbLayout.visuallySatisfiable) {
          RecognitionSceneLayoutState.READY
        } else {
          RecognitionSceneLayoutState.VISUAL_LAYOUT_UNSATISFIABLE
        },
        layoutFailureReason = if (orbLayout.visuallySatisfiable) null else
          "VISUAL_LAYOUT_UNSATISFIABLE: available Orb viewport ${orbLayout.viewport.sidePx}px " +
            "is below required ${orbLayout.minimumRequiredSidePx}px for ${surfaceWidthPx}x${surfaceHeightPx} " +
            "and photo bottom ${localPhoto.bottomPx}px",
      )
    }
  }
}

/** Semantic name for the sole live layout authority; the renderer API shares this exact type. */
typealias RecognitionSceneLayoutSnapshot = TaskSceneLayoutSnapshot
