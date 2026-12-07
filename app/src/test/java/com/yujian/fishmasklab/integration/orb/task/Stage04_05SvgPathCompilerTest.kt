package com.yujian.fishmasklab.integration.orb.task

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage04_05SvgPathCompilerTest {
  @Test
  fun `indexed cross-section topology covers the continuous 5 lane surface exactly once`() {
    // P0-1: R1 shipped 5 cross-section vertices per sample but drew them as a triangle strip,
    // which connects sample N lane 4 back to sample N+1 lane 0 and folds the surface. The
    // indexed topology must form only intra-interval quads: every index stays inside one
    // interval, every triangle is wound consistently, and each interior quad edge is shared
    // by exactly two triangles.
    val geometry = Stage04_05SvgPathCompiler.compile(
      """
        <svg width="1000" height="1200" viewBox="0 0 1000 1200">
          <path id="B03" d="M 2 400 C 2 500 12 600 2 700"/>
        </svg>
      """.trimIndent(),
    )
    val spec = F2MeshSpec(
      assetId = "B03", sourcePath = "", sourcePathId = "B03", sourceRevision = "1",
      logicalSide = "LEFT", materialId = "ICE_WATER_BODY", materialLayer = 0,
      coverageTexture = "secondary_l.png", coverageAnchorMode = "LOGICAL_EDGE_ANCHOR",
      coverageLaneOffsetTexturePx = 0f, baseWidthPhotoW = 0.016f, widthVariation = 0.2f,
      widthProfile = listOf(1f, 1f, 1f), endTaper = 0.1f, motionProfileId = "SECONDARY_LEFT",
    )
    val table = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(120f, 220f, 880f, 1820f, 62f)), 384,
    )
    val mesh = PerimeterIndependentMeshBuilder.build(
      geometry, spec, F2ReferenceFrame(22f, 28f, 978f, 1172f, 78f), table, 1000, 2100, 0.5f, 2048, 2L,
    )
    val lanes = PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES
    val samples = mesh.centerlineSamples.size
    assertEquals((samples - 1) * (lanes - 1) * 6, mesh.indexCount)
    assertEquals(mesh.indexCount, mesh.indices.size)

    var intervalCounts = IntArray(samples - 1)
    for (triangle in mesh.indices.toList().chunked(3).map { it.map(Short::toInt) }) {
      assertEquals("triangle must have three distinct indices", 3, triangle.toSet().size)
      // A quad spans one interval, so its triangle references exactly the two adjacent samples
      // and nothing wider. Strip topology would instead reach sample N+4 -> N+5.
      val firstSample = triangle.min() / lanes
      val lastSample = triangle.max() / lanes
      assertEquals("a triangle must span exactly two adjacent centerline samples", 1, lastSample - firstSample)
      intervalCounts[firstSample]++
    }
    assertTrue(intervalCounts.all { it == (lanes - 1) * 2 })

    // Consistent winding: every triangle's signed area in the composed vertex positions keeps
    // one sign, so the surface is not half back-facing.
    val stride = PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX
    fun vertexX(v: Int) = mesh.vertices[v * stride]
    fun vertexY(v: Int) = mesh.vertices[v * stride + 1]
    val areas = mesh.indices.toList().chunked(3).map { triangle ->
      val a = triangle[0].toInt()
      val b = triangle[1].toInt()
      val c = triangle[2].toInt()
      (vertexX(b) - vertexX(a)) * (vertexY(c) - vertexY(a)) -
        (vertexX(c) - vertexX(a)) * (vertexY(b) - vertexY(a))
    }
    val positive = areas.count { it > 0f }
    assertTrue("winding must be consistent across the whole surface (positive=$positive of ${areas.size})",
      positive == areas.size || positive == 0)
    assertTrue("degenerate triangles must not be emitted", areas.all { kotlin.math.abs(it) > 0f })
  }

  @Test
  fun `maps a vertical ribbon normal with live photo width scale`() {
    val geometry = Stage04_05SvgPathCompiler.compile(
      """
        <svg width="1000" height="1200" viewBox="0 0 1000 1200">
          <path id="B03" d="M 2 400 C 2 500 12 600 2 700"/>
        </svg>
      """.trimIndent(),
    )
    val spec = F2MeshSpec(
      assetId = "B03",
      sourcePath = "memory.svg",
      sourcePathId = "B03",
      sourceRevision = "test",
      logicalSide = "LEFT",
      materialId = "ICE_WATER_BODY",
      materialLayer = 0,
      coverageTexture = "secondary_l.png",
      coverageAnchorMode = "LOGICAL_EDGE_ARC",
      coverageLaneOffsetTexturePx = 9.5f,
      baseWidthPhotoW = 0.01f,
      widthVariation = 0f,
      widthProfile = listOf(1f, 1f, 1f),
      endTaper = 0f,
      motionProfileId = "PERIMETER_SECONDARY_LEFT",
    )
    val referenceFrame = F2ReferenceFrame(22f, 28f, 978f, 1172f, 78f)
    val livePhoto = PhotoFrameGeometry(50f, 80f, 650f, 1280f, 34f)
    val liveTable = PerimeterArcLengthTable(PerimeterPathGeometry(livePhoto), 384)
    val mesh = PerimeterIndependentMeshBuilder.build(
      geometry, spec, referenceFrame, liveTable, 700, 1400, 0.5f, 2048, 1L,
    )

    val expectedOutsideOffsetPx = 20f * (livePhoto.widthPx / referenceFrame.width)
    val actualOutsideOffsetPx = livePhoto.leftPx - mesh.centerlineSamples.first().x
    assertEquals(expectedOutsideOffsetPx, actualOutsideOffsetPx, 0.25f)
  }

  @Test
  fun `compiles absolute and relative line cubic smooth quadratic arc and close commands`() {
    val svg = """
      <svg width="100" height="100" viewBox="0 0 100 100">
        <path id="all" d="M 10 10 L 20 10 H 30 V 20 C 31 20 32 21 33 22 S 35 25 36 26 Q 38 28 40 26 T 44 26 A 4 3 20 0 1 50 30 l 5 2 h 3 v 4 c 1 2 2 2 3 0 s 2 -2 3 0 q 2 2 4 0 t 4 0 a 3 2 0 0 0 4 2 z"/>
      </svg>
    """.trimIndent()

    val geometry = Stage04_05SvgPathCompiler.compile(svg)
    val path = geometry.paths.single()
    assertEquals("all", path.pathId)
    assertTrue(path.closed)
    assertEquals(19, path.segments.size)
    assertEquals("0 0 100 100", geometry.viewBox.let { "${it.minX.toInt()} ${it.minY.toInt()} ${it.width.toInt()} ${it.height.toInt()}" })
    assertTrue(path.originalControlPoints.all(Vec2::isFinite))
    assertTrue(geometry.geometryFingerprint.matches(Regex("[0-9a-f]{64}")))
  }

  @Test
  fun `applies nested group and path transforms while preserving source commands`() {
    val svg = """
      <svg width="100" height="100" viewBox="0 0 100 100">
        <g transform="translate(10 5) scale(2)">
          <path id="p" transform="translate(1 2)" d="M 1 1 C 2 1 2 2 3 2"/>
        </g>
      </svg>
    """.trimIndent()
    val path = Stage04_05SvgPathCompiler.compile(svg).paths.single()
    assertEquals("M 1 1 C 2 1 2 2 3 2", path.sourceCommands)
    assertEquals(Vec2(1f, 1f), path.originalControlPoints.first())
    assertEquals(Vec2(14f, 11f), path.segments.first().p0)
    assertEquals(Vec2(18f, 13f), path.segments.first().p3)
  }

  @Test
  fun `adaptive flatten retains endpoints and improves sample count with tighter tolerance`() {
    val cubic = SvgCubicSegment(Vec2(0f, 0f), Vec2(0f, 100f), Vec2(100f, 100f), Vec2(100f, 0f))
    val coarse = Stage04_05SvgPathCompiler.flatten(listOf(cubic), 2f)
    val fine = Stage04_05SvgPathCompiler.flatten(listOf(cubic), 0.25f)
    assertEquals(Vec2(0f, 0f), fine.first())
    assertEquals(Vec2(100f, 0f), fine.last())
    assertTrue(fine.size > coarse.size)
  }

  @Test
  fun `rejects unsupported path commands instead of silently flattening`() {
    val svg = "<svg viewBox=\"0 0 10 10\"><path id=\"bad\" d=\"M0 0 R1 2\"/></svg>"
    try {
      Stage04_05SvgPathCompiler.compile(svg)
      throw AssertionError("unsupported command was accepted")
    } catch (expected: IllegalStateException) {
      assertTrue(expected.message.orEmpty().contains("SVG_PATH_COMMAND_UNSUPPORTED"))
    }
  }

  @Test
  fun `B02 through B10 compile to independent mapped mesh ranges and source edits change vertices`() {
    val workingDirectory = File(".").canonicalFile
    val root = if (File(workingDirectory, "settings.gradle.kts").isFile) workingDirectory else workingDirectory.parentFile
    val assetRoot = File(root, "app/src/main/assets/stage04_05_waterlight")
    val meshContract = File(root, "design/stage04-05-waterlight/f2/F2_MESH_GEOMETRY_CONTRACT.json").readText()
    listOf(
      "F2_MESH_GEOMETRY_CONTRACT.json",
      "F2_SHADER_MATERIAL_CONTRACT.json",
      "F2_LAYER_COMPOSITE_CONTRACT.json",
      "F2_MOTION_CURVE_CONTRACT.json",
    ).forEach { name ->
      assertEquals(name, File(root, "design/stage04-05-waterlight/f2/$name").readText(), File(assetRoot, "f2/$name").readText())
    }
    val pathSection = meshContract.substringAfter("\"paths\": [").substringBefore("\n  ]")
    val pathObjects = Regex("\\{([^{}]*)\\}", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(pathSection)
      .map { match -> match.groupValues[1] }
      .toList()
    fun String.stringField(name: String) = Regex("\"$name\"\\s*:\\s*\"([^\"]*)\"").find(this)?.groupValues?.get(1)
      ?: error("Missing F2 mesh field: $name")
    fun String.numberField(name: String) = Regex("\"$name\"\\s*:\\s*([-+0-9.eE]+)").find(this)?.groupValues?.get(1)?.toFloat()
      ?: error("Missing F2 mesh number: $name")
    fun String.floatListField(name: String) = Regex("\"$name\"\\s*:\\s*\\[([^\\]]*)\\]")
      .find(this)?.groupValues?.get(1)?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)?.map(String::toFloat)
      ?: error("Missing F2 mesh float list: $name")
    val specs = pathObjects.map { body ->
      F2MeshSpec(
        assetId = body.stringField("assetId"),
        sourcePath = body.stringField("sourcePath"),
        sourcePathId = body.stringField("sourcePathId"),
        sourceRevision = body.stringField("sourceRevision"),
        logicalSide = body.stringField("logicalSide"),
        materialId = body.stringField("materialId"),
        materialLayer = body.numberField("materialLayer").toInt(),
        coverageTexture = body.stringField("coverageTexture"),
        coverageAnchorMode = body.stringField("coverageAnchorMode"),
        coverageLaneOffsetTexturePx = body.numberField("coverageLaneOffsetTexturePx"),
        baseWidthPhotoW = body.numberField("baseWidthPhotoW"),
        widthVariation = body.numberField("widthVariation"),
        widthProfile = body.floatListField("widthProfile"),
        endTaper = body.numberField("endTaper"),
        motionProfileId = body.stringField("motionProfileId"),
      )
    }
    assertEquals(9, specs.size)
    assertTrue(meshContract.contains("\"adaptiveErrorTargetPx\": 0.5"))
    assertTrue(meshContract.contains("\"maximumSamplesPerPath\": 2048"))
    val referenceFrame = F2ReferenceFrame(22f, 28f, 978f, 1172f, 78f)
    val table = PerimeterArcLengthTable(PerimeterPathGeometry(PhotoFrameGeometry(120f, 220f, 880f, 1820f, 62f)), 384)
    val meshes = specs.map { spec ->
      val svg = File(assetRoot, spec.sourcePath.removePrefix("stage04_05_waterlight/")).readText()
      val geometry = Stage04_05SvgPathCompiler.compile(svg)
      val mesh = PerimeterIndependentMeshBuilder.build(
        geometry, spec, referenceFrame, table, 1000, 2100, 0.5f, 2048, 2L,
      )
      assertTrue(mesh.vertices.isNotEmpty())
      assertTrue(mesh.vertices.all(Float::isFinite))
      // R1: cross-section meshes carry 5 samples per centerline point with the extended layout.
      assertEquals(22, PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX)
      assertEquals(5, PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES)
      assertEquals(
        mesh.centerlineSamples.size * PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES *
          PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX,
        mesh.vertices.size,
      )
      // First centerline sample: cross-section U walks 0 -> 1 across its 5 vertices.
      val firstSampleCrossU = (0 until PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES).map { cross ->
        mesh.vertices[cross * PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX + 15]
      }
      assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f, 1f), firstSampleCrossU)
      // Logical side progress (stride offset 2) is duplicated onto every cross-section vertex of a
      // sample, while cross-section U (stride offset 3) walks across the 5 vertices.
      val sampleStride = PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX
      val firstSampleProgress = mesh.vertices[2]
      assertTrue(firstSampleProgress in 0f..1f)
      val firstSampleCross = (0 until PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES).map { cross ->
        mesh.vertices[cross * sampleStride + 3]
      }
      assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f, 1f), firstSampleCross)
      val lastSampleBase =
        (mesh.centerlineSamples.size - 1) * PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES *
          PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX
      assertEquals(firstSampleProgress, mesh.vertices[2], 0.0001f)
      // Cross-section continuity: every cross-section vertex of one sample shares the exact same
      // logical progress, so the 5-strip surface can never twist between adjacent lanes.
      for (sampleIndex in mesh.centerlineSamples.indices) {
        val base = sampleIndex * PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES * sampleStride
        val progresses = (0 until PerimeterIndependentMeshBuilder.CROSS_SECTION_SAMPLES).map { cross ->
          mesh.vertices[base + cross * sampleStride + 2]
        }
        assertEquals("sample $sampleIndex cross-section progress must be uniform", 1, progresses.toSet().size)
      }
      assertTrue(mesh.vertices.filterIndexed { index, _ -> index % PerimeterIndependentMeshBuilder.FLOATS_PER_VERTEX in 8..21 }
        .all(Float::isFinite))
      assertTrue(mesh.centerlineSamples.size >= 3)
      mesh
    }
    assertEquals(9, meshes.map { it.sourcePathId }.toSet().size)
    assertEquals(9, meshes.map { it.geometryFingerprint }.toSet().size)
    assertNotEquals(meshes[1].vertices.toList(), meshes[2].vertices.toList())
    assertNotEquals(meshes[6].vertices.toList(), meshes[7].vertices.toList())
    val b03Widths = meshes[specs.indexOfFirst { it.assetId == "B03" }].widthSamplesPx
    assertTrue("B03 must apply its authored non-uniform width knots", b03Widths.maxOrNull()!! / b03Widths.minOrNull()!! > 2f)
    assertTrue(meshes.all { it.widthSamplesPx.all { width -> width.isFinite() && width > 0f } })

    val referenceFrameTable = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(22f, 28f, 978f, 1172f, 78f)), 512,
    )
    fun buildReferenceMesh(id: String): PerimeterIndependentMesh {
      val spec = specs.single { it.assetId == id }
      val geometry = Stage04_05SvgPathCompiler.compile(
        File(assetRoot, spec.sourcePath.removePrefix("stage04_05_waterlight/")).readText(),
      )
      return PerimeterIndependentMeshBuilder.build(
        geometry, spec, referenceFrame, referenceFrameTable, 1000, 1200, 0.5f, 2048, 5L,
      )
    }
    val referenceB02 = buildReferenceMesh("B02")
    for (id in listOf("B03", "B04")) {
      val sideMesh = buildReferenceMesh(id)
      val clearances = sideMesh.centerlineSamples.indices.map { sideIndex ->
        val sidePoint = sideMesh.centerlineSamples[sideIndex]
        val mainIndex = referenceB02.centerlineSamples.indices.minBy { mainIndex ->
          (sidePoint - referenceB02.centerlineSamples[mainIndex]).length()
        }
        val centerlineDistance =
          (sidePoint - referenceB02.centerlineSamples[mainIndex]).length()
        centerlineDistance -
          (sideMesh.widthSamplesPx[sideIndex] + referenceB02.widthSamplesPx[mainIndex]) * 0.5f
      }
      val separatedFraction = clearances.count { it > 0f }.toFloat() / clearances.size
      val visibleGapFraction = clearances.count { it >= 5f }.toFloat() / clearances.size
      val clearanceSamples = clearances.withIndex().joinToString { sample ->
        "${sample.index}:${"%.2f".format(sample.value)}px@${sideMesh.centerlineSamples[sample.index]}"
      }
      val narrowGapSamples = clearances.withIndex().filter { it.value < 5f }.joinToString { sample ->
        "${sample.index}:${"%.2f".format(sample.value)}px@${sideMesh.centerlineSamples[sample.index]}"
      }
      println("F2_SIDE_GAP $id positive=$separatedFraction atLeast5px=$visibleGapFraction samples=${clearances.size} allSamples=[$clearanceSamples]")
      assertTrue("$id independent ribbon must clear the main B02 cross-section on at least 90% of its path; separated=$separatedFraction visibleGap=$visibleGapFraction",
        separatedFraction >= 0.90f)
      assertTrue("$id must retain a 5px transparent gap on at least 80% of its path; separated=$separatedFraction visibleGap=$visibleGapFraction narrowSamples=[$narrowGapSamples]",
        visibleGapFraction >= 0.80f)
    }

    // The reference SVGs use the full 1000x1200 canvas while photoBounds are inset. Mapping
    // directly into photoBounds would pull B05/B06 dozens of pixels into the photo interior.
    val legalLaneOffsetPx = 24f * maxOf(
      table.geometry.widthPx / referenceFrame.width,
      table.geometry.heightPx / referenceFrame.height,
    ) + 0.5f
    for (id in listOf("B05", "B06")) {
      val mesh = meshes[specs.indexOfFirst { it.assetId == id }]
      val signedOffsets = mesh.centerlineSamples.map(table.geometry.photo::signedDistancePx)
      assertTrue("$id must stay in the measured 24-unit perimeter band; maximum signed distance=${signedOffsets.maxOrNull()} limit=$legalLaneOffsetPx",
        signedOffsets.maxOrNull()!! <= legalLaneOffsetPx)
      if (id == "B05") {
        assertTrue("B05 must remain in the measured 24-unit perimeter band; minimum signed distance=${signedOffsets.minOrNull()} limit=$legalLaneOffsetPx",
          signedOffsets.minOrNull()!! >= -legalLaneOffsetPx)
      }
      val relativeY = mesh.centerlineSamples.map { (it.y - table.geometry.photo.topPx) / table.geometry.photo.heightPx }
      when (id) {
        "B05" -> assertTrue("B05 emerald strand must remain local to the bottom-left half", relativeY.minOrNull()!! > 0.47f)
        "B06" -> assertTrue("B06 gold strand must remain local to the bottom-right segment", relativeY.minOrNull()!! > 0.63f)
      }
    }
    for (id in listOf("B07", "B08", "B09", "B10")) {
      val mesh = meshes[specs.indexOfFirst { it.assetId == id }]
      val xs = mesh.centerlineSamples.map { it.x }
      val ys = mesh.centerlineSamples.map { it.y }
      assertTrue("$id remains a two-dimensional corner loop", xs.maxOrNull()!! - xs.minOrNull()!! > 32f &&
        ys.maxOrNull()!! - ys.minOrNull()!! > 32f)
    }

    // The reference-matched layout makes the v1.9 compact-curl bound meaningful in source units.
    val referenceLayout = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(22f, 28f, 978f, 1172f, 78f)), 512,
    )
    for (id in listOf("B07", "B08", "B09", "B10")) {
      val spec = specs.single { it.assetId == id }
      val svgPath = File(assetRoot, spec.sourcePath.removePrefix("stage04_05_waterlight/"))
      val geometry = Stage04_05SvgPathCompiler.compile(svgPath.readText())
      val mesh = PerimeterIndependentMeshBuilder.build(
        geometry, spec, referenceFrame, referenceLayout, 1000, 1200, 0.5f, 2048, 4L,
      )
      val xs = mesh.centerlineSamples.map { it.x }
      val ys = mesh.centerlineSamples.map { it.y }
      assertTrue("$id v1.9 width must fit its corner-local reference ROI", xs.maxOrNull()!! - xs.minOrNull()!! <= 110f)
      assertTrue("$id v1.9 height must fit its corner-local reference ROI", ys.maxOrNull()!! - ys.minOrNull()!! <= 110f)
      assertTrue("$id v1.9 centerline must remain outside the frozen photo", mesh.centerlineSamples.all {
        referenceLayout.geometry.photo.signedDistancePx(it) >= -0.5f
      })
    }

    for (id in listOf("B03", "B04")) {
      val mesh = meshes[specs.indexOfFirst { it.assetId == id }]
      val signedOffsets = mesh.centerlineSamples.map(table.geometry.photo::signedDistancePx)
      assertTrue("$id exterior secondary ribbon must stay outside the photo edge", signedOffsets.minOrNull()!! > 0f)
      val mapping = specs.single { it.assetId == id }.coverageShaderMapping(512f, 640f)
      assertEquals("$id must apply the measured B15 lane offset", 9.5f / 512f,
        mapping.laneOffsetTexturePx / 512f, 0.000001f)
    }
    assertEquals("INDEPENDENT_MESH_CENTERLINE", specs.single { it.assetId == "B05" }.coverageAnchorMode)
    assertEquals("INDEPENDENT_MESH_CENTERLINE", specs.single { it.assetId == "B06" }.coverageAnchorMode)
    assertEquals(0f, specs.single { it.assetId == "B05" }.coverageShaderMapping(512f, 640f).laneOffsetTexturePx, 0.000001f)
    assertEquals(0f, specs.single { it.assetId == "B06" }.coverageShaderMapping(512f, 640f).laneOffsetTexturePx, 0.000001f)

    // Verify the same source contract maps into a second live layout with different size/radius.
    val secondLayout = PerimeterArcLengthTable(
      PerimeterPathGeometry(PhotoFrameGeometry(50f, 80f, 650f, 1280f, 34f)), 256,
    )
    val secondB03 = PerimeterIndependentMeshBuilder.build(
      Stage04_05SvgPathCompiler.compile(File(assetRoot, specs[1].sourcePath.removePrefix("stage04_05_waterlight/")).readText()),
      specs[1], referenceFrame, secondLayout, 700, 1400, 0.5f, 2048, 3L,
    )
    assertNotEquals(meshes[1].centerlineSamples.first(), secondB03.centerlineSamples.first())

    val spec = specs.first { it.assetId == "B03" }
    val path = File(assetRoot, spec.sourcePath.removePrefix("stage04_05_waterlight/"))
    val original = path.readText()
    val firstMove = Regex("""M\s+(-?\d+(?:\.\d+)?)\s+(-?\d+(?:\.\d+)?)""").find(original)
      ?: error("B03 source SVG is missing its initial move command")
    val changed = original.replaceFirst(
      firstMove.value,
      "M ${firstMove.groupValues[1].toFloat() + 0.2f} ${firstMove.groupValues[2]}",
    )
    assertNotEquals(original, changed)
    val originalMesh = PerimeterIndependentMeshBuilder.build(
      Stage04_05SvgPathCompiler.compile(original), spec, referenceFrame, table,
      1000, 2100, 0.5f, 2048, 2L,
    )
    val changedMesh = PerimeterIndependentMeshBuilder.build(
      Stage04_05SvgPathCompiler.compile(changed), spec, referenceFrame, table,
      1000, 2100, 0.5f, 2048, 2L,
    )
    assertFalse(originalMesh.vertices.contentEquals(changedMesh.vertices))
  }
}
