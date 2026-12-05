package com.yujian.fishmasklab.integration.orb.task

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    assertEquals("B06_gold_perimeter_lane_v1_1.svg", contracts.meshSpecs.single { it.assetId == "B06" }.sourcePath.substringAfterLast('/'))
    assertEquals("F2.1-reference-derived-v1.1", contracts.meshSpecs.single { it.assetId == "B06" }.sourceRevision)
    assertEquals("EVENT_ACTIVATED_MESH", contracts.meshSpecs.single { it.assetId == "B10" }.coverageTexture)
    assertEquals(0.028f, contracts.meshSpecs.single { it.assetId == "B02" }.baseWidthPhotoW, 0.000001f)
    assertEquals(0.014f, contracts.meshSpecs.single { it.assetId == "B03" }.baseWidthPhotoW, 0.000001f)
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
    assertEquals(0.76f, contracts.opticalProfile.edgeCenterAbsU, 0.000001f)
    assertEquals(0.08f, contracts.opticalProfile.flowUvTravelPerSecond, 0.000001f)
    assertEquals(1.45f, contracts.opticalProfile.vertexOscillationScale, 0.000001f)
    val ice = contracts.materials.getValue("ICE_WATER_BODY")
    assertEquals(listOf(0.94f, 0.99f, 1.0f), ice.displayAlbedoSrgb)
    assertEquals(0.14f, ice.sourceTextureMix, 0.000001f)
    val perimeterShader = TaskWaterLightShaders.PERIMETER_RIBBON_FRAG
    assertTrue(perimeterShader.contains("float androidY = uFboSize.y - gl_FragCoord.y"))
    assertTrue(perimeterShader.contains("vec2 f2CoveragePhotoUv = livePhotoFrameUvUnclamped()"))
    assertTrue(perimeterShader.contains("(f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale"))
    assertTrue(perimeterShader.contains("texture(uLayerCoverageTex, f2CoverageUv).r"))
    assertTrue(perimeterShader.contains("float bodyCoverage = isCornerLoop ? clamp(uF2EventActivation, 0.0, 1.0) : coverage;"))
    assertTrue(perimeterShader.contains("float coverage = clamp(texture(uLayerCoverageTex, f2CoverageUv).r, 0.0, 1.0) * uF2CoverageEnabled"))
    assertTrue(perimeterShader.contains("uF2DisplayAlbedoSrgb"))
    assertTrue(perimeterShader.contains("clamp(uF2SourceTextureMix, 0.0, 1.0)"))
    assertTrue(perimeterShader.contains("uF2EdgeFresnelGain"))
    assertTrue(perimeterShader.contains("float opticalHighlightAlpha = f2PassEnabled(3)"))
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
}
