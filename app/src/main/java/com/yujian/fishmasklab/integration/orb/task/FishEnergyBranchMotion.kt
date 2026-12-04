package com.yujian.fishmasklab.integration.orb.task

import kotlin.math.max

enum class FishEnergyBranchMotionPhase {
  EXTENDING,
  ARRIVAL,
  LOCAL_RETRACTING,
  COMPLETED,
}

data class FishEnergyBranchMotionState(
  val phase: FishEnergyBranchMotionPhase,
  val branchProgress: Float,
  val renderProgress: Float,
  val arrivalReached: Boolean,
  val phaseElapsedMs: Long,
)

/** Pure timing contract for the single live contour-derived branch. */
object FishEnergyBranchMotion {
  const val EXTEND_DURATION_MS = 400L
  const val LOCAL_RETRACT_DURATION_MS = 820L
  private const val RETRACT_TO_PROGRESS = 0f

  fun evaluate(elapsedSinceStartMs: Long, arrivalAcceptedAtMs: Long?): FishEnergyBranchMotionState {
    val elapsed = max(0L, elapsedSinceStartMs)
    if (elapsed < EXTEND_DURATION_MS) {
      val linear = elapsed.toFloat() / EXTEND_DURATION_MS
      val eased = linear * linear * (3f - 2f * linear)
      return FishEnergyBranchMotionState(
        phase = FishEnergyBranchMotionPhase.EXTENDING,
        branchProgress = eased.coerceIn(0f, 1f),
        renderProgress = eased.coerceIn(0f, 1f),
        arrivalReached = false,
        phaseElapsedMs = elapsed,
      )
    }
    if (arrivalAcceptedAtMs == null) {
      return FishEnergyBranchMotionState(
        phase = FishEnergyBranchMotionPhase.ARRIVAL,
        branchProgress = 1f,
        renderProgress = 1f,
        arrivalReached = true,
        phaseElapsedMs = elapsed - EXTEND_DURATION_MS,
      )
    }
    val retractElapsed = max(0L, elapsed - arrivalAcceptedAtMs)
    if (retractElapsed >= LOCAL_RETRACT_DURATION_MS) {
      return FishEnergyBranchMotionState(
        phase = FishEnergyBranchMotionPhase.COMPLETED,
        branchProgress = 1f,
        renderProgress = 0f,
        arrivalReached = false,
        phaseElapsedMs = retractElapsed,
      )
    }
    val t = retractElapsed.toFloat() / LOCAL_RETRACT_DURATION_MS
    val eased = t * t * (3f - 2f * t)
    return FishEnergyBranchMotionState(
      phase = FishEnergyBranchMotionPhase.LOCAL_RETRACTING,
      branchProgress = 1f,
      renderProgress = (1f - (1f - RETRACT_TO_PROGRESS) * eased).coerceIn(RETRACT_TO_PROGRESS, 1f),
      arrivalReached = false,
      phaseElapsedMs = retractElapsed,
    )
  }
}
