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
    assertEquals("B02_main_perimeter_ribbon_v1_6.svg", contracts.meshSpecs.single { it.assetId == "B02" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.6", contracts.meshSpecs.single { it.assetId == "B02" }.sourceRevision)
    assertEquals("B03_secondary_ribbon_left_v1_6.svg", contracts.meshSpecs.single { it.assetId == "B03" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.6", contracts.meshSpecs.single { it.assetId == "B03" }.sourceRevision)
    assertEquals("B04_secondary_ribbon_right_v1_6.svg", contracts.meshSpecs.single { it.assetId == "B04" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.6", contracts.meshSpecs.single { it.assetId == "B04" }.sourceRevision)
    val leftCoverage = contracts.meshSpecs.single { it.assetId == "B03" }.coverageShaderMapping(contracts.coverageTextureWidthPx)
    val rightCoverage = contracts.meshSpecs.single { it.assetId == "B04" }.coverageShaderMapping(contracts.coverageTextureWidthPx)
    assertEquals(-1f, leftCoverage.photoEdgeAnchor, 0f)
    assertEquals(1f, rightCoverage.photoEdgeAnchor, 0f)
    assertEquals(9.5f / 512f, leftCoverage.uvOffset.x, 0.000001f)
    assertEquals(-9.5f / 512f, rightCoverage.uvOffset.x, 0.000001f)
    assertEquals(0f, contracts.meshSpecs.single { it.assetId == "B02" }
      .coverageShaderMapping(contracts.coverageTextureWidthPx).photoEdgeAnchor, 0f)
    assertEquals(512f, contracts.coverageTextureWidthPx, 0f)
    assertEquals("B08_corner_loop_top_right_v1_5.svg", contracts.meshSpecs.single { it.assetId == "B08" }.sourcePath.substringAfterLast('/'))
    assertEquals("B06_gold_perimeter_lane_v1_2.svg", contracts.meshSpecs.single { it.assetId == "B06" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.2", contracts.meshSpecs.single { it.assetId == "B06" }.sourceRevision)
    assertEquals("EVENT_ACTIVATED_MESH", contracts.meshSpecs.single { it.assetId == "B10" }.coverageTexture)
    assertEquals(0.034f, contracts.meshSpecs.single { it.assetId == "B02" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.028f, contracts.meshSpecs.single { it.assetId == "B03" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.028f, contracts.meshSpecs.single { it.assetId == "B04" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.005f, contracts.meshSpecs.single { it.assetId == "B06" }.baseWidthPhotoW, 0.000001f)
    assertEquals(listOf("B01", "B16", "B03", "B04", "B02", "B05", "B06", "B07", "B08", "B09", "B10", "B11", "B12", "B13", "B14", "B15", "B17"),
      contracts.compositeOrder)
    assertEquals(350L, contracts.motion.contactMs)
    assertEquals(45L, contracts.motion.rightSidePhaseOffsetMs)
    assertEquals("INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV", contracts.textureCoordinateSpaces["B13"])
    assertEquals("INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV", contracts.textureCoordinateSpaces["B14"])
    assertEquals("LIVE_PHOTO_FRAME_TO_AUTHORED_MASK_CENTERLINE_UV", contracts.textureCoordinateSpaces["B15"])
    assertEquals(0.857421875f, contracts.coverageFrameScaleX, 0.000001f)
    assertEquals(0.8859375f, contracts.coverageFrameScaleY, 0.000001f)
    assertEquals("LIVE_PERIMETER_ARC_NORMALIZED", contracts.textureCoordinateSpaces["B17"])
    assertEquals(0.78f, contracts.opticalProfile.edgeCenterAbsU, 0.000001f)
    assertEquals(0.12f, contracts.opticalProfile.flowUvTravelPerSecond, 0.000001f)
    assertEquals(1.8f, contracts.opticalProfile.vertexOscillationScale, 0.000001f)
    assertEquals(1.9f, contracts.opticalProfile.normalMapRefractionGain, 0.000001f)
    assertEquals(0.55f, contracts.opticalProfile.edgeHighlightAlphaGain, 0.000001f)
    assertEquals(0.50f, contracts.opticalProfile.edgeSpecularEmissionGain, 0.000001f)
    assertEquals(7.2f, contracts.opticalProfile.edgeFresnelGain, 0.000001f)
    val ice = contracts.materials.getValue("ICE_WATER_BODY")
    assertEquals(listOf(0.94f, 0.99f, 1.0f), ice.displayAlbedoSrgb)
    assertEquals(0.14f, ice.sourceTextureMix, 0.000001f)
    assertEquals(0.34f, ice.baseAlpha, 0.000001f)
    assertEquals(0.35f, ice.alphaMax, 0.000001f)
    assertEquals(listOf(0.35f, 0.82f, 0.93f), contracts.materials.getValue("SECONDARY_ICE_WATER").displayAlbedoSrgb)
    assertEquals(0.30f, contracts.materials.getValue("SECONDARY_ICE_WATER").baseAlpha, 0.000001f)
    assertEquals(0.22f, contracts.materials.getValue("EMERALD_FILAMENT").baseAlpha, 0.000001f)
    assertEquals(0.22f, contracts.materials.getValue("GOLD_FILAMENT").baseAlpha, 0.000001f)
    assertEquals(10, PerimeterWaterLightMaterial.Tab2V22.dropletCountPerSide)
    assertEquals(9, contracts.meshSpecs.single { it.assetId == "B03" }.widthProfile.size)
    assertNotEquals(
      contracts.meshSpecs.single { it.assetId == "B03" }.widthProfile,
      contracts.meshSpecs.single { it.assetId == "B04" }.widthProfile,
    )
    val perimeterShader = TaskWaterLightShaders.PERIMETER_RIBBON_FRAG
    assertTrue(perimeterShader.contains("float androidY = uFboSize.y - gl_FragCoord.y"))
    assertTrue(perimeterShader.contains("vec2 f2CoveragePhotoUv = livePhotoFrameUvUnclamped()"))
    assertTrue(perimeterShader.contains("if (uF2CoveragePhotoEdgeAnchor < -0.5) f2CoveragePhotoUv.x = 0.0"))
    assertTrue(perimeterShader.contains("else if (uF2CoveragePhotoEdgeAnchor > 0.5) f2CoveragePhotoUv.x = 1.0"))
    assertTrue(perimeterShader.contains("(f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale"))
    assertTrue(perimeterShader.contains("+ uF2CoverageUvOffset"))
    assertTrue(perimeterShader.contains("texture(uLayerCoverageTex, f2CoverageUv).r"))
    assertTrue(perimeterShader.contains("float bodyCoverage = isCornerLoop ? clamp(uF2EventActivation, 0.0, 1.0) : coverage;"))
    assertTrue(perimeterShader.contains("float coverage = clamp(texture(uLayerCoverageTex, f2CoverageUv).r, 0.0, 1.0) * uF2CoverageEnabled"))
    assertTrue(perimeterShader.contains("uF2DisplayAlbedoSrgb"))
    assertTrue(perimeterShader.contains("clamp(uF2SourceTextureMix, 0.0, 1.0)"))
    assertTrue(perimeterShader.contains("uF2EdgeFresnelGain"))
    assertTrue(perimeterShader.contains("outRgb += vec3(1.0) * f2OpticalHighlight * uF2EdgeSpecularEmissionGain"))
    assertTrue(perimeterShader.contains("float opticalHighlightAlpha = f2PassEnabled(3)"))
    assertTrue(perimeterShader.contains("texture(uStageNormalTex, animatedUv)"))
    assertTrue(perimeterShader.contains("tangentDirection * stageNormal.x + outwardDirection * stageNormal.y"))
    assertTrue(perimeterShader.contains("uF2NormalRefractionGain"))
    assertTrue(perimeterShader.contains("uF2FlowPulseRadiansPerSecond"))
    assertTrue(perimeterShader.contains("uF2FlowUvTravelPerSecond"))
    assertTrue(perimeterShader.contains("float crestRate = uUseF2Material == 1 ? uF2FlowCrestRadiansPerSecond : 2.1;"))
    val legacyMaterialBranch = perimeterShader.substringAfter("} else if (uUseV2Material == 1) {")
      .substringBefore("} else if (uLayerKind == 0) {")
    assertFalse(legacyMaterialBranch.contains("f2OpticalHighlight"))
    val ldrOutput = perimeterShader.substringAfter("vec3 outRgb = col * uHdrScale;")
    assertTrue(ldrOutput.contains("outRgb = mix(outRgb, vec3(1.0), f2OpticalHighlight);"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2AmbientDisplacementPhotoW"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("uF2FlowOscillationScale"))
    assertTrue(perimeterShader.contains("outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));"))
    assertTrue(TaskWaterLightShaders.PERIMETER_RIBBON_VERT.contains("vCurveU = aArcU.w"))
    assertTrue(contracts.motion.isValid())
    assertTrue(contracts.opticalProfile.isValid())
    assertFalse(contracts.materials.getValue("ICE_WATER_BODY").baseAlpha <= 0f)
  }

  @Test
  fun `B06 v1_2 centerline follows the authored B15 gold coverage lane`() {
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
    val spec = contracts.meshSpecs.single { it.assetId == "B06" }
    val svg = File(assetRoot, spec.sourcePath).readText()
    val geometry = Stage04_05SvgPathCompiler.compile(svg)
    val frame = contracts.referenceFrame
    val table = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(frame.minX, frame.minY, frame.maxX, frame.maxY, frame.cornerRadius)),
      512,
    )
    val mesh = PerimeterIndependentMeshBuilder.build(
      geometry, spec, frame, table, 1000, 1200,
      contracts.adaptiveErrorTargetPx, contracts.maximumSamplesPerPath, 1L,
    )
    val coverage = BitmapFactory.decodeFile(
      File(assetRoot, "stage04_05_waterlight/photo_perimeter/textures/B15_alpha_coverage_gold_l.png").absolutePath,
    )
    assertNotNull("B15 gold alpha mask must decode", coverage)
    coverage!!
    try {
      val alpha = mesh.centerlineSamples.map { point ->
        val photoU = (point.x - frame.minX) / frame.width
        val photoV = (point.y - frame.minY) / frame.height
        val u = 0.5f + (photoU - 0.5f) * contracts.coverageFrameScaleX
        val v = 0.5f + (photoV - 0.5f) * contracts.coverageFrameScaleY
        val x = (u * coverage.width).toInt().coerceIn(0, coverage.width - 1)
        val y = (v * coverage.height).toInt().coerceIn(0, coverage.height - 1)
        Color.red(coverage.getPixel(x, y))
      }
      val mean = alpha.average()
      val supportedFraction = alpha.count { it >= 128 }.toDouble() / alpha.size
      assertTrue("B06 should stay within its authored gold lane: mean=$mean supported=$supportedFraction", mean >= 215.0)
      assertTrue("B06 should retain alpha>=128 along >=95% of its curve: $supportedFraction", supportedFraction >= 0.95)
    } finally {
      coverage.recycle()
    }
  }
}
