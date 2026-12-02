package com.yujian.fishmasklab.integration.orb.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchRenderer

class ShaderSourceContractTest {
  private val validVertex = "#version 300 es\nvoid main() { gl_Position = vec4(0.0); }"
  private val validFragment = "#version 300 es\nprecision mediump float; out vec4 color; void main() { color=vec4(1.0); }"

  @Test
  fun `fish branch raw string normalizes BOM whitespace and line endings before compilation`() {
    ShaderSourceAuditRegistry.clearForTests()
    val original = "\uFEFF\r\n      #version 300 es\r\n      layout(location=0) in vec2 aPosition;\r\n      void main() { gl_Position = vec4(aPosition, 0.0, 1.0); }\r\n    "

    val effective = ShaderSourceContract.prepare(original, "FishEnergyBranch", ShaderStage.VERTEX, "FishEnergyBranchRenderer.kt")

    assertEquals('#', effective.first())
    assertEquals("#version 300 es", effective.substringBefore('\n'))
    assertFalse(effective.startsWith('\uFEFF'))
    assertFalse(effective.startsWith('\n'))
    assertFalse(effective.contains('\r'))
    assertTrue(effective.contains("layout(location=0) in vec2 aPosition;"))
    val audit = ShaderSourceAuditRegistry.snapshot().single()
    assertEquals("FishEnergyBranchRenderer.kt", audit.sourceFile)
    assertEquals("FishEnergyBranch", audit.programLabel)
    assertEquals("VERTEX", audit.shaderStage)
    assertEquals("#version 300 es", audit.versionDirective)
    assertTrue(audit.normalizationApplied)
    assertEquals("PASS", audit.validationResult)
    assertTrue(audit.effectiveSourceSha256!!.matches(Regex("[0-9a-f]{64}")))
  }

  @Test
  fun `valid vertex and fragment shader source remain unchanged`() {
    assertEquals(validVertex, ShaderSourceContract.prepare(validVertex, "test", ShaderStage.VERTEX, "Test.kt"))
    assertEquals(validFragment, ShaderSourceContract.prepare(validFragment, "test", ShaderStage.FRAGMENT, "Test.kt"))
  }

  @Test
  fun `production fish branch vertex and fragment inputs satisfy compiler contract`() {
    val vertex = ShaderSourceContract.prepare(
      FishEnergyBranchRenderer.VERTEX_SHADER,
      "FishEnergyBranch",
      ShaderStage.VERTEX,
      "FishEnergyBranchRenderer.kt",
    )
    val fragment = ShaderSourceContract.prepare(
      FishEnergyBranchRenderer.FRAGMENT_SHADER,
      "FishEnergyBranch",
      ShaderStage.FRAGMENT,
      "FishEnergyBranchRenderer.kt",
    )
    assertEquals("#version 300 es", vertex.substringBefore('\n'))
    assertEquals("#version 300 es", fragment.substringBefore('\n'))
    assertTrue(ShaderSourceAuditRegistry.snapshot().takeLast(2).all { it.validationResult == "PASS" })
  }

  @Test
  fun `contract rejects empty missing duplicate and displaced version declarations`() {
    assertRejected("\n \t", "source is empty")
    assertRejected("void main() {}", "first non-whitespace character")
    assertRejected("#version 300 es\n#version 300 es\nvoid main() {}", "exactly one version")
    assertRejected("#define X 1\n#version 300 es\nvoid main() {}", "first non-whitespace character")
    assertRejected("#version 310 es\nvoid main() {}", "first line must be")
  }

  @Test
  fun `source audit records a validation failure without inventing effective source`() {
    ShaderSourceAuditRegistry.clearForTests()
    val failure = runCatching {
      ShaderSourceContract.prepare("// comment\n#version 300 es\nvoid main() {}", "BrokenModule", ShaderStage.FRAGMENT, "Broken.kt")
    }.exceptionOrNull()

    assertTrue(failure is ShaderSourceContractException)
    val record = ShaderSourceAuditRegistry.snapshot().single()
    assertEquals("Broken.kt", record.sourceFile)
    assertTrue(record.validationResult.startsWith("FAIL:"))
    assertEquals(null, record.effectiveSourceSha256)
  }

  private fun assertRejected(source: String, expectedReason: String) {
    val failure = runCatching {
      ShaderSourceContract.prepare(source, "ContractTest", ShaderStage.VERTEX, "ContractTest.kt")
    }.exceptionOrNull()
    assertTrue("expected contract exception, got $failure", failure is ShaderSourceContractException)
    assertTrue(failure!!.message.orEmpty().contains("ContractTest VERTEX"))
    assertTrue(failure.message.orEmpty().contains(expectedReason))
  }
}
