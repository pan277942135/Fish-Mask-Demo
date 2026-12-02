package com.yujian.fishmasklab.renderer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

@Stable
class AnimationTimelineState(
  val totalWindowMs: Long = 2600L,
) {
  var elapsedMs by mutableFloatStateOf(0f)
    internal set

  var measuredFps by mutableFloatStateOf(0f)
    internal set

  var frameTimestampNanos by mutableLongStateOf(0L)
    internal set

  var hasCompletedInitialWindow by mutableStateOf(false)
    internal set

  fun resetForReplay() {
    elapsedMs = 0f
    frameTimestampNanos = 0L
    hasCompletedInitialWindow = false
  }
}

data class ContourStabilityProgress(
  val stableStartNs: Long? = null,
  val justStarted: Boolean = false,
  val completedAtNs: Long? = null,
)

data class ContourGateIdentity(
  val photoGenerationId: Long,
  val taskId: Long,
  val contourIdentity: String,
  val drawIdentity: String,
  val replayToken: Long,
  val layoutRevision: Long,
)

/** Consumes Choreographer frame timestamps and a real Canvas receipt; it never estimates elapsed time. */
class ContourStabilityTracker(
  private val requiredStableNs: Long = 1_000_000_000L,
  private val maximumDrawGapNs: Long = 150_000_000L,
) {
  private var activeContourIdentity: String? = null
  private var stableStartNs: Long? = null
  private var lastDrawNs: Long? = null
  private var lastDisplayRect: com.yujian.fishmasklab.domain.ImageCoordinateMapper.DisplayPhotoRect? = null
  private var completed = false

  fun update(
    currentContourIdentity: String?,
    receipt: ContourDrawReceiptRecord?,
    frameTimestampNs: Long,
  ): ContourStabilityProgress {
    if (currentContourIdentity.isNullOrBlank() ||
      receipt == null ||
      receipt.contourIdentity != currentContourIdentity ||
      frameTimestampNs < receipt.frameTimestampNs ||
      frameTimestampNs - receipt.frameTimestampNs > maximumDrawGapNs
    ) {
      reset()
      return ContourStabilityProgress()
    }

    var justStarted = false
    val previousDrawNs = lastDrawNs
    val rectChanged = lastDisplayRect != null && lastDisplayRect != receipt.displayRect
    val drawGap = previousDrawNs?.let { receipt.frameTimestampNs - it }
    val continuityBroken = rectChanged ||
      (drawGap != null && (drawGap < 0L || drawGap > maximumDrawGapNs))
    if (activeContourIdentity != currentContourIdentity || stableStartNs == null || continuityBroken) {
      activeContourIdentity = currentContourIdentity
      stableStartNs = receipt.frameTimestampNs
      completed = false
      justStarted = true
    }
    lastDrawNs = receipt.frameTimestampNs
    lastDisplayRect = receipt.displayRect
    val startNs = stableStartNs ?: return ContourStabilityProgress()
    if (receipt.frameTimestampNs < startNs) {
      reset()
      return ContourStabilityProgress()
    }
    val completedAt = if (!completed && receipt.frameTimestampNs - startNs >= requiredStableNs) {
      completed = true
      receipt.frameTimestampNs
    } else {
      null
    }
    return ContourStabilityProgress(
      stableStartNs = startNs,
      justStarted = justStarted,
      completedAtNs = completedAt,
    )
  }

  fun reset() {
    activeContourIdentity = null
    stableStartNs = null
    lastDrawNs = null
    lastDisplayRect = null
    completed = false
  }
}

/**
 * Drives the native 0–2600ms+ animation timeline via Choreographer-backed withFrameNanos.
 * Replay restarts only the visual timeline and creates a new draw receipt cycle.
 */
@Composable
fun rememberAnimationTimelineState(
  isActive: Boolean,
  replayToken: Int,
  totalWindowMs: Long = 2600L,
  contourIdentity: String? = null,
  drawIdentity: String? = null,
  photoGenerationId: Long = 0L,
  taskId: Long = 0L,
  layoutRevision: Long = 0L,
  drawReceipt: ContourDrawReceipt? = null,
  onInitialWindowCompleted: () -> Unit = {},
  onFpsSampled: (Float) -> Unit = {},
  onContourFullyDrawn: (ContourGateIdentity, frameTimestampNs: Long) -> Unit = { _, _ -> },
  onContourStable: (ContourGateIdentity, stableStartNs: Long, stableEndNs: Long) -> Unit = { _, _, _ -> },
  onGateTimeout: (ContourGateIdentity, gate: String) -> Unit = { _, _ -> },
): AnimationTimelineState {
  val state = remember(totalWindowMs) { AnimationTimelineState(totalWindowMs) }
  val latestOnGateTimeout by rememberUpdatedState(onGateTimeout)

  LaunchedEffect(isActive, replayToken, contourIdentity, drawIdentity, photoGenerationId, taskId, layoutRevision, drawReceipt) {
    if (!isActive) return@LaunchedEffect
    state.resetForReplay()
    val stabilityTracker = ContourStabilityTracker()
    var receiptReported = false
    var stableReported = false
    var lastFrameNanos = -1L
    var fpsAccumFrames = 0
    var fpsAccumNanos = 0L
    var gateTimeoutReported = false

    while (true) {
      withFrameNanos { frameNanos ->
        state.frameTimestampNanos = frameNanos
        if (lastFrameNanos < 0L) {
          lastFrameNanos = frameNanos
        }
        val dtNanos = (frameNanos - lastFrameNanos).coerceAtLeast(0L)
        lastFrameNanos = frameNanos

        if (dtNanos > 0L) {
          fpsAccumFrames++
          fpsAccumNanos += dtNanos
          if (fpsAccumNanos >= 500_000_000L) {
            val fps = (fpsAccumFrames * 1_000_000_000f) / fpsAccumNanos.toFloat()
            state.measuredFps = fps
            onFpsSampled(fps)
            fpsAccumFrames = 0
            fpsAccumNanos = 0L
          }
        }

        // Keep animation time in active foreground frames. A long Choreographer gap caused by
        // lifecycle pause/background time must not skip the remaining contour or Reveal gate.
        val activeDeltaNs = if (dtNanos <= 150_000_000L) dtNanos else 0L
        state.elapsedMs += activeDeltaNs / 1_000_000f
        val currentMs = state.elapsedMs

        if (!state.hasCompletedInitialWindow && currentMs >= totalWindowMs.toFloat()) {
          state.hasCompletedInitialWindow = true
          onInitialWindowCompleted()
        }

        val activeRevealIdentity = contourIdentity
        val activeDrawIdentity = drawIdentity
        val receipt = if (activeRevealIdentity != null && activeDrawIdentity != null) {
          drawReceipt?.read(activeDrawIdentity)
        } else null
        val progress = stabilityTracker.update(activeDrawIdentity, receipt, frameNanos)
        if (receipt != null && progress.justStarted && !receiptReported) {
          receiptReported = true
          onContourFullyDrawn(
            ContourGateIdentity(
              photoGenerationId = photoGenerationId,
              taskId = taskId,
              contourIdentity = activeRevealIdentity ?: return@withFrameNanos,
              drawIdentity = activeDrawIdentity ?: return@withFrameNanos,
              replayToken = replayToken.toLong(),
              layoutRevision = layoutRevision,
            ),
            receipt.frameTimestampNs,
          )
        }
        if (progress.completedAtNs != null && !stableReported) {
          stableReported = true
          val revealKey = activeRevealIdentity ?: return@withFrameNanos
          val stableStart = progress.stableStartNs ?: return@withFrameNanos
          val activeDraw = activeDrawIdentity ?: return@withFrameNanos
          onContourStable(
            ContourGateIdentity(
              photoGenerationId = photoGenerationId,
              taskId = taskId,
              contourIdentity = revealKey,
              drawIdentity = activeDraw,
              replayToken = replayToken.toLong(),
              layoutRevision = layoutRevision,
            ),
            stableStart,
            progress.completedAtNs,
          )
        }
        if (!stableReported && !gateTimeoutReported && currentMs >= totalWindowMs + 5_000f) {
          val revealKey = activeRevealIdentity
          val activeDraw = activeDrawIdentity
          if (revealKey != null && activeDraw != null) {
            gateTimeoutReported = true
            latestOnGateTimeout(
              ContourGateIdentity(
                photoGenerationId = photoGenerationId,
                taskId = taskId,
                contourIdentity = revealKey,
                drawIdentity = activeDraw,
                replayToken = replayToken.toLong(),
                layoutRevision = layoutRevision,
              ),
              if (receiptReported) "CONTOUR_STABILITY_TIMEOUT" else "CONTOUR_DRAW_TIMEOUT",
            )
          }
        }
      }
    }
  }

  return state
}
