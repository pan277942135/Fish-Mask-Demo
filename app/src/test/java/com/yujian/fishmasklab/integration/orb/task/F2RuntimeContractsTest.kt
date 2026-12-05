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
    assertEquals("B06_perimeter_lane_candidate_v1.svg", contracts.meshSpecs.single { it.assetId == "B06" }.sourcePath.substringAfterLast('/'))
    assertEquals(listOf("B01", "B16", "B03", "B04", "B02", "B05", "B06", "B07", "B08", "B09", "B10", "B11", "B12", "B13", "B14", "B15", "B17"),
      contracts.compositeOrder)
    assertEquals(350L, contracts.motion.contactMs)
    assertEquals(45L, contracts.motion.rightSidePhaseOffsetMs)
    assertEquals("LIVE_PHOTO_FRAME_NORMALIZED_REFERENCE_ESTIMATE", contracts.textureCoordinateSpaces["B13"])
    assertEquals("LIVE_PHOTO_FRAME_NORMALIZED_REFERENCE_ESTIMATE", contracts.textureCoordinateSpaces["B14"])
    assertEquals("LIVE_PHOTO_FRAME_NORMALIZED_REFERENCE_ESTIMATE", contracts.textureCoordinateSpaces["B15"])
    assertEquals("LIVE_PERIMETER_ARC_NORMALIZED", contracts.textureCoordinateSpaces["B17"])
    val perimeterShader = TaskWaterLightShaders.PERIMETER_RIBBON_FRAG
    assertTrue(perimeterShader.contains("float androidY = uFboSize.y - gl_FragCoord.y"))
    assertTrue(perimeterShader.contains("uF2CoverageUvPhotoSpace == 1 ? photoUv : ribbonUv"))
    assertTrue(contracts.motion.isValid())
    assertFalse(contracts.materials.getValue("ICE_WATER_BODY").baseAlpha <= 0f)
  }
}
