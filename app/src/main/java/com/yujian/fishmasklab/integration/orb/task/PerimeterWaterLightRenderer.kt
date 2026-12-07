package com.yujian.fishmasklab.integration.orb.task

import android.content.res.AssetManager
import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.gl.GlBufferUtils
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.PI
import kotlin.math.sin

/**
 * Calibrated KF04-standard restrained liquid material parameters for the rounded-photo
 * perimeter waterlight (never thick neon stroke; strictly translucent layered liquid!).
 *
 * All per-layer scale factors are explicitly bound via `uniform float uLayerAlphaScale`
 * in `PERIMETER_RIBBON_FRAG`, with post-scale frozen caps strictly enforced:
 *   L1 <= 0.38, L2 <= 0.24, L3 <= 0.50.
 */
data class PerimeterWaterLightMaterial(
  val l1IceAlphaScale: Float = 1.25f,
  val l2EmeraldAlphaScale: Float = 1.15f,
  val l3GoldAlphaScale: Float = 1.10f,
  val v2L1VisibilityBoost: Float = 1f,
  val v2L2VisibilityBoost: Float = 1f,
  val v2L3VisibilityBoost: Float = 1f,
  val dropletCountPerSide: Int = 11,
  val widthProfile: PerimeterRibbonWidthProfile = PerimeterRibbonWidthProfile.LEGACY_6KF_FROZEN,
  val l1AlphaCapOverride: Float = 0f,
  val l2AlphaCapOverride: Float = 0f,
  val l3AlphaCapOverride: Float = 0f,
  val directDisplayLdr: Boolean = false,
) {
  fun alphaScaleFor(layer: PerimeterRibbonLayer): Float = when (layer) {
    PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> l1IceAlphaScale
    PerimeterRibbonLayer.L2_EMERALD_VEIL -> l2EmeraldAlphaScale
    PerimeterRibbonLayer.L3_GOLD_FILAMENT -> l3GoldAlphaScale
  }

  fun v2VisibilityBoostFor(layer: PerimeterRibbonLayer): Float = when (layer) {
    PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> v2L1VisibilityBoost
    PerimeterRibbonLayer.L2_EMERALD_VEIL -> v2L2VisibilityBoost
    PerimeterRibbonLayer.L3_GOLD_FILAMENT -> v2L3VisibilityBoost
  }

  fun alphaCapOverrideFor(layer: PerimeterRibbonLayer): Float = when (layer) {
    PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> l1AlphaCapOverride
    PerimeterRibbonLayer.L2_EMERALD_VEIL -> l2AlphaCapOverride
    PerimeterRibbonLayer.L3_GOLD_FILAMENT -> l3AlphaCapOverride
  }

  fun effectiveAlphaCapFor(layer: PerimeterRibbonLayer): Float {
    val override = alphaCapOverrideFor(layer)
    val frozen = when (layer) {
      PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> FROZEN_CAP_L1_ALPHA
      PerimeterRibbonLayer.L2_EMERALD_VEIL -> FROZEN_CAP_L2_ALPHA
      PerimeterRibbonLayer.L3_GOLD_FILAMENT -> FROZEN_CAP_L3_ALPHA
    }
    return if (override > 0f) minOf(frozen, override) else frozen
  }

  companion object {
    const val FROZEN_CAP_L1_ALPHA = 0.38f
    const val FROZEN_CAP_L2_ALPHA = 0.24f
    const val FROZEN_CAP_L3_ALPHA = 0.50f

    const val TAB2_V22_CAP_L1_ALPHA = FROZEN_CAP_L1_ALPHA
    const val TAB2_V22_CAP_L2_ALPHA = 0.20f
    const val TAB2_V22_CAP_L3_ALPHA = FROZEN_CAP_L3_ALPHA

    /**
     * Independent Tab 2 V2.2 slender material profile calibrated for direct sRGB framebuffer
     * display, staying within the frozen translucent alpha ceilings and retaining sparse,
     * irregular L4 droplets.
     */
    val Tab2V22 = PerimeterWaterLightMaterial(
      l1IceAlphaScale = 1.0f,
      l2EmeraldAlphaScale = 0.86f,
      l3GoldAlphaScale = 1.50f,
      // Keep authored texture detail visible while retaining the frozen translucent ceilings.
      v2L1VisibilityBoost = 2.0f,
      v2L2VisibilityBoost = 3.0f,
      v2L3VisibilityBoost = 2.0f,
      dropletCountPerSide = 10,
      widthProfile = PerimeterRibbonWidthProfile.TAB2_V22_SLENDER,
      l1AlphaCapOverride = TAB2_V22_CAP_L1_ALPHA,
      l2AlphaCapOverride = TAB2_V22_CAP_L2_ALPHA,
      l3AlphaCapOverride = TAB2_V22_CAP_L3_ALPHA,
      directDisplayLdr = true,
    )
  }
}

/**
 * Snapshot of real GPU draw metrics for [PerimeterWaterLightRenderer].
 */
data class PerimeterDrawStats(
  val vertexCount: Int = 0,
  val drawCalls: Int = 0,
  val shaderLinked: Boolean = false,
  val vaoIds: List<Int> = emptyList(),
  val vboIds: List<Int> = emptyList(),
  val sparkleCount: Int = 0,
  val sparkleDrawCalls: Int = 0,
  val usedQuadFallback: Boolean = false,
  val maxAliasedPointSizePx: Float = 64f,
  val refractionEnabled: Boolean = false,
  val refractionTexId: Int = 0,
  val usedV2Material: Boolean = false,
  val boundMaterialTextureIds: List<Int> = emptyList(),
  val layerDrawCalls: Map<String, Int> = emptyMap(),
  val perimeterDropletCount: Int = 0,
  val contactHighlightCount: Int = 0,
  val contactHighlightVertexCount: Int = 0,
  val contactHighlightDrawCalls: Int = 0,
  val taskChannelDropletCount: Int = 0,
  val joinHighlightCount: Int = 0,
  val independentMeshDraws: Int = 0,
  val independentMeshIds: List<String> = emptyList(),
  val geometryFingerprints: Map<String, String> = emptyMap(),
  val f2MeshVertexCounts: Map<String, Int> = emptyMap(),
  val f2MaterialBindings: Map<String, String> = emptyMap(),
  val debugControlPointCount: Int = 0,
  val debugInspection: Boolean = false,
)

data class PerimeterParticleCounts(
  val totalPointCount: Int,
  val perimeterDropletCount: Int,
  val contactHighlightCount: Int,
  val contactHighlightStartIndex: Int,
  val taskChannelDropletCount: Int,
  val joinHighlightCount: Int,
  val cornerSparkleCount: Int = 0,
  val sideGlintCount: Int = 0,
)

internal data class PerimeterParticlePath(
  val assetId: String,
  val geometry: PerimeterIndependentMesh,
  val baseWidthPx: Float,
)

/** Applies the admitted F0.2 perimeter-only ownership for the two revised lane candidates. */
internal fun isStage04_05PerimeterLaneActiveOnSide(resourceId: String, side: PerimeterSide): Boolean = when (resourceId) {
  "B05" -> side == PerimeterSide.LEFT
  "B06" -> side == PerimeterSide.RIGHT
  else -> true
}

/**
 * Sparse, irregular transparent crystal water droplets (L4) + compact localized KF02 bottom contact
 * starburst & KF05 top-join convergence glint, strictly anchored to [PerimeterArcLengthTable].
 *
 * Also builds screen-space quad vertices so contact/join glows NEVER truncate when a GPU reports
 * a small `GL_ALIASED_POINT_SIZE_RANGE`.
 */
class PerimeterWaterLightParticles(
  private val material: PerimeterWaterLightMaterial = PerimeterWaterLightMaterial(),
) {
  // Deterministic irregular droplet anchors (never uniform mechanical bead rows!)
  private data class DropletSeed(
    val loopU: Float,
    val outwardOffsetRatio: Float, // fraction of PhotoW strictly outside border!
    val sizeRatio: Float,
    val loopSpeed: Float,
    val direction: Float,
    val phase: Float,
    val lifetimeSec: Float,
    val spriteIndex: Float,
  )

  private val seeds: List<DropletSeed> = buildList {
    val perSide = material.dropletCountPerSide.coerceIn(1, 16)
    for (side in 0..1) {
      for (i in 0 until perSide) {
        val index = side * perSide + i
        val jitter = seedValue(index, 1)
        val laneU = ((i + 0.5f + (jitter - 0.5f) * 0.72f) / perSide).coerceIn(0.02f, 0.98f)
        val loopU = side * 0.5f + laneU * 0.5f
        add(
          DropletSeed(
            loopU = loopU,
            outwardOffsetRatio = 0.013f + seedValue(index, 2) * 0.026f,
            sizeRatio = 0.006f + seedValue(index, 3) * 0.009f,
            loopSpeed = 0.012f + seedValue(index, 4) * 0.022f,
            direction = if (seedValue(index, 5) < 0.5f) -1f else 1f,
            phase = seedValue(index, 6) * 2f * PI.toFloat(),
            lifetimeSec = 3.4f + seedValue(index, 7) * 5.2f,
            // B12 is a 4x2 atlas. Keep every generated cell within its eight authored sprites.
            spriteIndex = ((index * 7 + (seedValue(index, 8) * 8f).toInt()) % 8).toFloat(),
          ),
        )
      }
    }
  }

  // Float packing per point: posNdc(2) + sizePx + alpha + kind + atlas sprite index.
  private val pointBuffer = FloatArray(MAX_POINTS * POINT_STRIDE_FLOATS)
  private val pointUploadBuffer = ByteBuffer.allocateDirect(MAX_POINTS * POINT_STRIDE_FLOATS * 4)
    .order(ByteOrder.nativeOrder()).asFloatBuffer()
  // Screen-space quad buffer: 6 vertices * posNdc(2) + size + alpha + kind + atlas index + quadUv(2).
  private val quadBuffer = FloatArray(MAX_POINTS * 6 * QUAD_STRIDE_FLOATS)
  private val quadUploadBuffer = ByteBuffer.allocateDirect(MAX_POINTS * 6 * QUAD_STRIDE_FLOATS * 4)
    .order(ByteOrder.nativeOrder()).asFloatBuffer()

  var maxEmittedPointSizePx: Float = 0f
    private set

  /**
   * Packs active sparse L4 perimeter droplets, Task channel droplets, compact KF02 bottom contact
   * warm gold starburst + cyan ripple, and KF05/KF06 top-center convergence glint.
   * Returns active point count.
   */
  internal fun buildDynamicPoints(
    table: PerimeterArcLengthTable,
    layout: TaskSceneLayoutSnapshot,
    snapshot: TaskEnergySnapshot,
    dropletRelativeSpeed: Float = 1f,
    dropletDensityScale: Float = 1f,
    independentPaths: List<PerimeterParticlePath> = emptyList(),
    sparkleProfile: F2BoundedEmissionProfile? = null,
    includeTaskChannelDroplets: Boolean = true,
    includePerimeterDroplets: Boolean = true,
    includeCornerSparkles: Boolean = true,
    includeContactHighlights: Boolean = true,
    includeJoinHighlights: Boolean = true,
  ): PerimeterParticleCounts {
    val sw = layout.surfaceWidthPx.coerceAtLeast(1).toFloat()
    val sh = layout.surfaceHeightPx.coerceAtLeast(1).toFloat()
    val photoW = table.geometry.widthPx.coerceAtLeast(64f)
    val t = snapshot.flowTimeSec
    var count = 0
    var perimeterDropletCount = 0
    var contactHighlightCount = 0
    var contactHighlightStartIndex = -1
    var taskChannelDropletCount = 0
    var joinHighlightCount = 0
    var cornerSparkleCount = 0
    var sideGlintCount = 0
    maxEmittedPointSizePx = 0f

    fun emit(px: Vec2, sizePx: Float, alpha: Float, kind: Float, spriteIndex: Float = -1f): Boolean {
      if (count >= MAX_POINTS || alpha <= 0.005f) return false
      val clampedSize = sizePx.coerceIn(4f, 160f)
      if (clampedSize > maxEmittedPointSizePx) maxEmittedPointSizePx = clampedSize
      val o = count * POINT_STRIDE_FLOATS
      pointBuffer[o] = (px.x / sw) * 2f - 1f
      pointBuffer[o + 1] = 1f - (px.y / sh) * 2f
      pointBuffer[o + 2] = clampedSize
      pointBuffer[o + 3] = alpha.coerceIn(0f, 1f)
      pointBuffer[o + 4] = kind
      pointBuffer[o + 5] = spriteIndex
      count++
      return true
    }

    // 1. Sparse translucent droplets floating around the rising Task Energy channel (KF01-KF06)
    if (includeTaskChannelDroplets && snapshot.releaseProgress > 0.08f) {
      val orbDiam = layout.orbTransform.orbDiameterPx
      val start = layout.orbAnchorTopPx
      val end = layout.photoBottomCenterPx
      val spanY = (start.y - end.y).coerceAtLeast(1f)
      val offsetsX = floatArrayOf(-0.44f, 0.48f, -0.22f, 0.30f, -0.64f, 0.72f)
      val baseYFrac = floatArrayOf(0.20f, 0.32f, 0.52f, 0.68f, 0.40f, 0.58f)
      for (i in offsetsX.indices) {
        val driftY = (baseYFrac[i] + t * (0.06f + (i % 3) * 0.02f)) % 0.92f
        if (driftY > snapshot.releaseProgress) continue
        val p = Vec2(
          x = start.x + offsetsX[i] * orbDiam + sin(t * 1.4f + i * 2.1f) * orbDiam * 0.05f,
          y = start.y - driftY * spanY,
        )
        val sz = (photoW * (0.009f + (i % 3) * 0.0025f)).coerceAtLeast(6f)
        if (emit(p, sz, 0.54f, 0f, i.toFloat())) taskChannelDropletCount++
      }
    }

    // 2. Sparse irregular L4 crystal droplets strictly outside activated perimeter segments
    if (includePerimeterDroplets && independentPaths.isNotEmpty()) {
      val density = dropletDensityScale.coerceIn(0f, 2f)
      val wholeCopies = density.toInt()
      val fractionalCopy = density - wholeCopies
      for (seedIndex in seeds.indices) {
        val seed = seeds[seedIndex]
        val copies = wholeCopies + if (seedValue(seedIndex, 9) < fractionalCopy) 1 else 0
        repeat(copies) { copyIndex ->
          val path = independentPaths[(seedIndex + copyIndex) % independentPaths.size]
          val geometry = path.geometry
          val sampleIndex = (seed.loopU * geometry.centerlineSamples.lastIndex).toInt()
            .coerceIn(0, geometry.centerlineSamples.lastIndex)
          val logicalSide = geometry.activationSides[sampleIndex]
          val activeProgress = if (logicalSide == PerimeterSide.LEFT) snapshot.leftProgress else snapshot.rightProgress
          if (geometry.activationProgressSamples[sampleIndex] > activeProgress + 0.012f) return@repeat
          val copyPhase = seed.phase + copyIndex * 0.83f + seedIndex * 0.071f
          val life = fract(t / seed.lifetimeSec + copyPhase / (2f * PI.toFloat()))
          val fadeIn = smoothUnit(life / 0.16f)
          val fadeOut = 1f - smoothUnit((life - 0.72f) / 0.28f)
          val lifeAlpha = fadeIn * fadeOut
          if (lifeAlpha <= 0.015f) return@repeat
          val wobble = 0.82f + 0.22f * sin(t * 1.7f + copyPhase)
          val outwardPx = (path.baseWidthPx * (0.55f + seed.outwardOffsetRatio * 5f) * wobble).coerceAtLeast(2f)
          val pos = geometry.centerlineSamples[sampleIndex] + geometry.outwardNormals[sampleIndex] * outwardPx
          val sizePx = (table.geometry.widthPx * seed.sizeRatio).coerceAtLeast(6f)
          val alpha = (0.42f + 0.18f * cos(t * 1.8f + copyPhase)).coerceIn(0.18f, 0.66f) * lifeAlpha
          if (emit(pos, sizePx, alpha, 0f, seed.spriteIndex)) perimeterDropletCount++
        }
      }
    } else if (includePerimeterDroplets) {
      val density = dropletDensityScale.coerceIn(0f, 2f)
      val wholeCopies = density.toInt()
      val fractionalCopy = density - wholeCopies
      for (seedIndex in seeds.indices) {
        val seed = seeds[seedIndex]
        val copies = wholeCopies + if (seedValue(seedIndex, 9) < fractionalCopy) 1 else 0
        repeat(copies) { copyIndex ->
          val copyPhase = seed.phase + copyIndex * 0.83f
          val q = fract(seed.loopU + copyIndex * 0.027f + t * seed.loopSpeed * dropletRelativeSpeed.coerceAtLeast(0f) * seed.direction)
          val sample = table.sampleClosedLoop(q)
          val side = if (q < 0.5f) PerimeterSide.LEFT else PerimeterSide.RIGHT
          val sideProgress = if (q < 0.5f) q * 2f else (1f - q) * 2f
          val maxProg = if (side == PerimeterSide.LEFT) snapshot.leftProgress else snapshot.rightProgress
          if (sideProgress > maxProg + 0.012f || maxProg <= 0.02f) return@repeat
          val life = fract(t / seed.lifetimeSec + copyPhase / (2f * PI.toFloat()))
          val fadeIn = smoothUnit(life / 0.16f)
          val fadeOut = 1f - smoothUnit((life - 0.72f) / 0.28f)
          val lifeAlpha = fadeIn * fadeOut
          if (lifeAlpha <= 0.015f) return@repeat
          val wobble = 0.82f + 0.22f * sin(t * 1.7f + copyPhase)
          val outPx = photoW * seed.outwardOffsetRatio * wobble + 3.5f
          val pos = sample.positionPx + sample.outwardNormal * outPx
          val sz = (photoW * seed.sizeRatio).coerceAtLeast(6f)
          val alpha = (0.46f + 0.20f * cos(t * 1.8f + copyPhase)).coerceIn(0.18f, 0.70f) * lifeAlpha
          if (emit(pos, sz, alpha, 0f, seed.spriteIndex)) perimeterDropletCount++
        }
      }
    }

    // Four independent point sprites follow live rounded-corner samples as propagation reaches them.
    val cornerSeeds = listOf(
      Triple(PerimeterSide.LEFT, 0.06f, 1f),
      Triple(PerimeterSide.RIGHT, 0.06f, 5f),
      Triple(PerimeterSide.LEFT, 0.94f, 9f),
      Triple(PerimeterSide.RIGHT, 0.94f, 13f),
    )
    if (includeCornerSparkles && independentPaths.isNotEmpty()) {
      independentPaths.filter { it.assetId in setOf("B07", "B08", "B09", "B10") }.forEachIndexed { index, path ->
        val geometry = path.geometry
        val sampleIndex = geometry.centerlineSamples.size / 2
        val side = geometry.activationSides[sampleIndex]
        val activeProgress = if (side == PerimeterSide.LEFT) snapshot.leftProgress else snapshot.rightProgress
        if (geometry.activationProgressSamples[sampleIndex] > activeProgress + 0.012f) return@forEachIndexed
        val pulse = 0.70f + 0.30f * sin(t * 2.2f + index * 3f)
        if (emit(
          geometry.centerlineSamples[sampleIndex] + geometry.outwardNormals[sampleIndex] * (path.baseWidthPx * 0.72f),
          table.geometry.widthPx * (sparkleProfile?.cornerSparkleSizePhotoWByAssetId?.get(path.assetId) ?: 0.034f),
          0.92f * pulse,
          3f,
          (sparkleProfile?.cornerSparkleAtlasCellByAssetId?.get(path.assetId) ?: index).toFloat(),
        )) cornerSparkleCount++
      }
    } else if (includeCornerSparkles) for ((side, fraction, sprite) in cornerSeeds) {
      val activeProgress = if (side == PerimeterSide.LEFT) snapshot.leftProgress else snapshot.rightProgress
      if (activeProgress + 0.015f < fraction) continue
      val sample = table.sample(side, fraction)
      val pulse = 0.70f + 0.30f * sin(t * 2.2f + sprite)
      if (emit(
        sample.positionPx + sample.outwardNormal * (photoW * 0.012f),
        photoW * 0.034f,
        0.92f * pulse,
        3f,
        sprite,
      )) cornerSparkleCount++
    }

    // Two localized side glints follow real photo-edge samples and wait for each propagation
    // front to reach the midpoint. They use the same P07 atlas/material pass as the corner glints.
    if (includeCornerSparkles) {
      for ((side, progress, sprite) in listOf(
        Triple(PerimeterSide.LEFT, snapshot.leftProgress, 4f),
        Triple(PerimeterSide.RIGHT, snapshot.rightProgress, 5f),
      )) {
        if (progress < 0.52f) continue
        val sample = table.sample(side, 0.5f)
        val pulse = 0.72f + 0.28f * sin(t * 1.9f + sprite)
        if (emit(
          sample.positionPx + sample.outwardNormal * (photoW * 0.008f),
          photoW * (sparkleProfile?.sideGlintSizePhotoW ?: 0.028f),
          0.88f * pulse,
          3f,
          sprite,
        )) sideGlintCount++
      }
    }

    // 3. P0-7: Compact KF02 Bottom-Center localized warm gold contact focus + subtle cyan ripple
    if (includeContactHighlights && snapshot.contactIntensity > 0.01f) {
      contactHighlightStartIndex = count
      val cPos = layout.photoBottomCenterPx
      if (emit(cPos + Vec2(0f, 2.5f), photoW * CONTACT_CYAN_RIPPLE_RATIO, snapshot.contactIntensity * 0.48f, 2f)) {
        contactHighlightCount++
      }
      if (emit(cPos + Vec2(0f, 1.0f), photoW * CONTACT_GOLD_FOCUS_RATIO, snapshot.contactIntensity * 0.95f, 1f)) {
        contactHighlightCount++
      }
    }

    // 4. P0-9: Compact KF05 Top-Center convergence warm champagne-gold starburst (clearly softened in KF06!)
    if (includeJoinHighlights && snapshot.joinIntensity > 0.01f) {
      val tPos = layout.photoTopCenterPx
      if (emit(tPos - Vec2(0f, 2.0f), photoW * JOIN_CYAN_RIPPLE_RATIO, snapshot.joinIntensity * 0.42f, 2f)) {
        joinHighlightCount++
      }
      if (emit(tPos - Vec2(0f, 1.0f), photoW * JOIN_GOLD_FOCUS_RATIO, snapshot.joinIntensity * 0.92f, 1f)) {
        joinHighlightCount++
      }
    }

    return PerimeterParticleCounts(
      totalPointCount = count,
      perimeterDropletCount = perimeterDropletCount,
      contactHighlightCount = contactHighlightCount,
      contactHighlightStartIndex = contactHighlightStartIndex,
      taskChannelDropletCount = taskChannelDropletCount,
      joinHighlightCount = joinHighlightCount,
      cornerSparkleCount = cornerSparkleCount,
      sideGlintCount = sideGlintCount,
    )
  }

  /**
   * Expands the packed [pointCount] dynamic points into 2-triangle screen-space quads (6 verts/point)
   * so glow sprites NEVER clip to hardware `GL_ALIASED_POINT_SIZE_RANGE` limits.
   * Returns total emitted vertex count (`pointCount * 6`).
   */
  fun buildQuadVertices(pointCount: Int, surfaceWidthPx: Int, surfaceHeightPx: Int): Int {
    val sw = surfaceWidthPx.coerceAtLeast(1).toFloat()
    val sh = surfaceHeightPx.coerceAtLeast(1).toFloat()
    var qOff = 0
    for (i in 0 until pointCount) {
      val pOff = i * POINT_STRIDE_FLOATS
      val cx = pointBuffer[pOff]
      val cy = pointBuffer[pOff + 1]
      val sizePx = pointBuffer[pOff + 2]
      val alpha = pointBuffer[pOff + 3]
      val kind = pointBuffer[pOff + 4]
      val spriteIndex = pointBuffer[pOff + 5]

      val halfNdcX = (sizePx / sw)
      val halfNdcY = (sizePx / sh)

      fun putVert(dx: Float, dy: Float, u: Float, v: Float) {
        quadBuffer[qOff++] = cx + dx
        quadBuffer[qOff++] = cy + dy
        quadBuffer[qOff++] = sizePx
        quadBuffer[qOff++] = alpha
        quadBuffer[qOff++] = kind
        quadBuffer[qOff++] = spriteIndex
        quadBuffer[qOff++] = u
        quadBuffer[qOff++] = v
      }

      // Triangle 1: BL, BR, TL
      putVert(-halfNdcX, -halfNdcY, 0f, 1f)
      putVert(halfNdcX, -halfNdcY, 1f, 1f)
      putVert(-halfNdcX, halfNdcY, 0f, 0f)
      // Triangle 2: BR, TR, TL
      putVert(halfNdcX, -halfNdcY, 1f, 1f)
      putVert(halfNdcX, halfNdcY, 1f, 0f)
      putVert(-halfNdcX, halfNdcY, 0f, 0f)
    }
    return pointCount * 6
  }

  fun rawPointBuffer(): FloatArray = pointBuffer
  fun rawQuadBuffer(): FloatArray = quadBuffer

  fun pointUploadBuffer(pointCount: Int): FloatBuffer {
    val length = pointCount.coerceIn(0, MAX_POINTS) * POINT_STRIDE_FLOATS
    pointUploadBuffer.clear()
    pointUploadBuffer.put(pointBuffer, 0, length)
    pointUploadBuffer.flip()
    return pointUploadBuffer
  }

  fun quadUploadBuffer(vertexCount: Int): FloatBuffer {
    val length = vertexCount.coerceIn(0, MAX_POINTS * 6) * QUAD_STRIDE_FLOATS
    quadUploadBuffer.clear()
    quadUploadBuffer.put(quadBuffer, 0, length)
    quadUploadBuffer.flip()
    return quadUploadBuffer
  }

  private fun seedValue(index: Int, stream: Int): Float {
    val x = sin(index * 12.9898 + stream * 78.233) * 43_758.5453
    return (x - floor(x)).toFloat()
  }

  private fun fract(value: Float): Float = value - floor(value)

  private fun smoothUnit(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
  }

  companion object {
    const val MAX_POINTS = 64
    const val POINT_STRIDE_FLOATS = 6
    const val QUAD_STRIDE_FLOATS = 8
    const val CONTACT_GOLD_FOCUS_RATIO = 0.065f
    const val CONTACT_CYAN_RIPPLE_RATIO = 0.11f
    const val JOIN_GOLD_FOCUS_RATIO = 0.075f
    const val JOIN_CYAN_RIPPLE_RATIO = 0.11f
  }
}

/**
 * GPU renderer for the unified-path 3-layer Perimeter WaterLight (`L1` icy-blue liquid body,
 * `L2` emerald kelp veil, `L3` champagne-gold filament) plus `L4` sparse crystal droplets and
 * localized KF02/KF05 contact/join optics.
 *
 * Strictly shares ONE [PerimeterArcLengthTable] and never allows liquid ribbons to cross
 * inside the photo interior.
 */
class PerimeterWaterLightRenderer(
  val material: PerimeterWaterLightMaterial = PerimeterWaterLightMaterial(),
  private val useV2Material: Boolean = false,
) {
  private class StripGpuMesh(
    val side: PerimeterSide,
    val layer: PerimeterRibbonLayer,
    var vao: Int = 0,
    var vbo: Int = 0,
    var vertexCount: Int = 0,
  )

  private class F2GpuMesh(
    val spec: F2MeshSpec,
    var vao: Int = 0,
    var vbo: Int = 0,
    var ebo: Int = 0,
    var vertexCount: Int = 0,
    var indexCount: Int = 0,
    var builtMesh: PerimeterIndependentMesh? = null,
    var drawCount: Long = 0L,
    var lastIdentity: Stage04_05FrameIdentity? = null,
  )

  private var ribbonProgram: GlShaderProgram? = null
  private var sparkleProgram: GlShaderProgram? = null
  private var v2Textures: Tab2PerimeterGpuTextures? = null
  private var stageAssets: Stage04_05GpuAssets? = null
  private val strips: List<StripGpuMesh> = buildList {
    for (layer in listOf(
      PerimeterRibbonLayer.L2_EMERALD_VEIL,
      PerimeterRibbonLayer.L1_ICE_BLUE_BODY,
      PerimeterRibbonLayer.L3_GOLD_FILAMENT,
    )) {
      add(StripGpuMesh(PerimeterSide.LEFT, layer))
      add(StripGpuMesh(PerimeterSide.RIGHT, layer))
    }
  }
  private var f2Meshes: List<F2GpuMesh> = emptyList()
  private var f2ParticlePaths: List<PerimeterParticlePath> = emptyList()
  private var f2DrawCounts = mutableMapOf<String, Int>()
  private val f2BreadcrumbKeys = linkedSetOf<String>()
  private val refractionUnavailableSessions = HashSet<String>()
  private val particles = PerimeterWaterLightParticles(material)
  private var pointVao: Int = 0
  private var pointVbo: Int = 0
  private var quadVao: Int = 0
  private var quadVbo: Int = 0
  private var maxAliasedPointSizePx: Float = 64f

  private var cachedPhoto: PhotoFrameGeometry? = null
  private var cachedSurfaceW: Int = -1
  private var cachedSurfaceH: Int = -1
  private var cachedTable: PerimeterArcLengthTable? = null

  var lastDrawStats: PerimeterDrawStats = PerimeterDrawStats()
    private set

  val isV2MaterialLoaded: Boolean get() = v2Textures != null
  val loadedV2TextureIds: List<Int> get() = v2Textures?.allTextureIds ?: emptyList()

  fun init() {
    check(!useV2Material) { "V2 perimeter renderer must be initialized with the APK AssetManager" }
    release()
    stageAssets = null
    initializePrograms()
  }

  fun init(assetManager: AssetManager, stage04_05Assets: Stage04_05GpuAssets? = null) {
    check(useV2Material) { "AssetManager initialization is reserved for the V2 perimeter renderer" }
    release()
    try {
      v2Textures = Tab2PerimeterGpuTextures.load(assetManager)
      stageAssets = stage04_05Assets
      initializePrograms()
    } catch (t: Throwable) {
      release()
      throw t
    }
  }

  private fun initializePrograms() {
    ribbonProgram = GlShaderProgram(
      TaskWaterLightShaders.PERIMETER_RIBBON_VERT,
      TaskWaterLightShaders.PERIMETER_RIBBON_FRAG,
      "PerimeterWaterLightRibbon",
    )
    sparkleProgram = GlShaderProgram(
      TaskWaterLightShaders.TASK_SPARKLE_VERT,
      TaskWaterLightShaders.TASK_SPARKLE_FRAG,
      "TaskSparkleDroplets",
    )

    // P0-7: Query real GPU GL_ALIASED_POINT_SIZE_RANGE so glows NEVER silently truncate!
    val range = FloatArray(2)
    GLES30.glGetFloatv(GLES30.GL_ALIASED_POINT_SIZE_RANGE, range, 0)
    maxAliasedPointSizePx = if (range[1].isFinite() && range[1] >= 1f) range[1] else 64f

    f2Meshes = stageAssets?.f2Contracts?.meshSpecs.orEmpty().map(::F2GpuMesh)
    if (f2Meshes.isNotEmpty()) {
      val vaos = IntArray(f2Meshes.size)
      val vbos = IntArray(f2Meshes.size)
      val ebos = IntArray(f2Meshes.size)
      GLES30.glGenVertexArrays(f2Meshes.size, vaos, 0)
      GLES30.glGenBuffers(f2Meshes.size, vbos, 0)
      GLES30.glGenBuffers(f2Meshes.size, ebos, 0)
      f2Meshes.forEachIndexed { index, mesh ->
        mesh.vao = vaos[index]
        mesh.vbo = vbos[index]
        mesh.ebo = ebos[index]
      }
    } else {
      val vaos = IntArray(strips.size)
      val vbos = IntArray(strips.size)
      GLES30.glGenVertexArrays(strips.size, vaos, 0)
      GLES30.glGenBuffers(strips.size, vbos, 0)
      for (i in strips.indices) {
        strips[i].vao = vaos[i]
        strips[i].vbo = vbos[i]
      }
    }

    val pVaos = IntArray(2)
    val pVbos = IntArray(2)
    GLES30.glGenVertexArrays(2, pVaos, 0)
    GLES30.glGenBuffers(2, pVbos, 0)
    pointVao = pVaos[0]
    pointVbo = pVbos[0]
    quadVao = pVaos[1]
    quadVbo = pVbos[1]
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, pointVbo)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      PerimeterWaterLightParticles.MAX_POINTS * PerimeterWaterLightParticles.POINT_STRIDE_FLOATS * 4,
      null,
      GLES30.GL_STREAM_DRAW,
    )
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      PerimeterWaterLightParticles.MAX_POINTS * 6 * PerimeterWaterLightParticles.QUAD_STRIDE_FLOATS * 4,
      null,
      GLES30.GL_STREAM_DRAW,
    )
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
  }

  fun draw(
    layout: TaskSceneLayoutSnapshot,
    table: PerimeterArcLengthTable,
    productionSnapshot: TaskEnergySnapshot,
    hdrScale: Float,
    refractionTexId: Int = 0,
    fboWidth: Int = layout.surfaceWidthPx,
    fboHeight: Int = layout.surfaceHeightPx,
    loopStartMs: Double = TaskEnergyController.T_LOOP_START_MS,
    debugOptions: TaskRenderDebugOptions = TaskRenderDebugOptions.Default,
    assetIdentity: Stage04_05FrameIdentity? = null,
  ) {
    val rProg = ribbonProgram
    if (rProg == null || !debugOptions.isPerimeterEnabled ||
      (debugOptions.debugTransparentOutput && !debugOptions.debugInspection)
    ) {
      if (!debugOptions.debugTransparentOutput) lastDrawStats = PerimeterDrawStats(
        vertexCount = 0,
        drawCalls = 0,
        shaderLinked = rProg != null,
        vaoIds = (strips.map { it.vao } + f2Meshes.map { it.vao }).filter { it != 0 },
        vboIds = (strips.map { it.vbo } + f2Meshes.map { it.vbo }).filter { it != 0 },
        maxAliasedPointSizePx = maxAliasedPointSizePx,
        debugInspection = debugOptions.debugInspection,
      )
      return
    }
    val gpuMaterials = v2Textures
    if (useV2Material && gpuMaterials == null) {
      if (!debugOptions.debugTransparentOutput) {
        lastDrawStats = PerimeterDrawStats(shaderLinked = true, usedV2Material = true, debugInspection = debugOptions.debugInspection)
      }
      return
    }
    val f1Assets = stageAssets
    val enabledMaterialPasses = debugOptions.enabledMaterialPasses.toMutableSet().apply {
      if ("B16" !in debugOptions.enabledF2TextureAssets) remove("P08_EVENT_LOCAL_BLOOM")
    }
    val inspectionProgress = debugOptions.inspectionProgress
      ?.takeIf { debugOptions.debugInspection }
      ?.coerceIn(0f, 1f)
    val snapshot = inspectionProgress?.let { progress ->
      productionSnapshot.copy(
        elapsedMs = (progress * 2_000f).toLong(),
        releaseProgress = progress,
        contactReached = progress > 0f,
        leftProgress = progress,
        rightProgress = progress,
        contactIntensity = if (progress > 0f) (1f - progress * 0.45f) else 0f,
        joinIntensity = ((progress - 0.84f) / 0.16f).coerceIn(0f, 1f),
        coverageComplete = progress >= 1f,
        flowTimeSec = progress * 2f,
      )
    } ?: productionSnapshot
    val useStage05Material = f1Assets != null &&
      f1Assets.texture("B13") != 0 && f1Assets.texture("B14") != 0 &&
      f1Assets.texture("B15", "main_l.png") != 0 && f1Assets.texture("B17") != 0 &&
      f1Assets.texture("B16", "top_left_l.png") != 0 && f1Assets.texture("B16", "top_right_l.png") != 0 &&
      f1Assets.texture("B16", "bottom_left_l.png") != 0 && f1Assets.texture("B16", "bottom_right_l.png") != 0 &&
      f1Assets.texture("B16", "top_join_l.png") != 0 && f1Assets.texture("B16", "bottom_contact_l.png") != 0
    rebuildStripsIfNeeded(layout, table, assetIdentity)

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    if (debugOptions.debugTransparentOutput) {
      GLES30.glBlendFuncSeparate(
        GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA,
        GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
      )
    } else {
      GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    var drawnRibbonVerts = 0
    var drawnRibbonCalls = 0
    val layerDrawCalls = mutableMapOf<String, Int>()
    val drawnF2MeshIds = mutableListOf<String>()
    val f2Fingerprints = mutableMapOf<String, String>()
    val f2MeshVertexCounts = mutableMapOf<String, Int>()
    val f2MaterialBindings = mutableMapOf<String, String>()
    var debugControlPointCount = 0

    val hasRefraction = refractionTexId != 0
    // 1. Draw L2 Emerald Veil -> L1 Icy-Blue Body -> L3 Champagne Gold Filament along unified arc-length strips
    val hasActivePerimeter = snapshot.leftProgress > 0.001f || snapshot.rightProgress > 0.001f || snapshot.coverageComplete
    if (hasActivePerimeter) {
      rProg.use()
      if (hasRefraction) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, refractionTexId)
        rProg.setInt("uTaskRefractionTex", 0)
      }
      rProg.setInt("uHasRefractionTex", if (hasRefraction) 1 else 0)
      rProg.setVec2("uFboSize", fboWidth.coerceAtLeast(1).toFloat(), fboHeight.coerceAtLeast(1).toFloat())
      rProg.setVec4(
        "uPhotoFramePx", layout.photoFrame.leftPx, layout.photoFrame.topPx,
        layout.photoFrame.widthPx, layout.photoFrame.heightPx,
      )
      rProg.setFloat("uRefractionPx", TaskEnergyRibbonRenderer.DEFAULT_REFRACTION_PX)
      rProg.setFloat("uRefractionStrength", TaskEnergyRibbonRenderer.DEFAULT_REFRACTION_STRENGTH)
      rProg.setInt("uTaskVisualDebug", debugOptions.mode.shaderDebugId)
      rProg.setFloat("uFlowTime", snapshot.flowTimeSec)
      rProg.setFloat(
        "uLoopElapsedSec",
        ((snapshot.elapsedMs - loopStartMs) / 1000.0).coerceAtLeast(0.0).toFloat(),
      )
      rProg.setFloat("uPhotoWidthPx", table.geometry.widthPx)
      // P0-1: Strictly driven from real snapshot.coverageComplete (left>=0.999 && right>=0.999), never stage label!
      rProg.setFloat("uCoverageComplete", if (snapshot.coverageComplete) 1f else 0f)
      rProg.setFloat("uHdrScale", hdrScale)
      rProg.setInt("uDirectDisplayLdr", if (material.directDisplayLdr) 1 else 0)
      rProg.setInt("uUseV2Material", if (gpuMaterials != null) 1 else 0)
      rProg.setInt("uLayerRgbaTex", LAYER_RGBA_TEXTURE_UNIT)
      rProg.setInt("uLayerNormalTex", LAYER_NORMAL_TEXTURE_UNIT)
      rProg.setInt("uLayerFlowTex", LAYER_FLOW_TEXTURE_UNIT)
      rProg.setInt("uUseStage05Material", if (useStage05Material) 1 else 0)
      rProg.setInt("uUseF2Material", 0)
      rProg.setInt("uStageFlowTex", STAGE_FLOW_TEXTURE_UNIT)
      rProg.setInt("uStageNormalTex", STAGE_NORMAL_TEXTURE_UNIT)
      rProg.setInt("uLayerCoverageTex", STAGE_COVERAGE_TEXTURE_UNIT)
      rProg.setInt("uSecondaryCoverageTex", STAGE_SECONDARY_COVERAGE_TEXTURE_UNIT)
      rProg.setInt("uPerimeterColorLut", STAGE_COLOR_LUT_TEXTURE_UNIT)
      rProg.setInt("uBloomTopLeft", STAGE_BLOOM_TOP_LEFT_TEXTURE_UNIT)
      rProg.setInt("uBloomTopRight", STAGE_BLOOM_TOP_RIGHT_TEXTURE_UNIT)
      rProg.setInt("uBloomBottomLeft", STAGE_BLOOM_BOTTOM_LEFT_TEXTURE_UNIT)
      rProg.setInt("uBloomBottomRight", STAGE_BLOOM_BOTTOM_RIGHT_TEXTURE_UNIT)
      rProg.setInt("uBloomTopJoin", STAGE_BLOOM_TOP_JOIN_TEXTURE_UNIT)
      rProg.setInt("uBloomBottomContact", STAGE_BLOOM_BOTTOM_CONTACT_TEXTURE_UNIT)
      if (useStage05Material) {
        bindStageTexture(STAGE_FLOW_TEXTURE_UNIT, f1Assets.texture("B13"))
        bindStageTexture(STAGE_NORMAL_TEXTURE_UNIT, f1Assets.texture("B14"))
        bindStageTexture(STAGE_COLOR_LUT_TEXTURE_UNIT, f1Assets.texture("B17"))
        bindStageTexture(STAGE_SECONDARY_COVERAGE_TEXTURE_UNIT, f1Assets.texture("B15", "secondary_l.png"))
        bindStageTexture(STAGE_BLOOM_TOP_LEFT_TEXTURE_UNIT, f1Assets.texture("B16", "top_left_l.png"))
        bindStageTexture(STAGE_BLOOM_TOP_RIGHT_TEXTURE_UNIT, f1Assets.texture("B16", "top_right_l.png"))
        bindStageTexture(STAGE_BLOOM_BOTTOM_LEFT_TEXTURE_UNIT, f1Assets.texture("B16", "bottom_left_l.png"))
        bindStageTexture(STAGE_BLOOM_BOTTOM_RIGHT_TEXTURE_UNIT, f1Assets.texture("B16", "bottom_right_l.png"))
        bindStageTexture(STAGE_BLOOM_TOP_JOIN_TEXTURE_UNIT, f1Assets.texture("B16", "top_join_l.png"))
        bindStageTexture(STAGE_BLOOM_BOTTOM_CONTACT_TEXTURE_UNIT, f1Assets.texture("B16", "bottom_contact_l.png"))
        val geometry = table.geometry
        val total = geometry.totalHalfLengthPx.coerceAtLeast(1f)
        rProg.setFloat("uBottomCornerCenter", (geometry.s1BottomCornerStartPx + geometry.s2BottomCornerEndPx) * 0.5f / total)
        rProg.setFloat("uTopCornerCenter", (geometry.s3TopCornerStartPx + geometry.s4TopCornerEndPx) * 0.5f / total)
        rProg.setFloat("uCornerSpan", geometry.l1BottomArc * 0.60f / total)
        val authoredRadius = f1Assets.materialBindings.perimeterCornerRadius.average().toFloat()
        val authoredBloom = listOf("B07", "B08", "B09", "B10")
          .map(f1Assets::perimeterCornerBloomScale).average().toFloat()
        rProg.setFloat("uCornerBloomScale", (authoredRadius * 9.5f * authoredBloom).coerceIn(0.35f, 1.0f))
      } else {
        rProg.setFloat("uBottomCornerCenter", 0.08f)
        rProg.setFloat("uTopCornerCenter", 0.92f)
        rProg.setFloat("uCornerSpan", 0.04f)
        rProg.setFloat("uCornerBloomScale", 0f)
      }

      val stripLayerSource = mapOf(
        PerimeterRibbonLayer.L1_ICE_BLUE_BODY to "B02",
        PerimeterRibbonLayer.L2_EMERALD_VEIL to "B05",
        PerimeterRibbonLayer.L3_GOLD_FILAMENT to "B06",
      )
      val orderedStrips = if (useStage05Material || debugOptions.debugTransparentOutput) emptyList() else strips
      for (strip in orderedStrips) {
        if (strip.vertexCount <= 0 || strip.vao == 0) continue
        val layerEnabled = when (strip.layer) {
          PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> debugOptions.showL1
          PerimeterRibbonLayer.L2_EMERALD_VEIL -> debugOptions.showL2
          PerimeterRibbonLayer.L3_GOLD_FILAMENT -> debugOptions.showL3
        }
        if (!layerEnabled) continue

        val progress = if (strip.side == PerimeterSide.LEFT) snapshot.leftProgress else snapshot.rightProgress
        if (progress <= 0.001f && !snapshot.coverageComplete) continue
        val sideSign = if (strip.side == PerimeterSide.LEFT) -1f else 1f

        rProg.setInt("uLayerKind", strip.layer.shaderLayerId)
        rProg.setFloat("uLayerAlphaScale", material.alphaScaleFor(strip.layer))
        rProg.setFloat("uLayerVisibilityBoost", material.v2VisibilityBoostFor(strip.layer))
        rProg.setFloat("uLayerAlphaCapOverride", material.alphaCapOverrideFor(strip.layer))
        if (gpuMaterials != null) {
          val textures = gpuMaterials.layers.getValue(strip.layer)
          GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rgba)
          GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.normal)
          GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.flow)
          rProg.setFloat("uLayerSpeed", gpuMaterials.relativeSpeeds.getValue(strip.layer))
        }
        val layerResource = stripLayerSource.getValue(strip.layer)
        if (useStage05Material && !isStage04_05PerimeterLaneActiveOnSide(layerResource, strip.side)) continue
        val coverageHint = when (strip.layer) {
          PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> "main_l.png"
          PerimeterRibbonLayer.L2_EMERALD_VEIL -> "emerald_l.png"
          PerimeterRibbonLayer.L3_GOLD_FILAMENT -> "gold_l.png"
        }
        if (useStage05Material) {
          bindStageTexture(STAGE_COVERAGE_TEXTURE_UNIT, requireNotNull(f1Assets).texture("B15", coverageHint))
          val sideResource = if (strip.side == PerimeterSide.LEFT) "B03" else "B04"
          val phase = (
            f1Assets.perimeterPhase(sideResource) + f1Assets.perimeterPhase(layerResource) +
              f1Assets.perimeterPhase("B01")
            ) / 3f
          rProg.setFloat("uGeometryPhase", phase * 6.2831853f)
        } else {
          rProg.setFloat("uGeometryPhase", 0f)
        }
        rProg.setFloat("uSideSign", sideSign)
        rProg.setFloat("uRevealProgress", progress)

        GLES30.glBindVertexArray(strip.vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, strip.vertexCount)
        drawnRibbonVerts += strip.vertexCount
        drawnRibbonCalls++
        val layerCode = when (strip.layer) {
          PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> "L1"
          PerimeterRibbonLayer.L2_EMERALD_VEIL -> "L2"
          PerimeterRibbonLayer.L3_GOLD_FILAMENT -> "L3"
        }
        layerDrawCalls[layerCode] = (layerDrawCalls[layerCode] ?: 0) + 1
        if (useStage05Material && assetIdentity != null) {
          val activeAssets = requireNotNull(f1Assets)
          activeAssets.markConsumed(
            "B15", coverageHint, assetIdentity.frameId, assetIdentity.photoGenerationId, assetIdentity.taskId,
            assetIdentity.hostInstanceId, assetIdentity.sessionId, assetIdentity.layoutRevision,
            assetIdentity.replayToken, "uLayerCoverageTex", "perimeter.layer_coverage_maps",
          )
          activeAssets.markConsumed(
            "B15", "secondary_l.png", assetIdentity.frameId, assetIdentity.photoGenerationId, assetIdentity.taskId,
            assetIdentity.hostInstanceId, assetIdentity.sessionId, assetIdentity.layoutRevision,
            assetIdentity.replayToken, "uSecondaryCoverageTex", "perimeter.layer_coverage_maps",
          )
          listOf(
            layerResource,
            if (strip.side == PerimeterSide.LEFT) "B03" else "B04",
            "B01",
            "B07", "B08", "B09", "B10",
          ).forEach { resourceId ->
            activeAssets.entries.filter {
              it.resourceId == resourceId && (it.resourceType == "SVG_GEOMETRY" || it.resourceType == "JSON_GEOMETRY")
            }.forEach { entry ->
              activeAssets.markConsumed(
                resourceId, entry.assetPath.substringAfter("stage04_05_waterlight/"),
                assetIdentity.frameId, assetIdentity.photoGenerationId, assetIdentity.taskId,
                assetIdentity.hostInstanceId, assetIdentity.sessionId, assetIdentity.layoutRevision,
                assetIdentity.replayToken,
              )
            }
          }
        }
      }
      if (useStage05Material) {
        val assets = requireNotNull(f1Assets)
        val contracts = assets.f2Contracts
        val orderedMeshes = if ("B18" in debugOptions.enabledF2TextureAssets) {
          f2Meshes.sortedBy { mesh ->
            contracts.compositeOrder.indexOf(mesh.spec.assetId).let { if (it < 0) Int.MAX_VALUE else it }
          }
        } else {
          f2Meshes
        }
        for (mesh in orderedMeshes) {
          val spec = mesh.spec
          val built = mesh.builtMesh
          if (mesh.vertexCount <= 0 || mesh.vao == 0 || built == null) continue
          if (spec.assetId !in debugOptions.enabledF2AssetIds) continue
          val layer = when (spec.materialLayer) {
            0 -> PerimeterRibbonLayer.L1_ICE_BLUE_BODY
            1 -> PerimeterRibbonLayer.L2_EMERALD_VEIL
            2 -> PerimeterRibbonLayer.L3_GOLD_FILAMENT
            else -> continue
          }
          val layerEnabled = when (layer) {
            PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> debugOptions.showL1
            PerimeterRibbonLayer.L2_EMERALD_VEIL -> debugOptions.showL2
            PerimeterRibbonLayer.L3_GOLD_FILAMENT -> debugOptions.showL3
          }
          if (!layerEnabled) continue
          val progress = when (spec.logicalSide) {
            "LEFT" -> snapshot.leftProgress
            "RIGHT" -> snapshot.rightProgress
            "BOTH" -> maxOf(snapshot.leftProgress, snapshot.rightProgress)
            else -> continue
          }
          if (progress <= 0.001f && !snapshot.coverageComplete) continue
          val materialSpec = contracts.materials.getValue(spec.materialId)
          val phase = (assets.perimeterPhase(spec.assetId) + (spec.assetId.hashCode().and(0x7fffffff) % 997) / 997f) *
            (2f * PI.toFloat())
          val spatialMotion = contracts.spatialRibbonMotionProfiles.getValue(spec.motionProfileId)
          val sideSign = when (spec.logicalSide) { "LEFT" -> -1f; "RIGHT" -> 1f; else -> 0f }
          rProg.setInt("uLayerKind", spec.materialLayer)
          rProg.setFloat("uLayerAlphaScale", material.alphaScaleFor(layer))
          rProg.setFloat("uLayerVisibilityBoost", material.v2VisibilityBoostFor(layer))
          rProg.setFloat("uLayerAlphaCapOverride", minOf(material.alphaCapOverrideFor(layer).takeIf { it > 0f } ?: materialSpec.alphaMax, materialSpec.alphaMax))
          rProg.setFloat("uGeometryPhase", phase)
          rProg.setFloat("uSideSign", sideSign)
          rProg.setFloat("uRevealProgress", progress)
          val materialFlowTime = debugOptions.fixedMaterialPhaseSeconds?.coerceIn(0f, 2f)
            ?: snapshot.flowTimeSec * debugOptions.flowSpeedScale.coerceIn(0.25f, 2f)
          rProg.setFloat("uFlowTime", materialFlowTime + sideSign * debugOptions.leftRightPhaseOffsetMs.coerceIn(0f, 100f) / 1000f)
          rProg.setFloat("uF2BaseAlpha", materialSpec.baseAlpha * when (spec.materialLayer) {
            1 -> debugOptions.emeraldAlphaScale
            2 -> debugOptions.goldAlphaScale
            else -> debugOptions.bodyAlphaScale
          }.coerceIn(0f, 1.5f))
          rProg.setFloat("uF2AlphaMax", materialSpec.alphaMax)
          rProg.setVec3("uF2DisplayAlbedoSrgb", materialSpec.displayAlbedoSrgb.toFloatArray())
          rProg.setFloat("uF2SourceTextureMix", materialSpec.sourceTextureMix)
          rProg.setFloat("uF2FlowContribution", if ("B13" in debugOptions.enabledF2TextureAssets) materialSpec.flowContribution else 0f)
          rProg.setFloat("uF2NormalContribution", if ("B14" in debugOptions.enabledF2TextureAssets) materialSpec.normalContribution * debugOptions.normalScale.coerceIn(0f, 2f) else 0f)
          rProg.setFloat("uF2FresnelF0", materialSpec.fresnelF0)
          rProg.setFloat("uF2LutContribution", if ("B17" in debugOptions.enabledF2TextureAssets) materialSpec.lutContribution else 0f)
          rProg.setFloat("uF2PathMotionPhase", phase)
          rProg.setFloat("uF2PathMotionCyclesA", spatialMotion.waveCyclesA)
          rProg.setFloat("uF2PathMotionCyclesB", spatialMotion.waveCyclesB)
          rProg.setFloat("uF2PathMotionAmplitudePhotoW", spatialMotion.displacementPhotoW)
          val postVisibility = contracts.postPropagationVisibility
          val postVisibilityEnabled = snapshot.coverageComplete && spec.assetId in postVisibility.enabledAssetIds
          rProg.setFloat("uF2PostPropagationVisibilityEnabled", if (postVisibilityEnabled) 1f else 0f)
          rProg.setFloat("uF2VisibilityPrimaryWeight", postVisibility.primaryWeight)
          rProg.setFloat("uF2VisibilitySecondaryWeight", postVisibility.secondaryWeight)
          rProg.setFloat("uF2VisibilityPrimarySpeed", postVisibility.primaryRadiansPerSecond)
          rProg.setFloat("uF2VisibilitySecondarySpeed", postVisibility.secondaryRadiansPerSecond)
          rProg.setFloat("uF2VisibilitySecondaryPhaseScale", postVisibility.secondaryPhaseScale)
          rProg.setFloat("uF2VisibilityThreshold", postVisibility.threshold)
          rProg.setFloat("uF2VisibilityTransitionWidth", postVisibility.transitionWidth)
          rProg.setFloat("uF2VisibilityMinimum", postVisibility.minimumFor(spec.assetId))
          rProg.setFloat("uF2MotionStretch", contracts.motion.stretchAmplitude * debugOptions.localStretchScale.coerceIn(0f, 1.5f))
          rProg.setFloat("uF2MotionRadius", contracts.motion.stretchRadiusNormalizedArc)
          rProg.setFloat("uF2NormalDisplacement", contracts.motion.normalDisplacementPhotoW)
          val widthScale = when {
            spec.assetId == "B03" || spec.assetId == "B04" -> debugOptions.secondaryWidthScale
            spec.assetId == "B02" || spec.assetId in setOf("B07", "B08", "B09", "B10") -> debugOptions.mainWidthScale
            else -> 1f
          }.coerceIn(0.3f, 1.8f)
          rProg.setFloat("uF2WidthScale", widthScale)
          rProg.setFloat("uF2BaseWidthPhotoW", spec.baseWidthPhotoW)
          rProg.setFloat("uF2FresnelScale", debugOptions.fresnelScale.coerceIn(0f, 1.5f))
          val opticalProfile = contracts.opticalProfile
          rProg.setFloat("uF2BodyInnerFadeEndU", opticalProfile.bodyInnerFadeEndU)
          rProg.setFloat("uF2BodyOuterFadeStartU", opticalProfile.bodyOuterFadeStartU)
          rProg.setFloat("uF2BodyEdgeFloor", opticalProfile.bodyEdgeFloor)
          rProg.setFloat("uF2EdgeCenterAbsU", opticalProfile.edgeCenterAbsU)
          rProg.setFloat("uF2EdgeWidthAbsU", opticalProfile.edgeWidthAbsU)
          rProg.setFloat("uF2EdgeViewCosineAtEdge", opticalProfile.edgeViewCosineAtEdge)
          rProg.setFloat("uF2EdgeFresnelGain", opticalProfile.edgeFresnelGain)
          rProg.setFloat("uF2EdgeNormalSpecularPower", opticalProfile.edgeNormalSpecularPower)
          rProg.setFloat("uF2EdgeNormalSpecularGain", opticalProfile.edgeNormalSpecularGain)
          rProg.setFloat("uF2EdgeHighlightAlphaGain", opticalProfile.edgeHighlightAlphaGain)
          rProg.setFloat("uF2EdgeSpecularEmissionGain", opticalProfile.edgeSpecularEmissionGain)
          rProg.setFloat("uF2EdgeMaximumContribution", opticalProfile.edgeMaximumContribution)
          rProg.setFloat("uF2FacetToleranceLow", opticalProfile.facetToleranceLow)
          rProg.setFloat("uF2FacetToleranceHigh", opticalProfile.facetToleranceHigh)
          rProg.setFloat("uF2EdgeArcPulseCycles", opticalProfile.edgeArcPulseCycles)
          rProg.setFloat("uF2EdgeArcPulseRadiansPerSecond", opticalProfile.edgeArcPulseRadiansPerSecond)
          rProg.setFloat("uF2EdgeArcPulseMinimum", opticalProfile.edgeArcPulseMinimum)
          rProg.setFloat("uF2EdgeArcPulsePower", opticalProfile.edgeArcPulsePower)
          val boundedEmission = contracts.boundedEmission
          rProg.setFloat("uF2FilamentEmissionGain", when (spec.assetId) {
            "B05" -> boundedEmission.p05EmeraldGain
            "B06" -> boundedEmission.p06GoldGain
            else -> 0f
          })
          rProg.setVec3("uF2FilamentDisplayColor", when (spec.assetId) {
            "B05" -> boundedEmission.p05EmeraldDisplaySrgb.toFloatArray()
            "B06" -> boundedEmission.p06GoldDisplaySrgb.toFloatArray()
            else -> floatArrayOf(0f, 0f, 0f)
          })
          rProg.setFloat("uF2FilamentCrossSectionSigma", boundedEmission.crossSectionSigma)
          rProg.setFloat("uF2FilamentCenterTravel", boundedEmission.centerTravel)
          rProg.setFloat("uF2FilamentArcCycles", when (spec.assetId) {
            "B05" -> boundedEmission.emeraldArcCycles
            "B06" -> boundedEmission.goldArcCycles
            else -> boundedEmission.emeraldArcCycles
          })
          rProg.setFloat("uF2FilamentTravelRadiansPerSecond", when (spec.assetId) {
            "B05" -> boundedEmission.emeraldTravelRadiansPerSecond
            "B06" -> boundedEmission.goldTravelRadiansPerSecond
            else -> boundedEmission.emeraldTravelRadiansPerSecond
          })
          rProg.setFloat("uF2FilamentFlowFloor", boundedEmission.flowFloor)
          rProg.setFloat("uF2GoldSegmentFloor", boundedEmission.goldSegmentFloor)
          rProg.setFloat("uF2NormalRefractionGain", opticalProfile.normalMapRefractionGain)
          rProg.setFloat("uF2FlowUvTravelPerSecond", opticalProfile.flowUvTravelPerSecond)
          rProg.setFloat("uF2FlowPulseRadiansPerSecond", opticalProfile.flowPulseRadiansPerSecond)
          rProg.setFloat("uF2FlowCrestRadiansPerSecond", opticalProfile.flowCrestRadiansPerSecond)
          rProg.setFloat("uF2FlowOscillationScale", opticalProfile.vertexOscillationScale)
          rProg.setFloat("uF2AmbientDisplacementPhotoW", opticalProfile.displacementPhotoW)
          rProg.setFloat("uF2LocalBloomScale", debugOptions.localBloomScale.coerceIn(0f, 1.5f))
          rProg.setVec2("uFboSize", fboWidth.coerceAtLeast(1).toFloat(), fboHeight.coerceAtLeast(1).toFloat())
          rProg.setVec4(
            "uPhotoFramePx", layout.photoFrame.leftPx, layout.photoFrame.topPx,
            layout.photoFrame.widthPx, layout.photoFrame.heightPx,
          )
          val uvSpaces = contracts.textureCoordinateSpaces
          check(uvSpaces["B13"] == "INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV" &&
            uvSpaces["B14"] == "INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV" &&
            uvSpaces["B15"] == "LOGICAL_EDGE_ARC_AND_MESH_CROSS_SECTION_UV"
          ) { "F2_MATERIAL_UV_CONTRACT_INVALID" }
          rProg.setVec2("uF2CoverageFrameScale", contracts.coverageFrameScaleX, contracts.coverageFrameScaleY)
          val coverageMapping = spec.coverageShaderMapping(
            contracts.coverageTextureWidthPx,
            contracts.coverageTextureHeightPx,
          )
          rProg.setVec2(
            "uF2CoverageTextureSizePx",
            contracts.coverageTextureWidthPx,
            contracts.coverageTextureHeightPx,
          )
          rProg.setFloat("uF2CoverageLaneOffsetTexturePx", coverageMapping.laneOffsetTexturePx)
          rProg.setInt("uF2DebugPassMask", f2MaterialPassMask(enabledMaterialPasses))
          rProg.setInt("uF2DebugWireframe", if (debugOptions.showF2Wireframe) 1 else 0)
          rProg.setFloat("uBottomContactActivation", snapshot.contactIntensity)
          rProg.setFloat("uTopJoinActivation", snapshot.joinIntensity)
          rProg.setFloat("uLeftBottomCornerActivation", if (snapshot.leftProgress >= table.geometry.bottomCornerEndFrac) 1f else 0f)
          rProg.setFloat("uRightBottomCornerActivation", if (snapshot.rightProgress >= table.geometry.bottomCornerEndFrac) 1f else 0f)
          rProg.setFloat("uLeftTopCornerActivation", if (snapshot.leftProgress >= table.geometry.topCornerStartFrac) 1f else 0f)
          rProg.setFloat("uRightTopCornerActivation", if (snapshot.rightProgress >= table.geometry.topCornerStartFrac) 1f else 0f)
          rProg.setFloat("uF2RefractionScalePx", materialSpec.refractionScalePxAtPhotoW918 * table.geometry.widthPx / 918f * debugOptions.refractionScale.coerceIn(0f, 1.8f))
          if (gpuMaterials != null) {
            val textures = gpuMaterials.layers.getValue(layer)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.rgba)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.normal)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE3); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.flow)
            rProg.setFloat("uLayerSpeed", gpuMaterials.relativeSpeeds.getValue(layer))
          }
          val isCornerMesh = spec.assetId in setOf("B07", "B08", "B09", "B10")
          val coverageLane = if (isCornerMesh) "EVENT_ACTIVATED_MESH" else when (spec.coverageTexture) {
            "main_l.png" -> "B15_MAIN"
            "secondary_l.png" -> "B15_SECONDARY"
            "emerald_l.png" -> "B15_EMERALD"
            "gold_l.png" -> "B15_GOLD"
            else -> error("F2_COVERAGE_LANE_UNSUPPORTED:${spec.coverageTexture}")
          }
          val coverageTexturePath = if (isCornerMesh) "main_l.png" else spec.coverageTexture
          bindStageTexture(STAGE_COVERAGE_TEXTURE_UNIT, assets.texture("B15", coverageTexturePath))
          val coverageEnabled = !isCornerMesh && coverageLane in debugOptions.enabledF2TextureAssets
          rProg.setFloat("uF2CoverageEnabled", if (coverageEnabled) 1f else 0f)
          rProg.setInt("uLayerCoverageTex", STAGE_COVERAGE_TEXTURE_UNIT)
          rProg.setInt("uUseStage05Material", 1)
          rProg.setInt("uUseF2Material", 1)
          rProg.setInt("uF2ResourceSeed", spec.assetId.drop(1).toIntOrNull() ?: 0)
          val cornerActivation = when (spec.assetId) {
            "B07" -> if (snapshot.leftProgress >= table.geometry.topCornerStartFrac) 1f else 0f
            "B08" -> if (snapshot.rightProgress >= table.geometry.topCornerStartFrac) 1f else 0f
            "B09" -> if (snapshot.leftProgress >= table.geometry.bottomCornerEndFrac) 1f else 0f
            "B10" -> if (snapshot.rightProgress >= table.geometry.bottomCornerEndFrac) 1f else 0f
            else -> 1f
          }
          rProg.setFloat("uF2EventActivation", cornerActivation)

          // F2 outputs a premultiplied water body plus separately B15/P04-gated local
          // emission. Keep the old straight-alpha state for legacy passes and restore it
          // immediately after each independent F2 mesh draw.
          if (debugOptions.debugTransparentOutput) {
            GLES30.glBlendFuncSeparate(
              GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
              GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
            )
          } else {
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
          }
          GLES30.glBindVertexArray(mesh.vao)
          GLES30.glDrawElements(
            GLES30.GL_TRIANGLES,
            mesh.indexCount,
            GLES30.GL_UNSIGNED_SHORT,
            0,
          )
          if (debugOptions.debugTransparentOutput) {
            GLES30.glBlendFuncSeparate(
              GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA,
              GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA,
            )
          } else {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
          }
          drawnRibbonVerts += mesh.vertexCount
          drawnRibbonCalls++
          drawnF2MeshIds += spec.assetId
          f2Fingerprints[spec.assetId] = built.geometryFingerprint
          f2MeshVertexCounts[spec.assetId] = mesh.vertexCount
          f2MaterialBindings[spec.assetId] = spec.materialId
          if (assetIdentity != null) {
            val identity = assetIdentity
            if (mesh.drawCount == 0L) {
              recordF2BreadcrumbOnce(
                event = "WATERLIGHT_MATERIAL_BOUND", assetId = spec.assetId, identity = identity,
                contextEpoch = assets.contextEpoch,
                metrics = mapOf(
                  "materialId" to spec.materialId,
                  "displayAlbedoSrgb" to materialSpec.displayAlbedoSrgb,
                  "sourceTextureMix" to materialSpec.sourceTextureMix,
                  "motionProfileId" to spec.motionProfileId,
                  "motionCoordinate" to "INDEPENDENT_SOURCE_NORMALIZED_ARC",
                  "motionWaveCycles" to listOf(spatialMotion.waveCyclesA, spatialMotion.waveCyclesB),
                  "motionAmplitudePhotoW" to spatialMotion.displacementPhotoW,
                  "pathMotionPhaseRadians" to phase,
                  "colorOutputPath" to if (material.directDisplayLdr) "F2_DISPLAY_SRGB_CLAMP" else "HDR_FRAMEBUFFER",
                  "textureResourceId" to listOf("B13", "B14", coverageLane, "B17", "B16"),
                  "textureSlot" to listOf(STAGE_FLOW_TEXTURE_UNIT, STAGE_NORMAL_TEXTURE_UNIT, STAGE_COVERAGE_TEXTURE_UNIT,
                    STAGE_COLOR_LUT_TEXTURE_UNIT, STAGE_BLOOM_BOTTOM_CONTACT_TEXTURE_UNIT),
                  "shaderProgramId" to rProg.programId,
                  "materialPassId" to enabledMaterialPasses.sorted(),
                  "coverageMode" to if (isCornerMesh) "CORNER_EVENT_ACTIVATED_MESH_GEOMETRY" else
                    "B15_MULTIPLICATIVE_${if (coverageEnabled) "ENABLED" else "DEBUG_DISABLED"}",
                  "blendMode" to "ONE_ONE_MINUS_SRC_ALPHA_PREMULTIPLIED_F2",
                  "boundedEmission" to mapOf(
                    "p04SpecularGain" to opticalProfile.edgeSpecularEmissionGain,
                    "p05EmeraldGain" to boundedEmission.p05EmeraldGain,
                    "p06GoldGain" to boundedEmission.p06GoldGain,
                    "alphaConvention" to "PREMULTIPLIED_BODY_PLUS_BOUNDED_LOCAL_EMISSION",
                  ),
                  "refractionSourceFrame" to if (hasRefraction) identity.frameId else "UNAVAILABLE",
                  "geometryRange" to listOf(0, mesh.vertexCount),
                  "drawFrameId" to identity.frameId,
                  "contributionTestId" to "GPU_VISUAL_ABLATION_NOT_RUN",
                ),
              )
            }
            if (progress in 0.01f..0.99f && debugOptions.localStretchScale > 0f) {
              recordF2BreadcrumbOnce(
                event = "LOCAL_STRETCH_ACTIVATED", assetId = spec.assetId, identity = identity,
                contextEpoch = assets.contextEpoch,
                metrics = mapOf(
                  "materialId" to spec.materialId, "progress" to progress,
                  "stretchAmplitude" to contracts.motion.stretchAmplitude * debugOptions.localStretchScale.coerceIn(0f, 1.5f),
                  "stretchRadiusNormalizedArc" to contracts.motion.stretchRadiusNormalizedArc,
                  "shaderProgramId" to rProg.programId, "drawFrameId" to identity.frameId,
                  "activationModel" to "uF2MotionStretch_activeFront_exp_falloff",
                ),
              )
            }
            if (cornerActivation > 0f && spec.assetId in setOf("B07", "B08", "B09", "B10")) {
              recordF2BreadcrumbOnce(
                event = "CORNER_LOOP_ACTIVATED", assetId = spec.assetId, identity = identity,
                contextEpoch = assets.contextEpoch,
                metrics = mapOf(
                  "materialId" to spec.materialId, "cornerActivation" to cornerActivation,
                  "progress" to progress, "geometryFingerprint" to built.geometryFingerprint,
                  "vertexCount" to mesh.vertexCount, "drawFrameId" to identity.frameId,
                ),
              )
            }
            if (spec.assetId == "B02" && snapshot.joinIntensity > 0f) {
              recordF2BreadcrumbOnce(
                event = "TOP_JOIN_RENDERED", assetId = "B02", identity = identity,
                contextEpoch = assets.contextEpoch,
                metrics = mapOf(
                  "joinIntensity" to snapshot.joinIntensity, "progress" to progress,
                  "materialId" to spec.materialId, "geometryFingerprint" to built.geometryFingerprint,
                  "drawFrameId" to identity.frameId,
                  "renderMode" to if (debugOptions.debugInspection) "DEBUG_INSPECTION" else "PRODUCTION_RECOGNITION",
                ),
              )
            }
          }
          val layerCode = when (layer) {
            PerimeterRibbonLayer.L1_ICE_BLUE_BODY -> "L1"
            PerimeterRibbonLayer.L2_EMERALD_VEIL -> "L2"
            PerimeterRibbonLayer.L3_GOLD_FILAMENT -> "L3"
          }
          layerDrawCalls[layerCode] = (layerDrawCalls[layerCode] ?: 0) + 1
          mesh.drawCount++
          val reportBucket = if (mesh.drawCount > 0) 63 - java.lang.Long.numberOfLeadingZeros(mesh.drawCount) else -1
          val previousBucket = f2DrawCounts[spec.assetId] ?: -1
          if (assetIdentity != null && reportBucket > previousBucket) {
            f2DrawCounts[spec.assetId] = reportBucket
            val materialFlowClock = materialFlowTime + sideSign * debugOptions.leftRightPhaseOffsetMs.coerceIn(0f, 100f) / 1000f
            val activeVisibleIntervals = if (postVisibilityEnabled) {
              postVisibility.activeIntervals(
                flowTimeSec = materialFlowClock,
                phaseRadians = phase,
                cyclesA = spatialMotion.waveCyclesA,
                cyclesB = spatialMotion.waveCyclesB,
              )
            } else {
              emptyList()
            }
            RuntimeBreadcrumbStore.record(
              event = "WATERLIGHT_MESH_DRAW",
              status = "GPU_DRAW_SUBMITTED",
              module = "PerimeterWaterLightRenderer",
              photoGenerationId = assetIdentity.photoGenerationId,
              taskId = assetIdentity.taskId,
              sessionId = assetIdentity.sessionId,
              hostInstanceId = assetIdentity.hostInstanceId,
              contextEpoch = assets.contextEpoch,
              layoutRevision = assetIdentity.layoutRevision,
              replayToken = assetIdentity.replayToken,
              durable = mesh.drawCount == 1L,
              metrics = mapOf(
                "assetId" to spec.assetId, "sourcePathId" to built.sourcePathId,
                "sourceRevision" to spec.sourceRevision, "geometryFingerprint" to built.geometryFingerprint,
                "meshId" to "${spec.assetId}:${built.geometryFingerprint.take(12)}:${assets.contextEpoch}:${assetIdentity.layoutRevision}",
                "vertexCount" to mesh.vertexCount, "indexCount" to mesh.indexCount,
                "pathLengthPx" to built.pathLengthPx, "materialId" to spec.materialId,
                "activeArcIntervals" to listOf(listOf(0f, progress)),
                "propagationComplete" to snapshot.coverageComplete,
                "propagationVisitedIntervals" to listOf(listOf(0f, progress)),
                "activeVisibleIntervals" to activeVisibleIntervals,
                "activeVisibilityCoordinate" to "INDEPENDENT_SOURCE_NORMALIZED_ARC",
                "activeVisibilityMode" to if (postVisibilityEnabled) "POST_PROPAGATION_FLOWING_LOCAL_ENERGY" else "LOGICAL_PROPAGATION_FRONT",
                "localEnergyEnvelope" to mapOf(
                  "enabled" to postVisibilityEnabled,
                  "phaseSource" to postVisibility.phaseSource,
                  "flowTimeSec" to materialFlowClock,
                  "pathPhaseRadians" to phase,
                  "cyclesA" to spatialMotion.waveCyclesA,
                  "cyclesB" to spatialMotion.waveCyclesB,
                  "weights" to listOf(postVisibility.primaryWeight, postVisibility.secondaryWeight),
                  "travelRadiansPerSecond" to listOf(
                    postVisibility.primaryRadiansPerSecond, postVisibility.secondaryRadiansPerSecond,
                  ),
                  "threshold" to postVisibility.threshold,
                  "transitionWidth" to postVisibility.transitionWidth,
                  "gatedPasses" to postVisibility.applyTo,
                ),
                "materialCoverage" to mapOf(
                  "mode" to if (isCornerMesh) "EVENT_ACTIVATED_MESH" else "B15_MULTIPLICATIVE",
                  "coverageResource" to coverageLane,
                  "coverageEnabled" to (isCornerMesh || coverageEnabled),
                  "zeroCoverageRemainsZero" to !isCornerMesh,
                ),
                "widthMinPx" to built.widthSamplesPx.minOrNull(),
                "widthMaxPx" to built.widthSamplesPx.maxOrNull(),
                "widthProfileKnotCount" to spec.widthProfile.size,
                "alphaMin" to 0f, "alphaMax" to materialSpec.alphaMax,
                "frameId" to assetIdentity.frameId, "timestampMonotonicMs" to snapshot.elapsedMs,
                "sessionIdentity" to assetIdentity.sessionId,
                "glErrorCheckedByHostAfterPass" to true,
                "debugInspection" to debugOptions.debugInspection,
                "enabledMaterialPasses" to enabledMaterialPasses.sorted(),
                "enabledTextureAssets" to debugOptions.enabledF2TextureAssets.sorted(),
                "wireframe" to debugOptions.showF2Wireframe,
                "drawCount" to mesh.drawCount,
              ),
            )
          }
          if (assetIdentity != null && !debugOptions.debugInspection) {
            val identity = assetIdentity
            assets.markConsumed(
              spec.assetId, spec.sourcePath.substringAfter("stage04_05_waterlight/"), identity.frameId,
              identity.photoGenerationId, identity.taskId, identity.hostInstanceId, identity.sessionId,
              identity.layoutRevision, identity.replayToken, "independent_svg_control_points", "perimeter.independent_mesh",
            )
            if (coverageEnabled) assets.markConsumed(
                "B15", spec.coverageTexture, identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uLayerCoverageTex", "perimeter.layer_coverage_maps",
              )
              if ("B13" in debugOptions.enabledF2TextureAssets) assets.markConsumed(
                "B13", "perimeter_flow_map_rgb", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uStageFlowTex", "perimeter.flow_map",
              )
              if ("B14" in debugOptions.enabledF2TextureAssets) assets.markConsumed(
                "B14", "perimeter_normal_map_rgb", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uStageNormalTex", "perimeter.normal_map",
              )
              if ("B17" in debugOptions.enabledF2TextureAssets) assets.markConsumed(
                "B17", "perimeter_color_lut", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uPerimeterColorLut", "perimeter.progress_color_lut",
              )
            if ("B18" in debugOptions.enabledF2TextureAssets) assets.markConsumed(
                "B18", "B18_layer_order_material_v1.1", identity.frameId, identity.photoGenerationId,
                identity.taskId, identity.hostInstanceId, identity.sessionId, identity.layoutRevision,
                identity.replayToken, null, "perimeter.layer_composite_order",
              )
            val eventTexture = when (spec.assetId) {
              "B07" -> "top_left_l.png" to "uBloomTopLeft"
              "B08" -> "top_right_l.png" to "uBloomTopRight"
              "B09" -> "bottom_left_l.png" to "uBloomBottomLeft"
              "B10" -> "bottom_right_l.png" to "uBloomBottomRight"
              else -> null
            }
            if (eventTexture != null && cornerActivation > 0f &&
              "P08_EVENT_LOCAL_BLOOM" in enabledMaterialPasses
            ) {
              assets.markConsumed(
                "B16", eventTexture.first, identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                eventTexture.second, "perimeter.event_local_bloom",
              )
            }
            if (spec.assetId == "B02" && snapshot.contactIntensity > 0f &&
              "P08_EVENT_LOCAL_BLOOM" in enabledMaterialPasses
            ) {
              assets.markConsumed(
                "B16", "bottom_contact_l.png", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uBloomBottomContact", "perimeter.event_local_bloom",
              )
            }
            if (spec.assetId == "B02" && snapshot.joinIntensity > 0f &&
              "P08_EVENT_LOCAL_BLOOM" in enabledMaterialPasses
            ) {
              assets.markConsumed(
                "B16", "top_join_l.png", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uBloomTopJoin", "perimeter.event_local_bloom",
              )
            }
          }
        }
      }
      if (debugOptions.debugInspection && useStage05Material &&
        (debugOptions.showF2SourceControlPoints || debugOptions.showF2MappedControlPoints)
      ) {
        debugControlPointCount = drawF2ControlPoints(
          layout = layout,
          enabledAssetIds = debugOptions.enabledF2AssetIds,
          referenceFrame = requireNotNull(f1Assets).f2Contracts.referenceFrame,
          showSource = debugOptions.showF2SourceControlPoints,
          showMapped = debugOptions.showF2MappedControlPoints,
        )
      }
      if (useStage05Material && !hasRefraction && assetIdentity != null &&
        "P02_LOCAL_REFRACTION" in enabledMaterialPasses &&
        refractionUnavailableSessions.add(assetIdentity.sessionId)
      ) {
        RuntimeBreadcrumbStore.record(
          event = "WATERLIGHT_REFRACTION_SOURCE_STATUS",
          status = "REFRACTION_SOURCE_UNAVAILABLE",
          module = "PerimeterWaterLightRenderer",
          photoGenerationId = assetIdentity.photoGenerationId,
          taskId = assetIdentity.taskId,
          sessionId = assetIdentity.sessionId,
          hostInstanceId = assetIdentity.hostInstanceId,
          contextEpoch = f1Assets?.contextEpoch ?: 0L,
          layoutRevision = assetIdentity.layoutRevision,
          replayToken = assetIdentity.replayToken,
          durable = true,
          metrics = mapOf("reason" to "same_frame_refraction_texture_not_available", "fallbackUsed" to false),
        )
      }
      GLES30.glBindVertexArray(0)
      if (gpuMaterials != null) {
        for (unit in intArrayOf(GLES30.GL_TEXTURE1, GLES30.GL_TEXTURE2, GLES30.GL_TEXTURE3)) {
          GLES30.glActiveTexture(unit)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }
      }
      if (useStage05Material) {
        for (unit in intArrayOf(
          STAGE_FLOW_TEXTURE_UNIT, STAGE_NORMAL_TEXTURE_UNIT, STAGE_COVERAGE_TEXTURE_UNIT,
          STAGE_SECONDARY_COVERAGE_TEXTURE_UNIT, STAGE_COLOR_LUT_TEXTURE_UNIT,
          STAGE_BLOOM_TOP_LEFT_TEXTURE_UNIT, STAGE_BLOOM_TOP_RIGHT_TEXTURE_UNIT,
          STAGE_BLOOM_BOTTOM_LEFT_TEXTURE_UNIT, STAGE_BLOOM_BOTTOM_RIGHT_TEXTURE_UNIT,
          STAGE_BLOOM_TOP_JOIN_TEXTURE_UNIT, STAGE_BLOOM_BOTTOM_CONTACT_TEXTURE_UNIT,
        )) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }
      }
      if (hasRefraction) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
      }
    }

    // 2. Draw L4 sparse crystal droplets + KF02 bottom contact starburst + KF05/KF06 top-join glint
    var sparkleCount = 0
    var perimeterDropletCount = 0
    var contactHighlightCount = 0
    var taskChannelDropletCount = 0
    var joinHighlightCount = 0
    var sparkleCalls = 0
    var contactHighlightVertexCount = 0
    var contactHighlightDrawCalls = 0
    var usedQuadFallback = false
    val sProg = sparkleProgram
    val particlesEnabled = "P07_DROPLET_SPARKLE" in enabledMaterialPasses
    val eventsEnabled = "P08_EVENT_LOCAL_BLOOM" in enabledMaterialPasses
    if (debugOptions.showL4 && (particlesEnabled || eventsEnabled) &&
      sProg != null && pointVao != 0 && pointVbo != 0
    ) {
      val particleCounts = particles.buildDynamicPoints(
        table = table,
        layout = layout,
        snapshot = snapshot,
        dropletRelativeSpeed = gpuMaterials?.dropletRelativeSpeed ?: 1f,
        dropletDensityScale = debugOptions.particleDensityScale.coerceIn(0f, 2f),
        independentPaths = f2ParticlePaths,
        sparkleProfile = f1Assets?.f2Contracts?.boundedEmission,
        includeTaskChannelDroplets = stageAssets == null && particlesEnabled && "B12" in debugOptions.enabledF2TextureAssets,
        includePerimeterDroplets = particlesEnabled && "B12" in debugOptions.enabledF2TextureAssets,
        includeCornerSparkles = particlesEnabled && "B11" in debugOptions.enabledF2TextureAssets,
        includeContactHighlights = eventsEnabled,
        includeJoinHighlights = eventsEnabled,
      )
      sparkleCount = particleCounts.totalPointCount
      perimeterDropletCount = particleCounts.perimeterDropletCount
      contactHighlightCount = particleCounts.contactHighlightCount
      taskChannelDropletCount = particleCounts.taskChannelDropletCount
      joinHighlightCount = particleCounts.joinHighlightCount
      if (sparkleCount > 0) {
        val useQuad = particles.maxEmittedPointSizePx > maxAliasedPointSizePx - 1f
        usedQuadFallback = useQuad
        sProg.use()
        sProg.setInt("uUseQuad", if (useQuad) 1 else 0)
        sProg.setFloat("uHdrScale", hdrScale)
        sProg.setInt("uTaskVisualDebug", debugOptions.mode.shaderDebugId)
        sProg.setInt("uDirectDisplayLdr", if (material.directDisplayLdr) 1 else 0)
        val stageDropAtlas = if ("B12" in debugOptions.enabledF2TextureAssets) f1Assets?.texture("B12") ?: 0 else 0
        val stageSparkleAtlas = if ("B11" in debugOptions.enabledF2TextureAssets) f1Assets?.texture("B11") ?: 0 else 0
        val stageContactMask = f1Assets?.texture("A09") ?: 0
        val useStageSprites = stageDropAtlas != 0
        sProg.setInt("uUseDropletAtlas", if (useStageSprites || gpuMaterials != null) 1 else 0)
        sProg.setInt("uUseSparkleAtlas", if (stageSparkleAtlas != 0) 1 else 0)
        sProg.setInt("uUsePhotoContactMask", if (stageContactMask != 0) 1 else 0)
        if (useStageSprites) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, stageDropAtlas)
          sProg.setInt("uDropletAtlas", 0)
          val dropGrid = requireNotNull(f1Assets).atlasGrid("B12")
          sProg.setInt("uAtlasColumns", dropGrid.first)
          sProg.setInt("uAtlasRows", dropGrid.second)
          if (stageSparkleAtlas != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, stageSparkleAtlas)
            sProg.setInt("uPerimeterSparkleAtlas", 1)
            val sparkleGrid = f1Assets.atlasGrid("B11")
            sProg.setInt("uSparkleAtlasColumns", sparkleGrid.first)
            sProg.setInt("uSparkleAtlasRows", sparkleGrid.second)
          }
          if (stageContactMask != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, stageContactMask)
            sProg.setInt("uPhotoContactGlowMask", 2)
          }
        } else if (gpuMaterials != null) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gpuMaterials.dropletAtlas)
          sProg.setInt("uDropletAtlas", DROPLET_ATLAS_TEXTURE_UNIT)
          sProg.setInt("uAtlasColumns", 4)
          sProg.setInt("uAtlasRows", 4)
        }

        if (useQuad && quadVao != 0 && quadVbo != 0) {
          val quadVerts = particles.buildQuadVertices(sparkleCount, layout.surfaceWidthPx, layout.surfaceHeightPx)
          val strideBytes = PerimeterWaterLightParticles.QUAD_STRIDE_FLOATS * 4
          GLES30.glBindVertexArray(quadVao)
          GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
          GLES30.glBufferSubData(
            GLES30.GL_ARRAY_BUFFER,
            0,
            quadVerts * strideBytes,
            particles.quadUploadBuffer(quadVerts),
          )
          GLES30.glEnableVertexAttribArray(0)
          GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
          GLES30.glEnableVertexAttribArray(1)
          GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, 8)
          GLES30.glEnableVertexAttribArray(2)
          GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 12)
          GLES30.glEnableVertexAttribArray(3)
          GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 16)
          GLES30.glEnableVertexAttribArray(4)
          GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, strideBytes, 20)
          GLES30.glEnableVertexAttribArray(5)
          GLES30.glVertexAttribPointer(5, 2, GLES30.GL_FLOAT, false, strideBytes, 24)
          particleDrawRanges(particleCounts).forEach { (startPoint, pointCount, isContact) ->
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, startPoint * 6, pointCount * 6)
            sparkleCalls++
            if (isContact) contactHighlightDrawCalls++
          }
          GLES30.glBindVertexArray(0)
          contactHighlightVertexCount = contactHighlightCount * 6
        } else {
          val strideBytes = PerimeterWaterLightParticles.POINT_STRIDE_FLOATS * 4
          GLES30.glBindVertexArray(pointVao)
          GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, pointVbo)
          GLES30.glBufferSubData(
            GLES30.GL_ARRAY_BUFFER,
            0,
            sparkleCount * strideBytes,
            particles.pointUploadBuffer(sparkleCount),
          )
          GLES30.glEnableVertexAttribArray(0)
          GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
          GLES30.glEnableVertexAttribArray(1)
          GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, 8)
          GLES30.glEnableVertexAttribArray(2)
          GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 12)
          GLES30.glEnableVertexAttribArray(3)
          GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 16)
          GLES30.glEnableVertexAttribArray(4)
          GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, strideBytes, 20)
          GLES30.glDisableVertexAttribArray(5)
          GLES30.glVertexAttrib2f(5, 0.5f, 0.5f)
          particleDrawRanges(particleCounts).forEach { (startPoint, pointCount, isContact) ->
            GLES30.glDrawArrays(GLES30.GL_POINTS, startPoint, pointCount)
            sparkleCalls++
            if (isContact) contactHighlightDrawCalls++
          }
          GLES30.glBindVertexArray(0)
          contactHighlightVertexCount = contactHighlightCount
        }
        if (gpuMaterials != null) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }
        if (useStageSprites) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
          for (unit in intArrayOf(GLES30.GL_TEXTURE1, GLES30.GL_TEXTURE2)) {
            GLES30.glActiveTexture(unit)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
          }
          if (assetIdentity != null) {
            val identity = assetIdentity
            if (perimeterDropletCount > 0) {
              requireNotNull(f1Assets).markConsumed(
                "B12", "B12_droplet_atlas", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uDropletAtlas", "perimeter.droplet_atlas", perimeterDropletCount.toLong(),
              )
            }
            if (particleCounts.cornerSparkleCount + particleCounts.sideGlintCount > 0) {
              requireNotNull(f1Assets).markConsumed(
                "B11", "B11_sparkle_atlas", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uPerimeterSparkleAtlas", "perimeter.sparkle_atlas",
                (particleCounts.cornerSparkleCount + particleCounts.sideGlintCount).toLong(),
              )
            }
            if (contactHighlightCount > 0) {
              requireNotNull(f1Assets).markConsumed(
                "A09", "A09_photo_contact_glow_mask", identity.frameId, identity.photoGenerationId, identity.taskId,
                identity.hostInstanceId, identity.sessionId, identity.layoutRevision, identity.replayToken,
                "uPhotoContactGlowMask", "orb_energy.photo_contact_glow_mask", contactHighlightCount.toLong(),
              )
            }
            if (sparkleCount > 0) {
              recordF2BreadcrumbOnce(
                event = "WATERLIGHT_PARTICLE_EMITTED", assetId = "B11_B12", identity = identity,
                contextEpoch = f1Assets?.contextEpoch ?: identity.contextEpoch,
                metrics = mapOf(
                  "sparkleCount" to sparkleCount, "perimeterDropletCount" to perimeterDropletCount,
                  "cornerSparkleCount" to particleCounts.cornerSparkleCount,
                  "sideGlintCount" to particleCounts.sideGlintCount,
                  "contactHighlightCount" to contactHighlightCount, "joinHighlightCount" to joinHighlightCount,
                  "drawCalls" to sparkleCalls, "drawFrameId" to identity.frameId,
                  "renderMode" to if (debugOptions.debugInspection) "DEBUG_INSPECTION" else "PRODUCTION_RECOGNITION",
                ),
              )
            }
            if (joinHighlightCount > 0) {
              recordF2BreadcrumbOnce(
                event = "TOP_JOIN_RENDERED", assetId = "B11_JOIN_GLINT", identity = identity,
                contextEpoch = f1Assets?.contextEpoch ?: identity.contextEpoch,
                metrics = mapOf(
                  "joinHighlightCount" to joinHighlightCount, "drawCalls" to sparkleCalls,
                  "drawFrameId" to identity.frameId,
                  "renderMode" to if (debugOptions.debugInspection) "DEBUG_INSPECTION" else "PRODUCTION_RECOGNITION",
                ),
              )
            }
          }
        } else if (gpuMaterials != null) {
          GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }
      }
    }

    if (!debugOptions.debugTransparentOutput) lastDrawStats = PerimeterDrawStats(
      vertexCount = drawnRibbonVerts,
      drawCalls = drawnRibbonCalls,
      shaderLinked = true,
      vaoIds = (strips.map { it.vao } + f2Meshes.map { it.vao }).filter { it != 0 },
      vboIds = (strips.map { it.vbo } + f2Meshes.map { it.vbo }).filter { it != 0 },
      sparkleCount = sparkleCount,
      sparkleDrawCalls = sparkleCalls,
      usedQuadFallback = usedQuadFallback,
      maxAliasedPointSizePx = maxAliasedPointSizePx,
      refractionEnabled = hasRefraction,
      refractionTexId = if (hasRefraction) refractionTexId else 0,
      usedV2Material = gpuMaterials != null,
      boundMaterialTextureIds = gpuMaterials?.let { bundle ->
        bundle.layers.values.flatMap { listOf(it.rgba, it.normal, it.flow) } + bundle.dropletAtlas
      }.orEmpty() + if (useStage05Material) {
        listOf(
          f1Assets?.texture("B13") ?: 0,
          f1Assets?.texture("B14") ?: 0,
          f1Assets?.texture("B15", "main_l.png") ?: 0,
          f1Assets?.texture("B15", "emerald_l.png") ?: 0,
          f1Assets?.texture("B15", "secondary_l.png") ?: 0,
          f1Assets?.texture("B15", "gold_l.png") ?: 0,
          f1Assets?.texture("B17") ?: 0,
        ) + listOf("top_left_l.png", "top_right_l.png", "bottom_left_l.png", "bottom_right_l.png", "top_join_l.png", "bottom_contact_l.png")
          .map { f1Assets?.texture("B16", it) ?: 0 }
      } else emptyList(),
      layerDrawCalls = layerDrawCalls.toMap(),
      perimeterDropletCount = perimeterDropletCount,
      contactHighlightCount = contactHighlightCount,
      contactHighlightVertexCount = contactHighlightVertexCount,
      contactHighlightDrawCalls = contactHighlightDrawCalls,
      taskChannelDropletCount = taskChannelDropletCount,
      joinHighlightCount = joinHighlightCount,
      independentMeshDraws = drawnF2MeshIds.size,
      independentMeshIds = drawnF2MeshIds.toList(),
      geometryFingerprints = f2Fingerprints.toMap(),
      f2MeshVertexCounts = f2MeshVertexCounts.toMap(),
      f2MaterialBindings = f2MaterialBindings.toMap(),
      debugControlPointCount = debugControlPointCount,
      debugInspection = debugOptions.debugInspection,
    )
  }

  private fun particleDrawRanges(
    counts: PerimeterParticleCounts,
  ): List<Triple<Int, Int, Boolean>> {
    val total = counts.totalPointCount
    val contactCount = counts.contactHighlightCount
    val contactStart = counts.contactHighlightStartIndex
    if (contactCount <= 0 || contactStart < 0) return listOf(Triple(0, total, false))
    val contactEnd = (contactStart + contactCount).coerceAtMost(total)
    return buildList(3) {
      if (contactStart > 0) add(Triple(0, contactStart, false))
      if (contactEnd > contactStart) add(Triple(contactStart, contactEnd - contactStart, true))
      if (contactEnd < total) add(Triple(contactEnd, total - contactEnd, false))
    }
  }

  private fun bindStageTexture(unit: Int, textureId: Int) {
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
  }

  private fun recordF2BreadcrumbOnce(
    event: String,
    assetId: String,
    identity: Stage04_05FrameIdentity,
    contextEpoch: Long,
    status: String = "GPU_DRAW_SUBMITTED",
    metrics: Map<String, Any?>,
  ) {
    val key = "${identity.sessionId}:$event:$assetId"
    if (!f2BreadcrumbKeys.add(key)) return
    if (f2BreadcrumbKeys.size > 256) f2BreadcrumbKeys.remove(f2BreadcrumbKeys.first())
    RuntimeBreadcrumbStore.record(
      event = event,
      status = status,
      module = "PerimeterWaterLightRenderer",
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      sessionId = identity.sessionId,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = contextEpoch,
      layoutRevision = identity.layoutRevision,
      replayToken = identity.replayToken,
      durable = true,
      metrics = metrics + mapOf(
        "sourceAssetId" to assetId,
        "sessionIdentity" to identity.sessionId,
        "timestampMonotonicMs" to android.os.SystemClock.elapsedRealtime(),
      ),
    )
  }

  private fun f2MaterialPassMask(enabled: Set<String>): Int = listOf(
    "P01_TRANSPARENT_WATER_BODY", "P02_LOCAL_REFRACTION", "P03_INTERNAL_FLOW",
    "P04_FRESNEL_HIGHLIGHT", "P05_EMERALD_FILAMENT", "P06_GOLD_FILAMENT",
    "P07_DROPLET_SPARKLE", "P08_EVENT_LOCAL_BLOOM",
  ).foldIndexed(0) { index, mask, pass -> if (pass in enabled) mask or (1 shl index) else mask }

  private fun drawF2ControlPoints(
    layout: TaskSceneLayoutSnapshot,
    enabledAssetIds: Set<String>,
    referenceFrame: F2ReferenceFrame,
    showSource: Boolean,
    showMapped: Boolean,
  ): Int {
    val activeProgram = sparkleProgram ?: return 0
    if (pointVao == 0 || pointVbo == 0) return 0
    val meshes = f2Meshes.filter { it.spec.assetId in enabledAssetIds }
    val sourcePoints = if (showSource) meshes.asSequence()
      .flatMap { it.builtMesh?.sourceControlPoints.orEmpty().asSequence() }
      .map { point ->
        Vec2(
          layout.photoFrame.leftPx + (point.x - referenceFrame.minX) / referenceFrame.width * layout.photoFrame.widthPx,
          layout.photoFrame.topPx + (point.y - referenceFrame.minY) / referenceFrame.height * layout.photoFrame.heightPx,
        )
      }.distinct().take(PerimeterWaterLightParticles.MAX_POINTS).toList() else emptyList()
    val mappedPoints = if (showMapped) meshes.asSequence()
      .flatMap { it.builtMesh?.mappedControlPoints.orEmpty().asSequence() }
      .distinct().take(PerimeterWaterLightParticles.MAX_POINTS).toList() else emptyList()
    fun draw(points: List<Vec2>, debugColor: Int): Int {
      if (points.isEmpty()) return 0
      val packed = FloatArray(points.size * PerimeterWaterLightParticles.POINT_STRIDE_FLOATS)
      points.forEachIndexed { index, point ->
        val offset = index * PerimeterWaterLightParticles.POINT_STRIDE_FLOATS
        packed[offset] = (point.x / layout.surfaceWidthPx.coerceAtLeast(1)) * 2f - 1f
        packed[offset + 1] = 1f - (point.y / layout.surfaceHeightPx.coerceAtLeast(1)) * 2f
        packed[offset + 2] = 7f
        packed[offset + 3] = 1f
        packed[offset + 4] = 1f
        packed[offset + 5] = -1f
      }
      val strideBytes = PerimeterWaterLightParticles.POINT_STRIDE_FLOATS * 4
      activeProgram.use()
      activeProgram.setInt("uUseQuad", 0)
      activeProgram.setInt("uTaskVisualDebug", debugColor)
      activeProgram.setFloat("uHdrScale", 1f)
      activeProgram.setInt("uDirectDisplayLdr", if (material.directDisplayLdr) 1 else 0)
      activeProgram.setInt("uUseDropletAtlas", 0)
      activeProgram.setInt("uUseSparkleAtlas", 0)
      activeProgram.setInt("uUsePhotoContactMask", 0)
      GLES30.glBindVertexArray(pointVao)
      GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, pointVbo)
      GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, packed.size * 4, GlBufferUtils.toFloatBuffer(packed))
      GLES30.glEnableVertexAttribArray(0)
      GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
      GLES30.glEnableVertexAttribArray(1)
      GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, 8)
      GLES30.glEnableVertexAttribArray(2)
      GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 12)
      GLES30.glEnableVertexAttribArray(3)
      GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 16)
      GLES30.glEnableVertexAttribArray(4)
      GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, strideBytes, 20)
      GLES30.glDrawArrays(GLES30.GL_POINTS, 0, points.size)
      GLES30.glBindVertexArray(0)
      return points.size
    }
    return draw(sourcePoints, 3) + draw(mappedPoints, 4)
  }

  private fun rebuildStripsIfNeeded(
    layout: TaskSceneLayoutSnapshot,
    table: PerimeterArcLengthTable,
    identity: Stage04_05FrameIdentity? = null,
  ) {
    if (
      cachedPhoto == layout.photoFrame &&
      cachedSurfaceW == layout.surfaceWidthPx &&
      cachedSurfaceH == layout.surfaceHeightPx &&
      cachedTable === table
    ) {
      return
    }
    cachedPhoto = layout.photoFrame
    cachedSurfaceW = layout.surfaceWidthPx
    cachedSurfaceH = layout.surfaceHeightPx
    cachedTable = table

    val strideBytes = PerimeterRibbonMeshBuilder.FLOATS_PER_VERTEX * 4
    if (f2Meshes.isNotEmpty()) {
      val assets = requireNotNull(stageAssets) { "F2_STAGE_ASSETS_MISSING" }
      for (gpuMesh in f2Meshes) {
        if (gpuMesh.vao == 0 || gpuMesh.vbo == 0) continue
        val spec = gpuMesh.spec
        val source = assets.svgGeometry[spec.assetId] ?: error("F2_SOURCE_SVG_NOT_COMPILED:${spec.assetId}")
        val buildStartNs = android.os.SystemClock.elapsedRealtimeNanos()
        val mesh = PerimeterIndependentMeshBuilder.build(
          asset = source,
          spec = spec,
          referenceFrame = assets.f2Contracts.referenceFrame,
          liveTable = table,
          surfaceWidthPx = layout.surfaceWidthPx,
          surfaceHeightPx = layout.surfaceHeightPx,
          adaptiveErrorPx = assets.f2Contracts.adaptiveErrorTargetPx,
          maximumSamples = assets.f2Contracts.maximumSamplesPerPath,
          layoutRevision = identity?.layoutRevision ?: 0L,
        )
        gpuMesh.builtMesh = mesh
        gpuMesh.lastIdentity = identity
        gpuMesh.vertexCount = mesh.vertices.size / PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX
        val f2StrideBytes = PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX * 4
        GLES30.glBindVertexArray(gpuMesh.vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gpuMesh.vbo)
        GLES30.glBufferData(
          GLES30.GL_ARRAY_BUFFER,
          mesh.vertices.size * 4,
          GlBufferUtils.toFloatBuffer(mesh.vertices),
          GLES30.GL_STATIC_DRAW,
        )
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, f2StrideBytes, 8)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 24)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 32)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 40)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, f2StrideBytes, 48)
        GLES30.glEnableVertexAttribArray(6)
        GLES30.glVertexAttribPointer(6, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 52)
        // R1 cross-section attributes: location matches PerimeterIndependentMeshBuilder layout.
        GLES30.glEnableVertexAttribArray(7)
        GLES30.glVertexAttribPointer(7, 1, GLES30.GL_FLOAT, false, f2StrideBytes, 60)
        GLES30.glEnableVertexAttribArray(8)
        GLES30.glVertexAttribPointer(8, 1, GLES30.GL_FLOAT, false, f2StrideBytes, 64)
        GLES30.glEnableVertexAttribArray(9)
        GLES30.glVertexAttribPointer(9, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 68)
        GLES30.glEnableVertexAttribArray(10)
        GLES30.glVertexAttribPointer(10, 1, GLES30.GL_FLOAT, false, f2StrideBytes, 76)
        GLES30.glEnableVertexAttribArray(11)
        GLES30.glVertexAttribPointer(11, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 80)
        // P0-1: upload EBO for indexed GL_TRIANGLES drawing of the 5-sample cross-section.
        gpuMesh.indexCount = mesh.indexCount
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, gpuMesh.ebo)
        GLES30.glBufferData(
          GLES30.GL_ELEMENT_ARRAY_BUFFER,
          mesh.indices.size * 2,
          GlBufferUtils.toShortBuffer(mesh.indices),
          GLES30.GL_STATIC_DRAW,
        )
        val elapsedMs = (android.os.SystemClock.elapsedRealtimeNanos() - buildStartNs) / 1_000_000f
        val sourcePath = source.paths.single { it.pathId == mesh.sourcePathId }
        RuntimeBreadcrumbStore.record(
          event = "MESH_GEOMETRY_MAPPED",
          status = "INDEPENDENT_SOURCE_CURVE_MAPPED",
          module = "PerimeterIndependentMeshBuilder",
          photoGenerationId = identity?.photoGenerationId ?: 0L,
          taskId = identity?.taskId ?: 0L,
          sessionId = identity?.sessionId ?: "NO_SESSION",
          hostInstanceId = identity?.hostInstanceId ?: "NO_HOST",
          contextEpoch = assets.contextEpoch,
          layoutRevision = identity?.layoutRevision ?: 0L,
          replayToken = identity?.replayToken ?: 0L,
          durable = true,
          metrics = mapOf(
            "assetId" to spec.assetId, "sourcePathId" to mesh.sourcePathId,
            "sourcePath" to spec.sourcePath, "sourceRevision" to spec.sourceRevision,
            "sourceCommands" to sourcePath.sourceCommands,
            "sourceControlPointCount" to sourcePath.originalControlPoints.size,
            "mappedControlPoints" to mesh.mappedControlPoints.map { listOf(it.x, it.y) },
            "geometryFingerprint" to mesh.geometryFingerprint,
            "meshId" to "${spec.assetId}:${mesh.geometryFingerprint.take(12)}:${assets.contextEpoch}:${identity?.layoutRevision ?: 0L}",
            "sampleCount" to mesh.centerlineSamples.size, "pathLengthPx" to mesh.pathLengthPx,
            "adaptiveErrorTargetPx" to assets.f2Contracts.adaptiveErrorTargetPx,
            "layoutRevision" to (identity?.layoutRevision ?: 0L),
          ),
        )
        RuntimeBreadcrumbStore.record(
          event = "INDEPENDENT_MESH_CREATED",
          status = "SOURCE_CONTROL_POINTS_CONSUMED",
          module = "PerimeterIndependentMeshBuilder",
          photoGenerationId = identity?.photoGenerationId ?: 0L,
          taskId = identity?.taskId ?: 0L,
          sessionId = identity?.sessionId ?: "NO_SESSION",
          hostInstanceId = identity?.hostInstanceId ?: "NO_HOST",
          contextEpoch = assets.contextEpoch,
          layoutRevision = identity?.layoutRevision ?: 0L,
          replayToken = identity?.replayToken ?: 0L,
          durable = true,
          metrics = mapOf(
            "assetId" to spec.assetId, "sourcePathId" to mesh.sourcePathId,
            "geometryFingerprint" to mesh.geometryFingerprint,
            "meshId" to "${spec.assetId}:${mesh.geometryFingerprint.take(12)}:${assets.contextEpoch}:${identity?.layoutRevision ?: 0L}",
            "vertexCount" to gpuMesh.vertexCount, "indexCount" to mesh.indexCount,
            "vertexBufferRange" to listOf(0, mesh.vertices.size),
            "indexBufferRange" to listOf(0, mesh.indices.size * 2),
            "materialId" to spec.materialId, "motionProfileId" to spec.motionProfileId,
            "sourceControlPointCount" to sourcePath.originalControlPoints.size,
            "sampleCount" to mesh.centerlineSamples.size, "pathLengthPx" to mesh.pathLengthPx,
            "meshBuildTimeMs" to elapsedMs,
          ),
        )
        RuntimeBreadcrumbStore.record(
          event = "MESH_GPU_BUFFER_UPLOADED",
          status = "STATIC_VERTEX_BUFFER_READY",
          module = "PerimeterWaterLightRenderer",
          photoGenerationId = identity?.photoGenerationId ?: 0L,
          taskId = identity?.taskId ?: 0L,
          sessionId = identity?.sessionId ?: "NO_SESSION",
          hostInstanceId = identity?.hostInstanceId ?: "NO_HOST",
          contextEpoch = assets.contextEpoch,
          layoutRevision = identity?.layoutRevision ?: 0L,
          replayToken = identity?.replayToken ?: 0L,
          durable = true,
          metrics = mapOf(
            "assetId" to spec.assetId, "geometryFingerprint" to mesh.geometryFingerprint,
            "vertexCount" to gpuMesh.vertexCount, "indexCount" to mesh.indexCount,
            "vertexBytes" to mesh.vertices.size * 4, "indexBytes" to mesh.indices.size * 2,
            "vboId" to gpuMesh.vbo, "eboId" to gpuMesh.ebo, "contextEpoch" to assets.contextEpoch,
          ),
        )
      }
      f2ParticlePaths = f2Meshes.mapNotNull { gpuMesh ->
        gpuMesh.builtMesh?.takeIf { gpuMesh.vertexCount > 0 }?.let { geometry ->
          PerimeterParticlePath(
            assetId = gpuMesh.spec.assetId,
            geometry = geometry,
            baseWidthPx = gpuMesh.spec.baseWidthPhotoW * table.geometry.widthPx,
          )
        }
      }
    } else {
      for (strip in strips) {
        if (strip.vao == 0 || strip.vbo == 0) continue
        val verts = PerimeterRibbonMeshBuilder.buildLayerStripNdc(
          table = table,
          side = strip.side,
          layer = strip.layer,
          surfaceWidthPx = layout.surfaceWidthPx,
          surfaceHeightPx = layout.surfaceHeightPx,
          widthProfile = material.widthProfile,
        )
        strip.vertexCount = verts.size / PerimeterRibbonMeshBuilder.FLOATS_PER_VERTEX

        GLES30.glBindVertexArray(strip.vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, strip.vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, GlBufferUtils.toFloatBuffer(verts), GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, strideBytes, 8)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, strideBytes, 24)
      }
    }
    GLES30.glBindVertexArray(0)
  }

  fun release() {
    v2Textures?.releaseOnGlThread()
    v2Textures = null
    stageAssets = null
    ribbonProgram?.release()
    ribbonProgram = null
    sparkleProgram?.release()
    sparkleProgram = null
    val vaos = (strips.map { it.vao } + f2Meshes.map { it.vao }).filter { it != 0 }.toIntArray()
    val vbos = (strips.map { it.vbo } + f2Meshes.map { it.vbo }).filter { it != 0 }.toIntArray()
    val ebos = f2Meshes.map { it.ebo }.filter { it != 0 }.toIntArray()
    if (vaos.isNotEmpty()) GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
    if (vbos.isNotEmpty()) GLES30.glDeleteBuffers(vbos.size, vbos, 0)
    if (ebos.isNotEmpty()) GLES30.glDeleteBuffers(ebos.size, ebos, 0)
    for (s in strips) {
      s.vao = 0
      s.vbo = 0
      s.vertexCount = 0
    }
    f2Meshes.forEach { mesh ->
      val identity = mesh.lastIdentity
      val built = mesh.builtMesh
      if (identity != null && built != null) {
        recordF2BreadcrumbOnce(
          event = "WATERLIGHT_MESH_RELEASED", assetId = mesh.spec.assetId, identity = identity,
          contextEpoch = stageAssets?.contextEpoch ?: identity.contextEpoch,
          status = "GPU_RESOURCES_DELETED",
          metrics = mapOf(
            "meshId" to "${mesh.spec.assetId}:${built.geometryFingerprint.take(12)}:${identity.contextEpoch}:${identity.layoutRevision}",
            "geometryFingerprint" to built.geometryFingerprint,
            "vertexCount" to mesh.vertexCount, "indexCount" to mesh.indexCount,
            "vaoId" to mesh.vao, "vboId" to mesh.vbo, "eboId" to mesh.ebo,
            "releaseReason" to "renderer_release_or_context_rebuild",
          ),
        )
      }
      mesh.vao = 0
      mesh.vbo = 0
      mesh.ebo = 0
      mesh.vertexCount = 0
      mesh.indexCount = 0
      mesh.builtMesh = null
      mesh.drawCount = 0L
      mesh.lastIdentity = null
    }
    f2Meshes = emptyList()
    f2ParticlePaths = emptyList()
    f2DrawCounts.clear()
    f2BreadcrumbKeys.clear()
    refractionUnavailableSessions.clear()
    val extraVaos = intArrayOf(pointVao, quadVao).filter { it != 0 }.toIntArray()
    val extraVbos = intArrayOf(pointVbo, quadVbo).filter { it != 0 }.toIntArray()
    if (extraVaos.isNotEmpty()) GLES30.glDeleteVertexArrays(extraVaos.size, extraVaos, 0)
    if (extraVbos.isNotEmpty()) GLES30.glDeleteBuffers(extraVbos.size, extraVbos, 0)
    pointVao = 0
    pointVbo = 0
    quadVao = 0
    quadVbo = 0
    cachedPhoto = null
    cachedTable = null
    lastDrawStats = PerimeterDrawStats()
  }

  companion object {
    const val LAYER_RGBA_TEXTURE_UNIT = 1
    const val LAYER_NORMAL_TEXTURE_UNIT = 2
    const val LAYER_FLOW_TEXTURE_UNIT = 3
    const val DROPLET_ATLAS_TEXTURE_UNIT = 4
    const val STAGE_FLOW_TEXTURE_UNIT = 5
    const val STAGE_NORMAL_TEXTURE_UNIT = 6
    const val STAGE_COVERAGE_TEXTURE_UNIT = 7
    const val STAGE_COLOR_LUT_TEXTURE_UNIT = 8
    const val STAGE_BLOOM_TOP_LEFT_TEXTURE_UNIT = 9
    const val STAGE_BLOOM_TOP_RIGHT_TEXTURE_UNIT = 10
    const val STAGE_BLOOM_BOTTOM_LEFT_TEXTURE_UNIT = 11
    const val STAGE_BLOOM_BOTTOM_RIGHT_TEXTURE_UNIT = 12
    const val STAGE_BLOOM_TOP_JOIN_TEXTURE_UNIT = 13
    const val STAGE_BLOOM_BOTTOM_CONTACT_TEXTURE_UNIT = 14
    const val STAGE_SECONDARY_COVERAGE_TEXTURE_UNIT = 15
  }
}
