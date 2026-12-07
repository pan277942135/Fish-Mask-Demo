package com.yujian.fishmasklab.integration.orb.task

import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class F2RuntimeContractsTest {
  @Test
  fun `runtime contracts parse into the same production mesh material order and motion values`() {
    val cwd = File(".").canonicalFile
    val root = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
    val contractDir = File(root, "app/src/main/assets/stage04_05_waterlight/f2")
    fun json(name: String) = JSONObject(File(contractDir, name).readText())

    val contracts = F2RuntimeContracts.parse(
      mesh = json("F2_MESH_GEOMETRY_CONTRACT.json"),
      material = json("F2_SHADER_MATERIAL_CONTRACT.json"),
      composite = json("F2_LAYER_COMPOSITE_CONTRACT.json"),
      motion = json("F2_MOTION_CURVE_CONTRACT.json"),
    )

    assertEquals((2..10).map { "B" + it.toString().padStart(2, '0') }.toSet(),
      contracts.meshSpecs.map { it.assetId }.toSet())
    assertEquals("B02_main_perimeter_ribbon_v1_7.svg", contracts.meshSpecs.single { it.assetId == "B02" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.7", contracts.meshSpecs.single { it.assetId == "B02" }.sourceRevision)
    assertEquals("B03_secondary_ribbon_left_v2_4.svg", contracts.meshSpecs.single { it.assetId == "B03" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v2.4.0", contracts.meshSpecs.single { it.assetId == "B03" }.sourceRevision)
    assertEquals("B04_secondary_ribbon_right_v2_4.svg", contracts.meshSpecs.single { it.assetId == "B04" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v2.4.0", contracts.meshSpecs.single { it.assetId == "B04" }.sourceRevision)
    assertEquals("B07_corner_loop_top_left_v1_9.svg", contracts.meshSpecs.single { it.assetId == "B07" }.sourcePath.substringAfterLast('/'))
    assertEquals("B08_corner_loop_top_right_v1_9.svg", contracts.meshSpecs.single { it.assetId == "B08" }.sourcePath.substringAfterLast('/'))
    assertEquals("B09_corner_loop_bottom_left_v1_9.svg", contracts.meshSpecs.single { it.assetId == "B09" }.sourcePath.substringAfterLast('/'))
    assertEquals("B10_corner_loop_bottom_right_v1_9.svg", contracts.meshSpecs.single { it.assetId == "B10" }.sourcePath.substringAfterLast('/'))
    assertTrue((7..10).all { index ->
      contracts.meshSpecs.single { it.assetId == "B" + index.toString().padStart(2, '0') }.sourceRevision ==
        "F2.1-reference-derived-v1.9"
    })
    val expectedLaneOffsets = mapOf("B02" to 0f, "B03" to 9.5f, "B04" to 9.5f, "B05" to 0f, "B06" to 0f)
    expectedLaneOffsets.forEach { (id, offsetPx) ->
      val mapping = contracts.meshSpecs.single { it.assetId == id }.coverageShaderMapping(
        contracts.coverageTextureWidthPx, contracts.coverageTextureHeightPx,
      )
      assertEquals("$id inward B15 lane offset", offsetPx, mapping.laneOffsetTexturePx, 0.000001f)
    }
    assertEquals(512f, contracts.coverageTextureWidthPx, 0f)
    assertEquals("B06_gold_perimeter_lane_v1_2.svg", contracts.meshSpecs.single { it.assetId == "B06" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.2", contracts.meshSpecs.single { it.assetId == "B06" }.sourceRevision)
    assertEquals("INDEPENDENT_MESH_CENTERLINE", contracts.meshSpecs.single { it.assetId == "B05" }.coverageAnchorMode)
    assertEquals("INDEPENDENT_MESH_CENTERLINE", contracts.meshSpecs.single { it.assetId == "B06" }.coverageAnchorMode)
    assertEquals("EVENT_ACTIVATED_MESH", contracts.meshSpecs.single { it.assetId == "B10" }.coverageTexture)
    assertEquals(0.022f, contracts.meshSpecs.single { it.assetId == "B02" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.016f, contracts.meshSpecs.single { it.assetId == "B03" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.015f, contracts.meshSpecs.single { it.assetId == "B04" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.014f, contracts.meshSpecs.single { it.assetId == "B05" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.012f, contracts.meshSpecs.single { it.assetId == "B06" }.baseWidthPhotoW, 0.000001f)
    assertEquals(listOf("B01", "B16", "B03", "B04", "B02", "B05", "B06", "B07", "B08", "B09", "B10", "B11", "B12", "B13", "B14", "B15", "B17"),
      contracts.compositeOrder)
    assertEquals(0.14f, contracts.photoEdgeCue.hairlineAlpha, 0.000001f)
    assertEquals(0.025f, contracts.photoEdgeCue.outerShadowAlpha, 0.000001f)
    assertTrue(contracts.photoEdgeCue.isValid())
    assertEquals(350L, contracts.motion.contactMs)
    assertEquals(45L, contracts.motion.rightSidePhaseOffsetMs)
    assertEquals(setOf("PERIMETER_MAIN", "SECONDARY_LEFT", "SECONDARY_RIGHT", "EMERALD_LEFT", "GOLD_RIGHT",
      "CORNER_TOP_LEFT", "CORNER_TOP_RIGHT", "CORNER_BOTTOM_LEFT", "CORNER_BOTTOM_RIGHT"),
      contracts.spatialRibbonMotionProfiles.keys)
    assertEquals(6.0f, contracts.spatialRibbonMotionProfiles.getValue("PERIMETER_MAIN").waveCyclesA, 0.000001f)
    assertEquals(9.0f, contracts.spatialRibbonMotionProfiles.getValue("SECONDARY_LEFT").waveCyclesB, 0.000001f)
    assertNotEquals(
      contracts.spatialRibbonMotionProfiles.getValue("SECONDARY_LEFT"),
      contracts.spatialRibbonMotionProfiles.getValue("SECONDARY_RIGHT"),
    )
    val postVisibility = contracts.postPropagationVisibility
    assertEquals(setOf("B02", "B03", "B04"), postVisibility.enabledAssetIds)
    assertEquals("INDEPENDENT_SOURCE_NORMALIZED_ARC", postVisibility.coordinate)
    assertEquals(0.14f, postVisibility.minimumVisibility, 0.000001f)
    assertEquals(0.14f, postVisibility.minimumFor("B02"), 0.000001f)
    assertEquals(0.65f, postVisibility.minimumFor("B03"), 0.000001f)
    assertEquals(0.65f, postVisibility.minimumFor("B04"), 0.000001f)
    val mainMotion = contracts.spatialRibbonMotionProfiles.getValue("PERIMETER_MAIN")
    val activeAtZero = postVisibility.activeIntervals(
      flowTimeSec = 0f, phaseRadians = 0.4f,
      cyclesA = mainMotion.waveCyclesA, cyclesB = mainMotion.waveCyclesB,
    )
    val activeLater = postVisibility.activeIntervals(
      flowTimeSec = 2.5f, phaseRadians = 0.4f,
      cyclesA = mainMotion.waveCyclesA, cyclesB = mainMotion.waveCyclesB,
    )
    assertTrue("post-propagation energy must leave visible intervals and genuine gaps", activeAtZero.size >= 3)
    assertTrue("post-propagation energy must not fill the full independent curve",
      activeAtZero.sumOf { (it[1] - it[0]).toDouble() } < 0.85)
    assertNotEquals("local visibility windows must travel with the material clock", activeAtZero, activeLater)
    val visibilitySamples = (0..512).map { index ->
      postVisibility.envelope(index / 512f, 0f, 0.4f, mainMotion.waveCyclesA, mainMotion.waveCyclesB)
    }
    assertTrue("the moving energy window must retain its bounded transparent undercurrent", visibilitySamples.min() >= 0.14f)
    assertTrue("bright intervals must remain distinct from the undercurrent", visibilitySamples.max() > 0.60f)
    assertEquals("INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV", contracts.textureCoordinateSpaces["B13"])
    assertEquals("INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV", contracts.textureCoordinateSpaces["B14"])
    assertEquals("LOGICAL_EDGE_ARC_AND_MESH_CROSS_SECTION_UV", contracts.textureCoordinateSpaces["B15"])
    assertEquals(0.857421875f, contracts.coverageFrameScaleX, 0.000001f)
    assertEquals(0.8859375f, contracts.coverageFrameScaleY, 0.000001f)
    assertEquals("LIVE_PERIMETER_ARC_NORMALIZED", contracts.textureCoordinateSpaces["B17"])
    assertEquals(0.12f, contracts.opticalProfile.bodyInnerFadeEndU, 0.000001f)
    assertEquals(0.74f, contracts.opticalProfile.bodyOuterFadeStartU, 0.000001f)
    assertEquals(0f, contracts.opticalProfile.bodyEdgeFloor, 0.000001f)
    assertEquals(0.86f, contracts.opticalProfile.edgeCenterAbsU, 0.000001f)
    assertEquals(0.105f, contracts.opticalProfile.edgeWidthAbsU, 0.000001f)
    assertEquals(0.12f, contracts.opticalProfile.flowUvTravelPerSecond, 0.000001f)
    assertEquals(1.8f, contracts.opticalProfile.vertexOscillationScale, 0.000001f)
    assertEquals(2.0f, contracts.opticalProfile.normalMapRefractionGain, 0.000001f)
    assertEquals(0.85f, contracts.opticalProfile.edgeNormalSpecularGain, 0.000001f)
    assertEquals(0.85f, contracts.opticalProfile.edgeMaximumContribution, 0.000001f)
    assertEquals(0.32f, contracts.opticalProfile.edgeHighlightAlphaGain, 0.000001f)
    assertEquals(0.5f, contracts.opticalProfile.edgeSpecularEmissionGain, 0.000001f)
    assertEquals(4.2f, contracts.opticalProfile.edgeFresnelGain, 0.000001f)
    assertEquals(1.7f, contracts.opticalProfile.edgeArcPulseCycles, 0.000001f)
    assertEquals(1.25f, contracts.opticalProfile.edgeArcPulseRadiansPerSecond, 0.000001f)
    assertEquals(0.08f, contracts.opticalProfile.edgeArcPulseMinimum, 0.000001f)
    assertEquals(3.0f, contracts.opticalProfile.edgeArcPulsePower, 0.000001f)
    assertTrue(contracts.boundedEmission.isValid())
    assertEquals(0.50f, contracts.boundedEmission.p05EmeraldGain, 0.000001f)
    assertEquals(0.55f, contracts.boundedEmission.p06GoldGain, 0.000001f)
    assertEquals(listOf(0.18f, 1.0f, 0.52f), contracts.boundedEmission.p05EmeraldDisplaySrgb)
    assertEquals(listOf(1.0f, 0.86f, 0.52f), contracts.boundedEmission.p06GoldDisplaySrgb)
    assertEquals(0.42f, contracts.boundedEmission.crossSectionSigma, 0.000001f)
    assertEquals(0.78f, contracts.boundedEmission.flowFloor, 0.000001f)
    assertEquals(0.54f, contracts.boundedEmission.goldSegmentFloor, 0.000001f)
    assertEquals(mapOf("B07" to 0.038f, "B08" to 0.052f, "B09" to 0.046f, "B10" to 0.040f),
      contracts.boundedEmission.cornerSparkleSizePhotoWByAssetId)
    assertEquals(mapOf("B07" to 0, "B08" to 2, "B09" to 2, "B10" to 0),
      contracts.boundedEmission.cornerSparkleAtlasCellByAssetId)
    assertEquals(0.036f, contracts.boundedEmission.sideGlintSizePhotoW, 0.000001f)
    val ice = contracts.materials.getValue("ICE_WATER_BODY")
    assertEquals(listOf(0.52f, 0.91f, 1.0f), ice.displayAlbedoSrgb)
    assertEquals(0.14f, ice.sourceTextureMix, 0.000001f)
    assertEquals(0.35f, ice.baseAlpha, 0.000001f)
    assertEquals(0.38f, ice.alphaMax, 0.000001f)
    val secondary = contracts.materials.getValue("SECONDARY_ICE_WATER")
    // B03/B04 display color follows the authored #34D9EC SVG stroke.
    assertEquals(listOf(0.20392157f, 0.8509804f, 0.9254902f), secondary.displayAlbedoSrgb)
    assertEquals(0.35f, secondary.baseAlpha, 0.000001f)
    assertEquals(0.38f, secondary.alphaMax, 0.000001f)
    assertEquals(2.5f, contracts.materials.getValue("ICE_WATER_BODY").refractionScalePxAtPhotoW918, 0.000001f)
    assertEquals(2.3f, contracts.materials.getValue("SECONDARY_ICE_WATER").refractionScalePxAtPhotoW918, 0.000001f)
    assertEquals(0.24f, contracts.materials.getValue("EMERALD_FILAMENT").baseAlpha, 0.000001f)
    assertEquals(0.22f, contracts.materials.getValue("GOLD_FILAMENT").baseAlpha, 0.000001f)
    assertEquals(listOf(0.04f, 0.76f, 0.28f), contracts.materials.getValue("EMERALD_FILAMENT").displayAlbedoSrgb)
    assertEquals(listOf(1.0f, 0.69f, 0.19f), contracts.materials.getValue("GOLD_FILAMENT").displayAlbedoSrgb)
    assertEquals("CORNER_GOLD_WATER", contracts.meshSpecs.single { it.assetId == "B07" }.materialId)
    assertEquals("CORNER_ICE_WATER", contracts.meshSpecs.single { it.assetId == "B08" }.materialId)
    assertEquals("CORNER_ICE_WATER", contracts.meshSpecs.single { it.assetId == "B09" }.materialId)
    assertEquals("CORNER_GOLD_WATER", contracts.meshSpecs.single { it.assetId == "B10" }.materialId)
    assertEquals(0, contracts.materials.getValue("CORNER_GOLD_WATER").layer)
    assertEquals(0.38f, contracts.materials.getValue("CORNER_GOLD_WATER").alphaMax, 0.000001f)
    assertEquals(10, PerimeterWaterLightMaterial.Tab2V22.dropletCountPerSide)
    assertEquals(9, contracts.meshSpecs.single { it.assetId == "B03" }.widthProfile.size)
    assertNotEquals(
      contracts.meshSpecs.single { it.assetId == "B03" }.widthProfile,
      contracts.meshSpecs.single { it.assetId == "B04" }.widthProfile,
    )
    val perimeterShader = TaskWaterLightShaders.PERIMETER_RIBBON_FRAG
    assertTrue(perimeterShader.contains("float androidY = uFboSize.y - gl_FragCoord.y"))
    assertTrue(perimeterShader.contains("vec2 f2CoveragePhotoUv = vCoverageEdgeUv +"))
    assertTrue(perimeterShader.contains("vCoverageNormal * (coverageOffsetPx / max(uPhotoFramePx.zw, vec2(1.0)))"))
    assertTrue(perimeterShader.contains("vCoverageLaneNormal * (uF2CoverageFrameScale * uF2CoverageTextureSizePx"))
    assertFalse(perimeterShader.contains("uF2CoveragePhotoEdgeAnchor"))
    assertTrue(perimeterShader.contains("(f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale"))
    assertTrue(perimeterShader.contains("uF2CoverageLaneOffsetTexturePx / max(uF2CoverageTextureSizePx, vec2(1.0))"))
    assertTrue(perimeterShader.contains("texture(uLayerCoverageTex, f2CoverageUv).r"))
    assertTrue(perimeterShader.contains("float bodyCoverage = isCornerLoop ? clamp(uF2EventActivation, 0.0, 1.0) : coverage;"))
    assertTrue(perimeterShader.contains("float coverage = clamp(texture(uLayerCoverageTex, f2CoverageUv).r, 0.0, 1.0) * uF2CoverageEnabled"))
    assertTrue(perimeterShader.contains("uF2DisplayAlbedoSrgb"))
    assertTrue(perimeterShader.contains("clamp(uF2SourceTextureMix, 0.0, 1.0)"))
    assertTrue(perimeterShader.contains("uF2EdgeFresnelGain"))
    assertTrue(perimeterShader.contains("uF2EdgeArcPulseCycles"))
    assertTrue(perimeterShader.contains("float edgePulse = mix("))
    assertTrue(perimeterShader.contains("uF2EdgeArcPulseMinimum"))
    assertTrue(perimeterShader.contains("uF2EdgeArcPulsePower"))
    assertTrue(perimeterShader.contains("float opticalHighlightAlpha = f2PassEnabled(3)"))
    assertTrue(perimeterShader.contains("texture(uStageNormalTex, animatedUv)"))
    assertTrue(perimeterShader.contains("tangentDirection * stageNormal.x + outwardDirection * stageNormal.y"))
    assertTrue(perimeterShader.contains("uF2NormalRefractionGain"))
    assertTrue(perimeterShader.contains("uF2FlowPulseRadiansPerSecond"))
    assertTrue(perimeterShader.contains("uF2FlowUvTravelPerSecond"))
    assertTrue(perimeterShader.contains("uF2PostPropagationVisibilityEnabled"))
    assertTrue(perimeterShader.contains("f2LocalEnergyEnvelope = 1.0;"))
    assertTrue(perimeterShader.contains("f2LocalEnergyEnvelope = mix(clamp(uF2VisibilityMinimum, 0.0, 0.75), 1.0, localEnergyWindow);"))
    assertTrue(perimeterShader.contains("float bodyCrossSection = mix(clamp(uF2BodyEdgeFloor, 0.0, 0.15), 1.0, bodyEnv);"))
    assertTrue(perimeterShader.contains("bodyAlpha = uF2BaseAlpha * bodyCoverage * bodyCrossSection * f2LocalEnergyEnvelope;"))
    assertTrue(perimeterShader.contains("smoothstep(0.0, uF2BodyInnerFadeEndU, u)"))
    assertTrue(perimeterShader.contains("smoothstep(uF2BodyOuterFadeStartU, 1.0, u)"))
    assertTrue(perimeterShader.contains("opticalHighlightAlpha = f2PassEnabled(3)"))
    assertTrue(perimeterShader.contains("float crestRate = uUseF2Material == 1 ? uF2FlowCrestRadiansPerSecond : 2.1;"))
    val legacyMaterialBranch = perimeterShader.substringAfter("} else if (uUseV2Material == 1) {")
      .substringBefore("} else if (uLayerKind == 0) {")
    assertFalse(legacyMaterialBranch.contains("f2OpticalHighlight"))
    val ldrOutput = perimeterShader.substringAfter("vec3 outRgb = col * uHdrScale;")
    assertFalse(ldrOutput.contains("outRgb = mix(outRgb, vec3(1.0), visibleOpticalHighlight);"))
    assertTrue(ldrOutput.contains("float p04Emission = f2PassEnabled(3)"))
    assertTrue(ldrOutput.contains("visibleOpticalHighlight * clamp(uF2EdgeSpecularEmissionGain, 0.0, 0.5)"))
    assertTrue(ldrOutput.contains("outRgb = outRgb * alpha + boundedEmission * emissionColorScale;"))
    assertTrue(perimeterShader.contains("bodyCoverage * bodyEnv * f2LocalEnergyEnvelope *"))
    assertTrue(perimeterShader.contains("uF2ResourceSeed == 5 && f2PassEnabled(4)"))
    assertTrue(perimeterShader.contains("uF2ResourceSeed == 6 && f2PassEnabled(5)"))
    assertTrue(perimeterShader.contains("if (alpha < 0.002 && uUseF2Material == 0) discard;"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2AmbientDisplacementPhotoW"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2FlowOscillationScale"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uUseF2Material == 1 ? vCurveU : s"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2PathMotionPhase"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2PathMotionCyclesA"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2PathMotionCyclesB"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2PathMotionAmplitudePhotoW"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains(
      "vCoverageWidthPx = aCoverageWidthPx * (uUseF2Material == 1 ? uF2WidthScale : 1.0)"
    ))
    assertTrue(perimeterShader.contains("outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("vCurveU = aArcU.w"))
    assertTrue(contracts.motion.isValid())
    assertTrue(contracts.opticalProfile.isValid())
    assertTrue(contracts.boundedEmission.isValid())
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_FRAG.contains("clamp(uF2FilamentEmissionGain, 0.0, 0.50)"))
    assertTrue(perimeterShader.contains("mix(f2FilamentTint, uF2FilamentDisplayColor, 0.72)"))
    assertTrue(TaskWaterLightShaders.TASK_SPARKLE_FRAG.contains("glintRays"))
    assertTrue(TaskWaterLightShaders.TASK_SPARKLE_FRAG.contains("diagonalRays"))
    assertFalse(contracts.materials.getValue("ICE_WATER_BODY").baseAlpha <= 0f)
  }

  @Test
  fun `B11 display referred star glints bypass the legacy HDR shoulder`() {
    val sparkle = TaskWaterLightShaders.TASK_SPARKLE_FRAG
    val displayOutput = sparkle.substringAfter("vec3 outRgb = col * uHdrScale;")
    assertTrue(displayOutput.contains("vKind > 2.5 && uUseSparkleAtlas == 1"))
    assertTrue(displayOutput.contains("outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));"))
    assertTrue(displayOutput.contains(
      "outRgb = clamp(outRgb / (vec3(1.0) + outRgb * 0.45), vec3(0.0), vec3(1.0));"
    ))
  }

  @Test
  fun `F2 photo shader consumes bounded low contrast edge cue from the composite profile`() {
    val shader = TaskWaterLightShaders.PHOTO_QUAD_FRAG
    val cwd = File(".").canonicalFile
    val root = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
    val renderer = File(
      root,
      "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PhotoTextureRenderer.kt",
    ).readText()
    val scene = File(
      root,
      "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/Tab2WaterWorldSceneRenderer.kt",
    ).readText()

    assertTrue(shader.contains("clamp(uPhotoEdgeHairlineAlpha, 0.0, 0.25)"))
    assertTrue(shader.contains("clamp(uPhotoEdgeShadowAlpha, 0.0, 0.06)"))
    assertTrue(renderer.contains("photoEdgeCue?.hairlineAlpha ?: LEGACY_PHOTO_EDGE_HAIRLINE_ALPHA"))
    assertTrue(renderer.contains("photoEdgeCue?.outerShadowAlpha ?: LEGACY_PHOTO_EDGE_SHADOW_ALPHA"))
    assertTrue(scene.contains("photoEdgeCue = stage04_05Assets?.f2Contracts?.photoEdgeCue"))
  }

  @Test
  fun `B05 and B06 independent centerlines follow their authored B15 color lanes`() {
    val cwd = File(".").canonicalFile
    val root = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
    val assetRoot = File(root, "app/src/main/assets")
    val contractDir = File(assetRoot, "stage04_05_waterlight/f2")
    fun json(name: String) = JSONObject(File(contractDir, name).readText())
    val contracts = F2RuntimeContracts.parse(
      mesh = json("F2_MESH_GEOMETRY_CONTRACT.json"),
      material = json("F2_SHADER_MATERIAL_CONTRACT.json"),
      composite = json("F2_LAYER_COMPOSITE_CONTRACT.json"),
      motion = json("F2_MOTION_CURVE_CONTRACT.json"),
    )
    val frame = contracts.referenceFrame
    val table = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(frame.minX, frame.minY, frame.maxX, frame.maxY, frame.cornerRadius)),
      512,
    )
    for ((assetId, colorLane, maskName) in listOf(
      Triple("B05", "emerald", "B15_alpha_coverage_emerald_l.png"),
      Triple("B06", "gold", "B15_alpha_coverage_gold_l.png"),
    )) {
      val spec = contracts.meshSpecs.single { it.assetId == assetId }
      val geometry = Stage04_05SvgPathCompiler.compile(File(assetRoot, spec.sourcePath).readText())
      val mesh = PerimeterIndependentMeshBuilder.build(
        geometry, spec, frame, table, 1000, 1200,
        contracts.adaptiveErrorTargetPx, contracts.maximumSamplesPerPath, 1L,
      )
      val coverage = BitmapFactory.decodeFile(
        File(assetRoot, "stage04_05_waterlight/photo_perimeter/textures/$maskName").absolutePath,
      )
      assertNotNull("B15 $colorLane alpha mask must decode", coverage)
      coverage!!
      try {
        val stride = PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX
        val coverageSamples = mesh.centerlineSamples.indices.map { sampleIndex ->
          // R1: each centerline sample owns a 5-vertex cross-section; the center sample (index 2)
          // carries the same edge anchor/normal data as the legacy inner/outer pair.
          val vertex =
            (sampleIndex * PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES +
              PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES / 2) * stride
          val edgeUv = Vec2(mesh.vertices[vertex + 8], mesh.vertices[vertex + 9])
          val normal = Vec2(mesh.vertices[vertex + 10], mesh.vertices[vertex + 11])
          val widthPx = mesh.vertices[vertex + 12]
          val laneNormal = Vec2(mesh.vertices[vertex + 13], mesh.vertices[vertex + 14])
          val uv = spec.coverageTextureUv(
            logicalEdgePhotoUv = edgeUv,
            outwardNormalTopLeft = normal,
            crossSectionU = 0.5f,
            meshWidthPx = widthPx,
            photoWidthPx = frame.width,
            photoHeightPx = frame.height,
            frameScaleX = contracts.coverageFrameScaleX,
            frameScaleY = contracts.coverageFrameScaleY,
            textureWidthPx = contracts.coverageTextureWidthPx,
            textureHeightPx = contracts.coverageTextureHeightPx,
            logicalEdgeOutwardNormalTopLeft = laneNormal,
          )
          val x = (uv.x * coverage.width).toInt().coerceIn(0, coverage.width - 1)
          val y = (uv.y * coverage.height).toInt().coerceIn(0, coverage.height - 1)
          Triple(mesh.centerlineSamples[sampleIndex], uv, Color.red(coverage.getPixel(x, y)))
        }
        val alpha = coverageSamples.map { it.third }
        val mean = alpha.average()
        val supportedFraction = alpha.count { it >= 128 }.toDouble() / alpha.size
        assertTrue("$assetId should follow the authored $colorLane lane: mean=$mean supported=$supportedFraction unsupported=${coverageSamples.filter { it.third < 128 }.take(12)}", mean >= 215.0)
        assertTrue("$assetId should retain alpha>=128 along >=95% of its curve: $supportedFraction", supportedFraction >= 0.95)
      } finally {
        coverage.recycle()
      }
    }
  }

  @Test
  fun `B15 lane UV follows the independent mesh cross section and measured source lane`() {
    val cwd = File(".").canonicalFile
    val root = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
    val assetRoot = File(root, "app/src/main/assets")
    val contractDir = File(assetRoot, "stage04_05_waterlight/f2")
    fun json(name: String) = JSONObject(File(contractDir, name).readText())
    val contracts = F2RuntimeContracts.parse(
      mesh = json("F2_MESH_GEOMETRY_CONTRACT.json"),
      material = json("F2_SHADER_MATERIAL_CONTRACT.json"),
      composite = json("F2_LAYER_COMPOSITE_CONTRACT.json"),
      motion = json("F2_MOTION_CURVE_CONTRACT.json"),
    )
    val samples = listOf(
      Triple("B03", "secondary_l.png", 0f),
      Triple("B04", "secondary_l.png", 1f),
    )
    val frameWidth = contracts.referenceFrame.width
    val frameHeight = contracts.referenceFrame.height
    for ((assetId, textureName, edgeX) in samples) {
      val spec = contracts.meshSpecs.single { it.assetId == assetId }
      val normal = Vec2(if (edgeX == 0f) -1f else 1f, 0f)
      val edgeUv = Vec2(edgeX, 0.5f)
      val centerUv = spec.coverageTextureUv(
        edgeUv, normal, 0.5f, 0f, frameWidth, frameHeight,
        contracts.coverageFrameScaleX, contracts.coverageFrameScaleY,
        contracts.coverageTextureWidthPx, contracts.coverageTextureHeightPx,
      )
      val innerUv = spec.coverageTextureUv(
        edgeUv, normal, 0f, 20f, frameWidth, frameHeight,
        contracts.coverageFrameScaleX, contracts.coverageFrameScaleY,
        contracts.coverageTextureWidthPx, contracts.coverageTextureHeightPx,
      )
      val outerUv = spec.coverageTextureUv(
        edgeUv, normal, 1f, 20f, frameWidth, frameHeight,
        contracts.coverageFrameScaleX, contracts.coverageFrameScaleY,
        contracts.coverageTextureWidthPx, contracts.coverageTextureHeightPx,
      )
      assertTrue("$assetId coverage must span its own mesh width", kotlin.math.abs(outerUv.x - innerUv.x) > 0.01f)
      val mask = BitmapFactory.decodeFile(
        File(assetRoot, "stage04_05_waterlight/photo_perimeter/textures/B15_alpha_coverage_$textureName").absolutePath,
      )
      assertNotNull("B15 $textureName must decode", mask)
      mask!!
      try {
        val x = (centerUv.x * mask.width).toInt().coerceIn(0, mask.width - 1)
        val y = (centerUv.y * mask.height).toInt().coerceIn(0, mask.height - 1)
      assertTrue("$assetId lane offset must land on the measured B15 stripe at x=$x", Color.red(mask.getPixel(x, y)) >= 128)
      } finally {
        mask.recycle()
      }
    }
  }
}
