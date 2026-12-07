package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.gl.GlBufferUtils
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram

/**
 * Snapshot of real GPU draw metrics for [TaskEnergyRibbonRenderer].
 */
data class TaskRibbonDrawStats(
  val vertexCount: Int = 0,
  val drawCalls: Int = 0,
  val shaderLinked: Boolean = false,
  val vaoIds: List<Int> = emptyList(),
  val vboIds: List<Int> = emptyList(),
  val particleCount: Int = 0,
  val particleDrawCalls: Int = 0,
)

/**
 * GPU renderer for the 4 independent Task Energy liquid ribbons released from the Orb
 * toward Photo Bottom Center (strictly separate from the 5 frozen Resident ribbons!).
 *
 * Supports P0-4 screen-space liquid refraction via a separate refraction snapshot texture
 * and G1 GPU visibility diagnostic modes (`GEOMETRY_MAGENTA`, `ALPHA_HEATMAP`, layer isolation).
 */
class TaskEnergyRibbonRenderer {

  private class StreamGpuMesh(
    val spec: TaskStreamSpec,
    var vao: Int = 0,
    var vbo: Int = 0,
    var vertexCount: Int = 0,
  )

  private var program: GlShaderProgram? = null
  private var streams: List<StreamGpuMesh> = emptyList()
  private var cachedLayout: TaskSceneLayoutSnapshot? = null
  private var stageAssets: Stage04_05GpuAssets? = null
  private var particleProgram: GlShaderProgram? = null
  private var particleVao: Int = 0
  private var particleVbo: Int = 0
  private val energyParticleVertices = FloatArray(MAX_ENERGY_PARTICLES * PARTICLE_STRIDE_FLOATS)
  var lastDrawStats: TaskRibbonDrawStats = TaskRibbonDrawStats()
    private set

  fun init(stage04_05Assets: Stage04_05GpuAssets? = null) {
    release()
    stageAssets = stage04_05Assets
    streams = TaskEnergyGeometry.buildDefaultStreams(stage04_05Assets).map { StreamGpuMesh(it) }
    program = GlShaderProgram(
      TaskWaterLightShaders.TASK_RIBBON_VERT,
      TaskWaterLightShaders.TASK_RIBBON_FRAG,
      "TaskEnergyRibbons",
    )
    particleProgram = GlShaderProgram(
      TaskWaterLightShaders.TASK_SPARKLE_VERT,
      TaskWaterLightShaders.TASK_SPARKLE_FRAG,
      "Stage04EnergyParticles",
    )
    val vaos = IntArray(streams.size)
    val vbos = IntArray(streams.size)
    GLES30.glGenVertexArrays(streams.size, vaos, 0)
    GLES30.glGenBuffers(streams.size, vbos, 0)
    for (i in streams.indices) {
      streams[i].vao = vaos[i]
      streams[i].vbo = vbos[i]
    }
    val particleVaos = IntArray(1)
    val particleVbos = IntArray(1)
    GLES30.glGenVertexArrays(1, particleVaos, 0)
    GLES30.glGenBuffers(1, particleVbos, 0)
    particleVao = particleVaos[0]
    particleVbo = particleVbos[0]
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      energyParticleVertices.size * Float.SIZE_BYTES,
      null,
      GLES30.GL_STREAM_DRAW,
    )
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
  }

  fun draw(
    layout: TaskSceneLayoutSnapshot,
    snapshot: TaskEnergySnapshot,
    hdrScale: Float,
    refractionTexId: Int = 0,
    fboWidth: Int = layout.surfaceWidthPx,
    fboHeight: Int = layout.surfaceHeightPx,
    debugOptions: TaskRenderDebugOptions = TaskRenderDebugOptions.Default,
    assetIdentity: Stage04_05FrameIdentity? = null,
  ) {
    val prog = program
    if (prog == null || snapshot.releaseProgress <= 0.002f || !debugOptions.isTaskEnergyEnabled) {
      lastDrawStats = TaskRibbonDrawStats(
        vertexCount = 0,
        drawCalls = 0,
        shaderLinked = prog != null,
        vaoIds = streams.map { it.vao },
        vboIds = streams.map { it.vbo },
      )
      return
    }
    rebuildGeometryIfNeeded(layout)

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

    prog.use()
    val hasRefraction = refractionTexId != 0
    if (hasRefraction) {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, refractionTexId)
      prog.setInt("uTaskRefractionTex", 0)
    }
    prog.setInt("uHasRefractionTex", if (hasRefraction) 1 else 0)
    prog.setVec2("uFboSize", fboWidth.coerceAtLeast(1).toFloat(), fboHeight.coerceAtLeast(1).toFloat())
    prog.setFloat("uRefractionPx", DEFAULT_REFRACTION_PX)
    prog.setFloat("uRefractionStrength", DEFAULT_REFRACTION_STRENGTH)
    prog.setInt("uTaskVisualDebug", debugOptions.mode.shaderDebugId)
    prog.setFloat("uFlowTime", snapshot.flowTimeSec)
    prog.setFloat("uHdrScale", hdrScale)
    val assets = stageAssets
    val f1Material = assets != null &&
      assets.texture("A08") != 0 && assets.texture("A10") != 0 && assets.texture("A11") != 0 &&
      assets.texture("A12") != 0 && assets.texture("A13") != 0
    prog.setInt("uUseStage04Material", if (f1Material) 1 else 0)
    prog.setFloat("uStageAlphaCap", assets?.materialBindings?.energyAlphaCap ?: 0.82f)
    if (f1Material) {
      val activeAssets = requireNotNull(assets)
      bindMaterialTexture(1, activeAssets.texture("A10"), prog, "uEnergyFlowTex")
      bindMaterialTexture(2, activeAssets.texture("A11"), prog, "uEnergyNormalTex")
      bindMaterialTexture(3, activeAssets.texture("A12"), prog, "uEnergyCoverageTex")
      bindMaterialTexture(4, activeAssets.texture("A13"), prog, "uEnergyColorLut")
      bindMaterialTexture(5, activeAssets.texture("A08"), prog, "uSourceGlowMask")
      assetIdentity?.let { identity ->
        listOf(
          "A08" to "source_glow_mask",
          "A10" to "flow_map",
          "A11" to "normal_map",
          "A12" to "A12_energy_alpha_mask_l.png",
          "A13" to "color_lut",
        ).forEach { (id, hint) ->
          activeAssets.markConsumed(
            id, hint, identity.frameId, identity.photoGenerationId, identity.taskId,
            identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
          )
        }
        activeAssets.markConsumed(
          "A01", "A01_emitter_contact_anchors", identity.frameId, identity.photoGenerationId, identity.taskId,
          identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
        )
        activeAssets.markConsumed(
          "A14", "A14_path_geometry.json", identity.frameId, identity.photoGenerationId, identity.taskId,
          identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
        )
        activeAssets.markConsumed(
          "A15", "A15_material_binding_v1.1", identity.frameId, identity.photoGenerationId, identity.taskId,
          identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
        )
      }
    }

    var drawnVerts = 0
    var drawnCalls = 0

    // Draw secondary wisps first, then main icy-blue S-stream on top
    for ((idx, item) in streams.withIndex()) {
      if (item.vertexCount <= 0 || item.vao == 0) continue
      val isMain = item.spec.kind == TaskStreamKind.MAIN_ICE_STREAM
      if (isMain && !debugOptions.showMainStream) continue
      if (!isMain && !debugOptions.showSecondaryStreams) continue

      // Each accompanying stream reveals smoothly with its own natural reach while main hits 1.0 at KF02
      val effectiveReveal = (snapshot.releaseProgress * item.spec.reachFraction).coerceIn(0f, 1f)
      prog.setInt("uStreamKind", item.spec.kind.shaderStyleId)
      prog.setFloat("uStreamPhase", idx * 1.65f)
      prog.setFloat("uReveal", effectiveReveal)
      prog.setFloat("uFlowSpeed", item.spec.flowSpeed)

      GLES30.glBindVertexArray(item.vao)
      GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, item.vertexCount)
      drawnVerts += item.vertexCount
      drawnCalls++
      if (f1Material && assetIdentity != null) {
        item.spec.sourceAssetId?.let { sourceId ->
          assets?.markConsumed(
            sourceId, sourceId + "_", assetIdentity.frameId, assetIdentity.photoGenerationId, assetIdentity.taskId,
            assetIdentity.hostInstanceId, assetIdentity.sessionId, assetIdentity.layoutRevision, assetIdentity.replayToken,
          )
        }
      }
    }
    GLES30.glBindVertexArray(0)
    if (hasRefraction) {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }
    val particleCount = drawEnergyParticles(layout, snapshot, assetIdentity, debugOptions)
    if (f1Material) {
      for (unit in 1..5) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
      }
    }

    lastDrawStats = TaskRibbonDrawStats(
      vertexCount = drawnVerts,
      drawCalls = drawnCalls,
      shaderLinked = true,
      vaoIds = streams.map { it.vao },
      vboIds = streams.map { it.vbo },
      particleCount = particleCount,
      particleDrawCalls = if (particleCount > 0) 2 else 0,
    )
  }

  private fun drawEnergyParticles(
    layout: TaskSceneLayoutSnapshot,
    snapshot: TaskEnergySnapshot,
    identity: Stage04_05FrameIdentity?,
    debugOptions: TaskRenderDebugOptions,
  ): Int {
    val assets = stageAssets ?: return 0
    val shader = particleProgram ?: return 0
    val identityValue = identity ?: return 0
    val main = streams.firstOrNull { it.spec.kind == TaskStreamKind.MAIN_ICE_STREAM } ?: return 0
    if (snapshot.releaseProgress <= 0.06f || particleVao == 0 || particleVbo == 0) return 0
    var count = 0
    fun emit(index: Int, atlasPhase: Float, speed: Float, sizePx: Float, alpha: Float) {
      val progress = fractional(snapshot.flowTimeSec * speed + atlasPhase) * snapshot.releaseProgress
      val point = TaskEnergyGeometry.evaluateEmissionBlendedPx(main.spec, layout, progress)
      if (!point.isFinite()) return
      val offset = count * PARTICLE_STRIDE_FLOATS
      energyParticleVertices[offset] = point.x / layout.surfaceWidthPx.coerceAtLeast(1) * 2f - 1f
      energyParticleVertices[offset + 1] = 1f - point.y / layout.surfaceHeightPx.coerceAtLeast(1) * 2f
      energyParticleVertices[offset + 2] = sizePx
      energyParticleVertices[offset + 3] = alpha
      energyParticleVertices[offset + 4] = 0f
      energyParticleVertices[offset + 5] = index.toFloat()
      count++
    }
    val orbDiameter = layout.orbTransform.orbDiameterPx.coerceAtLeast(48f)
    for (i in 0 until 4) emit((i * 5 + 2) % 16, i * 0.29f, 0.34f, orbDiameter * (0.052f + (i % 2) * 0.008f), 0.66f)
    val particleAtlasCount = count
    for (i in 0 until 3) emit((i * 3 + 1) % 8, i * 0.41f + 0.13f, 0.56f, orbDiameter * (0.034f + (i % 2) * 0.006f), 0.70f)
    if (count == 0) return 0

    shader.use()
    shader.setInt("uUseQuad", 0)
    shader.setFloat("uHdrScale", 1f)
    shader.setInt("uTaskVisualDebug", debugOptions.mode.shaderDebugId)
    shader.setInt("uDirectDisplayLdr", 1)
    shader.setInt("uUseDropletAtlas", 1)
    GLES30.glBindVertexArray(particleVao)
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
    val stride = PARTICLE_STRIDE_FLOATS * Float.SIZE_BYTES
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 2 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(2)
    GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 3 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(3)
    GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 4 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(4)
    GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, stride, 5 * Float.SIZE_BYTES)
    GLES30.glBufferSubData(
      GLES30.GL_ARRAY_BUFFER,
      0,
      count * stride,
      GlBufferUtils.toFloatBuffer(energyParticleVertices.copyOf(count * PARTICLE_STRIDE_FLOATS)),
    )
    shader.setInt("uDropletAtlas", 0)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    assets.texture("A06").takeIf { it != 0 }?.let { texture ->
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
      val grid = assets.atlasGrid("A06")
      shader.setInt("uAtlasColumns", grid.first)
      shader.setInt("uAtlasRows", grid.second)
      GLES30.glDrawArrays(GLES30.GL_POINTS, 0, particleAtlasCount)
      assets.markConsumed(
        "A06", "A06_energy_particle_atlas", identityValue.frameId, identityValue.photoGenerationId,
        identityValue.taskId, identityValue.hostInstanceId, identityValue.sessionId,
        identityValue.layoutRevision, identityValue.replayToken, "uDropletAtlas", "orb_energy.particle_atlas",
        particleAtlasCount.toLong(),
      )
    }
    assets.texture("A07").takeIf { it != 0 }?.let { texture ->
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
      val grid = assets.atlasGrid("A07")
      shader.setInt("uAtlasColumns", grid.first)
      shader.setInt("uAtlasRows", grid.second)
      GLES30.glDrawArrays(GLES30.GL_POINTS, particleAtlasCount, count - particleAtlasCount)
      assets.markConsumed(
        "A07", "A07_water_droplet_atlas", identityValue.frameId, identityValue.photoGenerationId,
        identityValue.taskId, identityValue.hostInstanceId, identityValue.sessionId,
        identityValue.layoutRevision, identityValue.replayToken, "uDropletAtlas", "orb_energy.droplet_atlas",
        (count - particleAtlasCount).toLong(),
      )
    }
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    GLES30.glBindVertexArray(0)
    return count
  }

  private fun bindMaterialTexture(unit: Int, textureId: Int, shader: GlShaderProgram, uniform: String) {
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    shader.setInt(uniform, unit)
  }

  private fun fractional(value: Float): Float = value - kotlin.math.floor(value)

  private fun rebuildGeometryIfNeeded(layout: TaskSceneLayoutSnapshot) {
    if (cachedLayout == layout) return
    cachedLayout = layout

    val strideBytes = TaskEnergyGeometry.FLOATS_PER_VERTEX * 4
    for (item in streams) {
      if (item.vao == 0 || item.vbo == 0) continue
      val verts = TaskEnergyGeometry.buildRibbonVerticesNdc(item.spec, layout)
      item.vertexCount = verts.size / TaskEnergyGeometry.FLOATS_PER_VERTEX

      GLES30.glBindVertexArray(item.vao)
      GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, item.vbo)
      GLES30.glBufferData(
        GLES30.GL_ARRAY_BUFFER,
        verts.size * 4,
        GlBufferUtils.toFloatBuffer(verts),
        GLES30.GL_DYNAMIC_DRAW,
      )
      GLES30.glEnableVertexAttribArray(0)
      GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
      GLES30.glEnableVertexAttribArray(1)
      GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, strideBytes, 8)
      GLES30.glEnableVertexAttribArray(2)
      GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 16)
      GLES30.glEnableVertexAttribArray(3)
      GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 20)
      GLES30.glEnableVertexAttribArray(4)
      GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, strideBytes, 24)
    }
    GLES30.glBindVertexArray(0)
  }

  fun release() {
    program?.release()
    program = null
    particleProgram?.release()
    particleProgram = null
    val vaos = streams.map { it.vao }.filter { it != 0 }.toIntArray()
    val vbos = streams.map { it.vbo }.filter { it != 0 }.toIntArray()
    if (vaos.isNotEmpty()) GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
    if (vbos.isNotEmpty()) GLES30.glDeleteBuffers(vbos.size, vbos, 0)
    for (s in streams) {
      s.vao = 0
      s.vbo = 0
      s.vertexCount = 0
    }
    cachedLayout = null
    stageAssets = null
    if (particleVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(particleVao), 0)
    if (particleVbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(particleVbo), 0)
    particleVao = 0
    particleVbo = 0
    lastDrawStats = TaskRibbonDrawStats()
  }

  companion object {
    const val DEFAULT_REFRACTION_PX = 1.0f
    const val DEFAULT_REFRACTION_STRENGTH = 0.35f
    private const val PARTICLE_STRIDE_FLOATS = 6
    private const val MAX_ENERGY_PARTICLES = 7
  }
}
