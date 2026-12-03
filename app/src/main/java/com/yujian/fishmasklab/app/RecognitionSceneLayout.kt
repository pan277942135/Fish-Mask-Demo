package com.yujian.fishmasklab.app

import com.yujian.fishmasklab.integration.orb.task.OrbViewportLayoutAllocation
import com.yujian.fishmasklab.integration.orb.task.OrbViewportLayoutAllocator
import com.yujian.fishmasklab.integration.orb.task.PhotoFrameGeometry
import com.yujian.fishmasklab.integration.orb.task.PhotoUvRect
import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutState
import com.yujian.fishmasklab.integration.orb.task.Tab2RectPx
import com.yujian.fishmasklab.integration.orb.task.Tab2SafeInsetsPx
import kotlin.math.max
import kotlin.math.min

/** Full-resolution physical-pixel layout used by the recognition scene and the sole GL snapshot. */
data class RecognitionSceneGeometry(
  val widthPx: Int,
  val heightPx: Int,
  val density: Float,
  val safeInsets: Tab2SafeInsetsPx,
  val photoSlot: Tab2RectPx,
  val photoFrame: PhotoFrameGeometry,
  val photoUvTransform: PhotoUvRect,
  val orbAllocation: OrbViewportLayoutAllocation,
  val statusRect: Tab2RectPx,
  val resultActionRect: Tab2RectPx,
) {
  val layoutState: RecognitionSceneLayoutState
    get() = if (orbAllocation.visuallySatisfiable) {
      RecognitionSceneLayoutState.READY
    } else {
      RecognitionSceneLayoutState.VISUAL_LAYOUT_UNSATISFIABLE
    }

  val layoutFailureReason: String?
    get() = if (orbAllocation.visuallySatisfiable) null else
      "VISUAL_LAYOUT_UNSATISFIABLE: Orb viewport ${orbAllocation.viewport.sidePx}px is below " +
        "the ${orbAllocation.minimumRequiredSidePx}px minimum for ${widthPx}x${heightPx}; " +
        "photoBottom=${photoFrame.bottomPx}px, safeBottom=${safeInsets.bottomPx}px"
}

/**
 * V2.1 reference-space calculator. Compose draws into the photo slot with ContentScale.Fit; GL,
 * mask, contour, perimeter and touch mapping consume the resulting exact fitted PhotoFrame.
 */
object RecognitionSceneLayout {
  const val PHOTO_CENTER_X_RATIO = 0.52f
  const val PHOTO_WIDTH_RATIO = 0.85f
  const val PHOTO_TOP_RATIO = 0.210f
  const val PHOTO_SLOT_HEIGHT_RATIO = 0.510f
  const val STATUS_CENTER_Y_RATIO = 0.736f
  const val STATUS_WIDTH_RATIO = 0.76f
  const val STATUS_PHOTO_EDGE_CLEARANCE_PX = 24f
  const val RESULT_ACTION_WIDTH_RATIO = 0.88f
  const val RESULT_ACTION_HEIGHT_DP = 64f

  fun calculate(
    widthPx: Int,
    heightPx: Int,
    density: Float,
    safeInsets: Tab2SafeInsetsPx,
    photoSourceWidthPx: Int,
    photoSourceHeightPx: Int,
  ): RecognitionSceneGeometry? {
    if (widthPx < 64 || heightPx < 120) return null
    val d = density.takeIf { it.isFinite() && it > 0f } ?: return null
    val safe = safeInsets.sanitized()
    val slotWidth = widthPx * PHOTO_WIDTH_RATIO
    val slotHeight = heightPx * PHOTO_SLOT_HEIGHT_RATIO
    val slotLeft = widthPx * PHOTO_CENTER_X_RATIO - slotWidth * 0.5f
    val slotTop = heightPx * PHOTO_TOP_RATIO
    val slot = Tab2RectPx(slotLeft, slotTop, slotLeft + slotWidth, slotTop + slotHeight)

    val hasSourceSize = photoSourceWidthPx > 0 && photoSourceHeightPx > 0
    val sourceWidth = if (hasSourceSize) photoSourceWidthPx.toDouble()
      else PhotoFrameGeometry.CANONICAL_ASPECT_W_OVER_H.toDouble()
    val sourceHeight = if (hasSourceSize) photoSourceHeightPx.toDouble() else 1.0
    val sourceAspect = sourceWidth / sourceHeight
    if (!sourceAspect.isFinite() || sourceAspect <= 0.0) return null
    // Calculate in Double from the source dimensions so a Float roundoff at the limiting edge
    // cannot produce a PhotoFrame a fraction of a pixel larger than its slot.
    val fitScale = min(slot.widthPx.toDouble() / sourceWidth, slot.heightPx.toDouble() / sourceHeight)
    val photoWidth = (sourceWidth * fitScale).toFloat().coerceAtMost(slot.widthPx)
    val photoHeight = (sourceHeight * fitScale).toFloat().coerceAtMost(slot.heightPx)
    val left = (slot.centerX - photoWidth * 0.5f).coerceAtLeast(slot.leftPx)
    val right = (left + photoWidth).coerceAtMost(slot.rightPx)
    val top = (slot.centerY - photoHeight * 0.5f).coerceAtLeast(slot.topPx)
    val bottom = (top + photoHeight).coerceAtMost(slot.bottomPx)
    val frame = PhotoFrameGeometry(
      leftPx = left,
      topPx = top,
      rightPx = right,
      bottomPx = bottom,
      cornerRadiusPx = photoWidth * PhotoFrameGeometry.CANONICAL_CORNER_RADIUS_OF_W,
    )
    val orbAllocation = OrbViewportLayoutAllocator.compute(
      photoFrame = frame,
      surfaceWidthPx = widthPx,
      surfaceHeightPx = heightPx,
      bottomSafeInsetPx = safe.bottomPx,
    )
    val statusHeight = 30f * d
    val statusCenterY = max(
      heightPx * STATUS_CENTER_Y_RATIO,
      frame.bottomPx + STATUS_PHOTO_EDGE_CLEARANCE_PX + statusHeight * 0.5f,
    )
    val statusWidth = widthPx * STATUS_WIDTH_RATIO
    val statusCenterX = widthPx * PHOTO_CENTER_X_RATIO
    val status = Tab2RectPx(
      leftPx = statusCenterX - statusWidth * 0.5f,
      topPx = statusCenterY - statusHeight * 0.5f,
      rightPx = statusCenterX + statusWidth * 0.5f,
      bottomPx = statusCenterY + statusHeight * 0.5f,
    )
    val actionHeight = RESULT_ACTION_HEIGHT_DP * d
    val actionWidth = min(
      min(widthPx * RESULT_ACTION_WIDTH_RATIO, widthPx - safe.leftPx - safe.rightPx),
      560f * d,
    )
    val actionLeft = (widthPx - actionWidth) * 0.5f
    val actionBottom = (heightPx - safe.bottomPx - 12f * d).coerceAtLeast(actionHeight)
    val actions = Tab2RectPx(
      leftPx = actionLeft,
      topPx = actionBottom - actionHeight,
      rightPx = actionLeft + actionWidth,
      bottomPx = actionBottom,
    )
    return RecognitionSceneGeometry(
      widthPx = widthPx,
      heightPx = heightPx,
      density = d,
      safeInsets = safe,
      photoSlot = slot,
      photoFrame = frame,
      photoUvTransform = PhotoUvRect.IDENTITY,
      orbAllocation = orbAllocation,
      statusRect = status,
      resultActionRect = actions,
    )
  }
}
