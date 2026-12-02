package com.yujian.fishmasklab.integration.orb.task

/** Foreground time accumulator shared by visual deadlines; long lifecycle/frame gaps are excluded. */
internal class ForegroundGateClock(private val maxCountedFrameGapNs: Long) {
  private var lastFrameWallNs: Long = 0L
  var elapsedNs: Long = 0L
    private set

  fun advance(nowNs: Long, paused: Boolean): Long {
    val previous = lastFrameWallNs
    lastFrameWallNs = nowNs
    if (paused || previous <= 0L || nowNs <= previous) return elapsedNs
    val delta = nowNs - previous
    if (delta <= maxCountedFrameGapNs) elapsedNs += delta
    return elapsedNs
  }

  fun reset() {
    lastFrameWallNs = 0L
    elapsedNs = 0L
  }
}

/** Selects only the existing real-contour Canvas fallback for a current valid contour. */
internal object VisualRuntimeFallbackPolicy {
  fun requiresContourFallback(
    realContourReady: Boolean,
    status: Tab2WaterWorldRuntimeStatus,
  ): Boolean {
    if (!realContourReady) return false
    val modules = status.moduleStatuses
    fun failed(name: String) = modules[name]?.state in setOf(VisualModuleState.FAILED, VisualModuleState.CONTEXT_LOST)
    return failed("FishEnergyBranch") || failed("Perimeter") || failed("TaskEnergy") ||
      requiresComposePhoto(status)
  }

  fun requiresComposePhoto(status: Tab2WaterWorldRuntimeStatus): Boolean {
    val modules = status.moduleStatuses
    fun failed(name: String) = modules[name]?.state in setOf(VisualModuleState.FAILED, VisualModuleState.CONTEXT_LOST)
    return failed("Background") || failed("PhotoTexture") || failed("PhotoDisplay") || failed("LiveLayout") ||
      failed("GLHost") || status.failureModule in setOf("SurfaceResize", "FrameCoordinator")
  }
}
