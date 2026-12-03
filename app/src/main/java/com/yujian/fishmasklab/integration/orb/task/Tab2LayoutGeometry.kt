package com.yujian.fishmasklab.integration.orb.task

import kotlin.math.max
import kotlin.math.min
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Pure geometry helper allocating the single RecognitionScene Orb viewport from the authoritative
 * live photo frame, target center and safe bounds.
 */
data class Tab2OrbViewportRect(
  val leftPx: Int,
  val bottomPx: Int, // OpenGL bottom-left origin
  val sidePx: Int,
  val surfaceWidthPx: Int,
  val surfaceHeightPx: Int,
  val layoutDegraded: Boolean = false,
) {
  val topPxFromTopOrigin: Int get() = surfaceHeightPx - (bottomPx + sidePx)
  val bottomPxFromTopOrigin: Int get() = surfaceHeightPx - bottomPx

  companion object {
    /**
     * Computes the centered lower square viewport for the 1254x1254 Water World ecosystem canvas
     * (whose crystal sphere occupies diameter ~62.7% of the 1254px canvas, leaving room for the
     * 5 orbiting Residents and 9 outer bubbles around the sphere!).
     */
    fun compute(
      surfaceWidthPx: Int,
      surfaceHeightPx: Int,
      photoFrame: PhotoFrameGeometry,
      bottomSafeInsetPx: Float = 0f,
    ): Tab2OrbViewportRect {
      return OrbViewportLayoutAllocator.compute(
        photoFrame = photoFrame,
        surfaceWidthPx = surfaceWidthPx,
        surfaceHeightPx = surfaceHeightPx,
        bottomSafeInsetPx = bottomSafeInsetPx,
      ).viewport
    }
  }
}
data class OrbViewportLayoutAllocation(
  val viewport: Tab2OrbViewportRect,
  val transform: OrbViewportTransform,
  val layoutDegraded: Boolean,
  val visuallySatisfiable: Boolean,
  val minimumRequiredSidePx: Int,
)

/** Allocates one Orb square and derives every consumer's center and shell size from that square. */
object OrbViewportLayoutAllocator {
  // Frozen optical_config.json sphere diameter: 2 * 422.2986621604988 / 1254.
  const val WATERWORLD_SPHERE_DIAMETER_RATIO = 0.6735226f
  const val DESIRED_SHELL_DIAMETER_OF_WIDTH = 0.255f
  private const val PHOTO_ORB_GAP_OF_HEIGHT = 0.012f
  private const val BOTTOM_MARGIN_OF_HEIGHT = 0.012f
  const val MINIMUM_ORB_SIZE_TOLERANCE_RATIO = 0.95f
  const val TARGET_ORB_CENTER_X_RATIO = 0.52f
  const val TARGET_ORB_CENTER_Y_RATIO = 0.856f

  fun compute(
    photoFrame: PhotoFrameGeometry,
    surfaceWidthPx: Int,
    surfaceHeightPx: Int,
    bottomSafeInsetPx: Float = 0f,
  ): OrbViewportLayoutAllocation {
    val sw = max(64, surfaceWidthPx)
    val sh = max(64, surfaceHeightPx)
    val inset = if (bottomSafeInsetPx.isFinite()) bottomSafeInsetPx.coerceIn(0f, sh * 0.25f) else 0f
    val topBound = photoFrame.bottomPx + max(4f, sh * PHOTO_ORB_GAP_OF_HEIGHT)
    val bottomBound = sh - inset - max(2f, sh * BOTTOM_MARGIN_OF_HEIGHT)
    val availableHeight = (bottomBound - topBound).coerceAtLeast(0f)
    val maxSideByWidth = (sw * 0.96f).roundToInt().coerceAtLeast(1)
    val maxSideByHeight = availableHeight.roundToInt().coerceAtLeast(0)
    val maxFeasibleSide = min(maxSideByWidth, maxSideByHeight)
    val desiredSide = (sw * DESIRED_SHELL_DIAMETER_OF_WIDTH / WATERWORLD_SPHERE_DIAMETER_RATIO)
      .roundToInt()
      .coerceAtLeast(1)
    val minimumRequiredSide = ceil(desiredSide * MINIMUM_ORB_SIZE_TOLERANCE_RATIO).toInt()

    // Keep the reference shell size whenever it fits. A smaller viewport is retained only as
    // explicit failure geometry and is never accepted by TaskSceneLayoutSnapshot.isValid().
    val side = min(desiredSide, maxFeasibleSide.coerceAtLeast(0))
    val visuallySatisfiable = side >= minimumRequiredSide
    val degraded = side < desiredSide
    val targetCenterX = sw * TARGET_ORB_CENTER_X_RATIO
    val left = (targetCenterX - side * 0.5f).roundToInt().coerceIn(0, (sw - side).coerceAtLeast(0))

    val minCenterY = topBound + side * 0.5f
    val maxCenterY = bottomBound - side * 0.5f
    val centerY = if (maxCenterY >= minCenterY) {
      val preferredCenterY = sh * TARGET_ORB_CENTER_Y_RATIO
      preferredCenterY.coerceIn(minCenterY, maxCenterY)
    } else {
      sh - inset - side * 0.5f
    }
    val maxTop = (sh - side).coerceAtLeast(0)
    val top = (centerY - side * 0.5f).roundToInt().coerceIn(0, maxTop)
    val bottomGl = (sh - top - side).coerceIn(0, maxTop)
    val viewport = Tab2OrbViewportRect(
      leftPx = left,
      bottomPx = bottomGl,
      sidePx = side,
      surfaceWidthPx = sw,
      surfaceHeightPx = sh,
      layoutDegraded = degraded,
    )
    val transform = OrbViewportTransform(
      orbCenterPx = Vec2(left + side * 0.5f, top + side * 0.5f),
      orbDiameterPx = side * WATERWORLD_SPHERE_DIAMETER_RATIO,
      surfaceWidthPx = sw,
      surfaceHeightPx = sh,
    )
    return OrbViewportLayoutAllocation(
      viewport = viewport,
      transform = transform,
      layoutDegraded = degraded,
      visuallySatisfiable = visuallySatisfiable,
      minimumRequiredSidePx = minimumRequiredSide,
    )
  }

  fun transformFor(viewport: Tab2OrbViewportRect): OrbViewportTransform = OrbViewportTransform(
    orbCenterPx = Vec2(
      viewport.leftPx + viewport.sidePx * 0.5f,
      viewport.topPxFromTopOrigin + viewport.sidePx * 0.5f,
    ),
    orbDiameterPx = viewport.sidePx * WATERWORLD_SPHERE_DIAMETER_RATIO,
    surfaceWidthPx = viewport.surfaceWidthPx,
    surfaceHeightPx = viewport.surfaceHeightPx,
  )
}

/**
 * Physical pixel safe insets for Tab 2's full-screen GLSurfaceView & Compose overlay.
 * Always supplied once (single safe-area entry point; never double-applied!).
 */
data class Tab2SafeInsetsPx(
  val topPx: Float = 0f,
  val bottomPx: Float = 0f,
  val leftPx: Float = 0f,
  val rightPx: Float = 0f,
) {
  fun sanitized(): Tab2SafeInsetsPx = Tab2SafeInsetsPx(
    topPx = topPx.coerceAtLeast(0f),
    bottomPx = bottomPx.coerceAtLeast(0f),
    leftPx = leftPx.coerceAtLeast(0f),
    rightPx = rightPx.coerceAtLeast(0f),
  )
}

/**
 * Axis-aligned rectangle in GLSurfaceView local physical pixels
 * (origin = top-left, +X right, +Y down).
 */
data class Tab2RectPx(
  val leftPx: Float,
  val topPx: Float,
  val rightPx: Float,
  val bottomPx: Float,
) {
  val widthPx: Float get() = (rightPx - leftPx).coerceAtLeast(0f)
  val heightPx: Float get() = (bottomPx - topPx).coerceAtLeast(0f)
  val centerX: Float get() = (leftPx + rightPx) * 0.5f
  val centerY: Float get() = (topPx + bottomPx) * 0.5f

  fun isValid(): Boolean =
    leftPx.isFinite() && topPx.isFinite() && rightPx.isFinite() && bottomPx.isFinite() &&
      rightPx > leftPx && bottomPx > topPx

  fun overlaps(other: Tab2RectPx, epsPx: Float = 0.01f): Boolean {
    return leftPx < other.rightPx - epsPx &&
      rightPx > other.leftPx + epsPx &&
      topPx < other.bottomPx - epsPx &&
      bottomPx > other.topPx + epsPx
  }

  fun toGlBottomPx(surfaceHeightPx: Int): Int {
    return (surfaceHeightPx - bottomPx).roundToInt().coerceIn(0, max(0, surfaceHeightPx - 1))
  }
}
