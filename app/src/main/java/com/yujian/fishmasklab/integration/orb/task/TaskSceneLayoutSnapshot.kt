package com.yujian.fishmasklab.integration.orb.task

import kotlin.math.abs
import java.util.concurrent.atomic.AtomicLong

/**
 * Immutable UI-to-GL layout snapshot unifying the real Compose-measured photo frame,
 * GPU Surface physical pixel dimensions, and the derived shared Orb viewport transform.
 *
 * All coordinates are strictly in GLSurfaceView local physical pixels
 * (origin = top-left, +X right, +Y down).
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
) {
  val orbAnchorTopPx: Vec2 get() = orbTransform.orbAnchorTopPx
  val photoBottomCenterPx: Vec2 get() = photoFrame.bottomCenterPx
  val photoTopCenterPx: Vec2 get() = photoFrame.topCenterPx

  /** Vertical pixel span between Orb top anchor and Photo bottom center (Task Energy channel). */
  val taskChannelHeightPx: Float
    get() = (orbAnchorTopPx.y - photoBottomCenterPx.y).coerceAtLeast(24f)

  fun isValid(): Boolean =
    surfaceWidthPx >= 64 &&
      surfaceHeightPx >= 64 &&
      layoutRevision >= 0L &&
      (!isFromLiveComposeLayout || layoutRevision > 0L) &&
      photoFrame.isValid() &&
      orbTransform.orbDiameterPx > 16f &&
      orbViewport.surfaceWidthPx == surfaceWidthPx &&
      orbViewport.surfaceHeightPx == surfaceHeightPx &&
      layoutDegraded == orbViewport.layoutDegraded &&
      orbViewport.sidePx >= 24 &&
      orbViewport.leftPx >= 0 && orbViewport.leftPx + orbViewport.sidePx <= surfaceWidthPx &&
      orbViewport.bottomPx >= 0 && orbViewport.bottomPx + orbViewport.sidePx <= surfaceHeightPx &&
      abs(orbTransform.orbCenterPx.x - (orbViewport.leftPx + orbViewport.sidePx * 0.5f)) <= 0.01f &&
      abs(orbTransform.orbCenterPx.y - (orbViewport.topPxFromTopOrigin + orbViewport.sidePx * 0.5f)) <= 0.01f &&
      abs(
        orbTransform.orbDiameterPx -
          orbViewport.sidePx * OrbViewportLayoutAllocator.WATERWORLD_SPHERE_DIAMETER_RATIO
      ) <= 0.01f &&
      orbAnchorTopPx.y > photoBottomCenterPx.y

  companion object {
    private val nextRevision = AtomicLong(0L)

    internal fun nextLayoutRevision(): Long = nextRevision.incrementAndGet()

    /**
     * Converts window-space Compose coordinates of the photo box and the host GLSurfaceView
     * into exact GLSurfaceView-local physical pixel coordinates.
     */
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
    ): TaskSceneLayoutSnapshot? {
      val localPhoto = PhotoFrameGeometry(
        leftPx = photoWindowLeftPx - surfaceWindowLeftPx,
        topPx = photoWindowTopPx - surfaceWindowTopPx,
        rightPx = photoWindowRightPx - surfaceWindowLeftPx,
        bottomPx = photoWindowBottomPx - surfaceWindowTopPx,
        cornerRadiusPx = photoCornerRadiusPx,
      )
      if (!localPhoto.isValid() || surfaceWidthPx < 64 || surfaceHeightPx < 64) return null
      val orbLayout = OrbViewportLayoutAllocator.compute(
        photoFrame = localPhoto,
        surfaceWidthPx = surfaceWidthPx,
        surfaceHeightPx = surfaceHeightPx,
      )
      return TaskSceneLayoutSnapshot(
        surfaceWidthPx = surfaceWidthPx.coerceAtLeast(64),
        surfaceHeightPx = surfaceHeightPx.coerceAtLeast(64),
        photoFrame = localPhoto,
        orbTransform = orbLayout.transform,
        isFromLiveComposeLayout = true,
        orbViewport = orbLayout.viewport,
        layoutDegraded = orbLayout.layoutDegraded,
        layoutRevision = nextLayoutRevision(),
      )
    }
  }
}
