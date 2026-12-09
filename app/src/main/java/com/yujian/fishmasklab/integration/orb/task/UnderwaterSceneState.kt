package com.yujian.fishmasklab.integration.orb.task

import kotlin.math.cos
import kotlin.math.sin

/**
 * P0-1 — the single shared underwater scene state.
 *
 * HARD RULE (user spec): water (blue), aquatic grass (green) and sunlight (gold) must all
 * read from ONE coordinate system, ONE lighting environment and ONE motion clock. No renderer
 * is allowed to own a private light direction or a private time. This class is that single
 * source of truth, constructed once per frame in [Tab2WaterWorldSceneRenderer] and passed to
 * the water / grass / sunlight passes unchanged.
 *
 * Coordinate system: GPU surface physical pixels, origin = top-left, +X right, +Y down
 * (identical to [PhotoFrameGeometry] and every existing F2 renderer).
 */
data class UnderwaterSceneState(
  /** Shared clock in seconds, driven from Task Energy flowTimeSec (never a per-pass timer). */
  val timeSec: Float,
  /** Surface size in physical pixels, shared by every pass. */
  val surfaceWidthPx: Int,
  val surfaceHeightPx: Int,
  /** Shared, authoritative photo rectangle in the same coordinate system. */
  val photo: PhotoFrameGeometry,
  /** Causal coverage gate (B15 coverage * P01 water body * reveal), 0..1. */
  val coverage: Float,
  /**
   * Water current direction in screen space (unit-ish vector, +Y down). All flowing water,
   * grass sway and caustic drift derive their phase from this single field.
   */
  val currentDir: Vec2,
  /** Current speed multiplier; shared so water / grass / caustics move in lockstep. */
  val currentSpeed: Float,
  /**
   * Sun direction in the same "screen-tangent" convention used by the existing production
   * material shader `normalize(vec3(-0.32, 0.48, 0.82))`: x right, y down-in-screen but
   * +z toward the viewer. Sun comes from upper-left, so screen x<0, y<0, z>0.
   * Kept as a normalized triple so both 2D highlight placement and 3D N·L shading agree.
   */
  val sunDirX: Float,
  val sunDirY: Float,
  val sunDirZ: Float,
) {
  fun isValid(): Boolean =
    timeSec.isFinite() && surfaceWidthPx > 0 && surfaceHeightPx > 0 && photo.isValid() &&
      coverage.isFinite() && currentDir.isFinite() && currentSpeed.isFinite() &&
      sunDirX.isFinite() && sunDirY.isFinite() && sunDirZ.isFinite()

  /**
   * Shared water-current phase at a world-space point. Water band ripples, grass sway and
   * caustic drift all call this with their own position but the SAME state, guaranteeing that
   * the three elements obey one motion logic.
   */
  fun currentPhaseAt(xPx: Float, yPx: Float): Float {
    val along = (xPx * currentDir.x + yPx * currentDir.y) * 0.01f
    return along - timeSec * currentSpeed
  }

  companion object {
    /** Canonical sun direction, matched to the production material shader's lightDir. */
    const val SUN_X = -0.32f
    const val SUN_Y = 0.48f
    const val SUN_Z = 0.82f

    /** Canonical gentle rightward-and-down current shared by water / grass / caustics. */
    val CANONICAL_CURRENT: Vec2 = Vec2(0.86f, 0.51f).normalized()
    const val CANONICAL_CURRENT_SPEED = 1.0f

    /**
     * Builds the shared state from the per-frame inputs that already exist in the scene
     * renderer. [coverageGate] is the same B15*P01*reveal gate the legacy passes use.
     */
    fun create(
      timeSec: Float,
      surfaceWidthPx: Int,
      surfaceHeightPx: Int,
      photo: PhotoFrameGeometry,
      coverageGate: Float,
      currentDir: Vec2 = CANONICAL_CURRENT,
      currentSpeed: Float = CANONICAL_CURRENT_SPEED,
    ): UnderwaterSceneState = UnderwaterSceneState(
      timeSec = timeSec,
      surfaceWidthPx = surfaceWidthPx,
      surfaceHeightPx = surfaceHeightPx,
      photo = photo,
      coverage = coverageGate.coerceIn(0f, 1f),
      currentDir = currentDir.normalized(),
      currentSpeed = currentSpeed,
      sunDirX = SUN_X,
      sunDirY = SUN_Y,
      sunDirZ = SUN_Z,
    )

    /** Unit-length sway offset for grass, derived from the shared clock and position. */
    fun swayOffset(state: UnderwaterSceneState, xPx: Float, yPx: Float, phase: Float): Float {
      val p = state.currentPhaseAt(xPx, yPx)
      return sin(p * 2.0f + phase) * 0.7f + sin(p * 3.7f - phase) * 0.3f
    }

    @Suppress("UNUSED_PARAMETER")
    fun causticDrift(state: UnderwaterSceneState, xPx: Float, yPx: Float): Float {
      val p = state.currentPhaseAt(xPx, yPx)
      return cos(p * 1.6f) * 0.5f + 0.5f
    }
  }
}
