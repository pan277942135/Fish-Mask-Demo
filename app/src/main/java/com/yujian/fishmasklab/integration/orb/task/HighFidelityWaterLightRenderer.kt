package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.geometry.OrbGeometryBuilder
import com.yujian.fishmasklab.integration.orb.gl.GlMesh
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.HighFidelityWaterLightShaders

/**
 * Architecture-level replacement for the legacy thin-line F2 perimeter waterlight.
 *
 * Draws a single additive full-screen pass that synthesises a volumetric, three-layer
 * emissive band around the photo rounded rectangle via an SDF. The band genuinely glows
 * above the bright underwater scene because it is composited with GL_ONE, GL_ONE.
 *
 * Causality: [coverage] is fed from the production Task Energy / B15 coverage state, so
 * zero coverage produces exactly zero emission and every ablation-gate semantic survives.
 */
class HighFidelityWaterLightRenderer {

  data class DrawStats(
    val drawCalls: Int = 0,
    val shaderLinked: Boolean = false,
  )

  private var program: GlShaderProgram? = null
  private var quad: GlMesh? = null
  var lastDrawStats: DrawStats = DrawStats()
    private set

  fun init() {
    if (program != null) return
    program = GlShaderProgram(
      HighFidelityWaterLightShaders.FULLSCREEN_VERT,
      HighFidelityWaterLightShaders.PERIMETER_GLOW_FRAG,
      "HighFidelityPerimeterGlow",
    )
    quad = OrbGeometryBuilder.createFullscreenQuad()
  }

  /**
   * @param coverage 0..1 causal gate: B15 coverage * reveal. Zero => no emission.
   * @param reveal 0..1 growth of the band around the perimeter.
   */
  fun draw(
    photo: PhotoFrameGeometry,
    surfaceWidthPx: Int,
    surfaceHeightPx: Int,
    coverage: Float,
    reveal: Float,
    flowTimeSec: Float,
    intensity: Float = 1.0f,
  ) {
    val p = program ?: return
    val q = quad ?: return
    if (coverage <= 0.001f || intensity <= 0f) {
      lastDrawStats = DrawStats(shaderLinked = true)
      return
    }

    val prevBlend = GLES30.glIsEnabled(GLES30.GL_BLEND)
    val prevSrc = IntArray(1); val prevDst = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_RGB, prevSrc, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_RGB, prevDst, 0)

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    // Additive: the emissive band only ever brightens the scene, never darkens it.
    GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)

    p.use()
    p.setVec2("uSurface", surfaceWidthPx.toFloat(), surfaceHeightPx.toFloat())
    p.setVec4(
      "uPhotoRect",
      photo.leftPx, photo.topPx, photo.rightPx, photo.bottomPx,
    )
    p.setFloat("uRadius", photo.clampedCornerRadiusPx)
    p.setFloat("uCoverage", coverage.coerceIn(0f, 1f))
    p.setFloat("uReveal", reveal.coerceIn(0f, 1f))
    p.setFloat("uFlowTime", flowTimeSec)
    p.setFloat("uIntensity", intensity)

    q.draw()

    // Restore previous blend state so subsequent passes are unaffected.
    if (!prevBlend) {
      GLES30.glDisable(GLES30.GL_BLEND)
    } else {
      GLES30.glBlendFunc(prevSrc[0], prevDst[0])
    }
    GLES30.glDepthMask(true)

    lastDrawStats = DrawStats(drawCalls = 1, shaderLinked = true)
  }

  fun release() {
    program?.release(); program = null
    quad?.release(); quad = null
    lastDrawStats = DrawStats()
  }
}
