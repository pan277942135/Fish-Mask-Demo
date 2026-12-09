package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.WaterGrassShaders

/**
 * P0-3 — renderer for green aquatic GRASS (ecology only).
 *
 * Draws procedural blade/stem geometry that grows along the photo band edges and the lower
 * water line. Every blade bends with the SHARED current clock from [UnderwaterSceneState], so
 * grass sways under the same motion logic as the water band and the sunlight caustics. It never
 * acts as the water band and never fakes refraction.
 *
 * Causality: [state.coverage] is the shared gate; zero coverage produces zero grass.
 */
class WaterGrassRenderer {

  data class DrawStats(val drawCalls: Int = 0, val bladeCount: Int = 0, val shaderLinked: Boolean = false)

  private var program: GlShaderProgram? = null
  private var vao = 0
  var lastDrawStats: DrawStats = DrawStats()
    private set

  fun init() {
    if (program != null) return
    program = GlShaderProgram(
      WaterGrassShaders.GRASS_VERT,
      WaterGrassShaders.GRASS_FRAG,
      "UnderwaterWaterGrass",
    )
    val vaos = IntArray(1)
    GLES30.glGenVertexArrays(1, vaos, 0)
    vao = vaos[0]
  }

  fun draw(state: UnderwaterSceneState, bladeCount: Int = DEFAULT_BLADE_COUNT, segments: Int = DEFAULT_SEGMENTS) {
    val p = program ?: return
    if (vao == 0 || !state.isValid() || state.coverage <= 0.001f || bladeCount <= 0) {
      lastDrawStats = DrawStats(shaderLinked = program != null)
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
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

    p.use()
    p.setVec2("uSurface", state.surfaceWidthPx.toFloat(), state.surfaceHeightPx.toFloat())
    p.setVec4("uPhotoRect", state.photo.leftPx, state.photo.topPx, state.photo.rightPx, state.photo.bottomPx)
    p.setFloat("uRadius", state.photo.clampedCornerRadiusPx)
    p.setFloat("uTime", state.timeSec)
    p.setVec2("uCurrentDir", state.currentDir.x, state.currentDir.y)
    p.setFloat("uLeafCount", bladeCount.toFloat())
    p.setFloat("uSegments", segments.toFloat())
    p.setFloat("uBladeHeightPx", state.surfaceHeightPx * BLADE_HEIGHT_RATIO)
    p.setFloat("uCoverage", state.coverage.coerceIn(0f, 1f))
    p.setVec3("uSunDir", state.sunDirX, state.sunDirY, state.sunDirZ)

    GLES30.glBindVertexArray(vao)
    val verticesPerBlade = segments * 2
    var drawn = 0
    for (leaf in 0 until bladeCount) {
      GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, leaf * verticesPerBlade, verticesPerBlade)
      drawn++
    }
    GLES30.glBindVertexArray(0)

    if (!prevBlend) GLES30.glDisable(GLES30.GL_BLEND)
    else GLES30.glBlendFunc(prevSrc[0], prevDst[0])
    GLES30.glDepthMask(true)

    lastDrawStats = DrawStats(drawCalls = drawn, bladeCount = drawn, shaderLinked = true)
  }

  fun release() {
    program?.release(); program = null
    if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    vao = 0
    lastDrawStats = DrawStats()
  }

  companion object {
    const val DEFAULT_BLADE_COUNT = 48
    const val DEFAULT_SEGMENTS = 8
    const val BLADE_HEIGHT_RATIO = 0.075f
  }
}
