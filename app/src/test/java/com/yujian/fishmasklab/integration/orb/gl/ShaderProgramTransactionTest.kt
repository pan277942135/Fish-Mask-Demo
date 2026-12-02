package com.yujian.fishmasklab.integration.orb.gl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShaderProgramTransactionTest {
  private enum class Failure { NONE, VERTEX_COMPILE, FRAGMENT_COMPILE, PROGRAM_CREATE, LINK, CONTEXT_LOST }

  @Test
  fun `vertex compile failure releases created shader`() {
    val backend = FakeShaderBackend(Failure.VERTEX_COMPILE)
    val failure = buildFailure(backend)
    assertTrue(failure.message.orEmpty().contains("VERTEX_COMPILE"))
    assertEquals(listOf(1), backend.deletedShaders)
    assertTrue(backend.deletedPrograms.isEmpty())
  }

  @Test
  fun `fragment compile failure releases both shader candidates`() {
    val backend = FakeShaderBackend(Failure.FRAGMENT_COMPILE)
    val failure = buildFailure(backend)
    assertTrue(failure.message.orEmpty().contains("FRAGMENT_COMPILE"))
    assertEquals(listOf(1, 2), backend.deletedShaders)
    assertTrue(backend.deletedPrograms.isEmpty())
  }

  @Test
  fun `program creation failure releases both compiled shaders`() {
    val backend = FakeShaderBackend(Failure.PROGRAM_CREATE)
    val failure = buildFailure(backend)
    assertTrue(failure.message.orEmpty().contains("PROGRAM_CREATE"))
    assertEquals(listOf(1, 2), backend.deletedShaders)
    assertTrue(backend.deletedPrograms.isEmpty())
  }

  @Test
  fun `link failure releases both shaders and uncommitted program`() {
    val backend = FakeShaderBackend(Failure.LINK)
    val failure = buildFailure(backend)
    assertTrue(failure.message.orEmpty().contains("PROGRAM_LINK"))
    assertEquals(listOf(1, 2), backend.deletedShaders)
    assertEquals(listOf(3), backend.deletedPrograms)
  }

  @Test
  fun `context lost skips deletion of names owned by the lost context`() {
    val backend = FakeShaderBackend(Failure.CONTEXT_LOST)
    val failure = runCatching {
      createLinkedShaderProgram(validVertex, validFragment, "TransactionTest", backend)
    }.exceptionOrNull()

    assertTrue(failure is GlContextLostException)
    assertTrue(backend.deletedShaders.isEmpty())
    assertTrue(backend.deletedPrograms.isEmpty())
  }

  @Test
  fun `successful transaction releases shader handles and publishes linked program`() {
    val backend = FakeShaderBackend(Failure.NONE)
    val program = createLinkedShaderProgram(validVertex, validFragment, "TransactionTest", backend)
    assertEquals(3, program)
    assertEquals(listOf(1, 2), backend.deletedShaders)
    assertTrue(backend.deletedPrograms.isEmpty())
  }

  private fun buildFailure(backend: FakeShaderBackend): ShaderProgramInitializationException {
    val failure = runCatching {
      createLinkedShaderProgram(validVertex, validFragment, "TransactionTest", backend)
    }.exceptionOrNull()
    assertTrue("expected transaction failure, got $failure", failure is ShaderProgramInitializationException)
    return failure as ShaderProgramInitializationException
  }

  private val validVertex = "#version 300 es\nvoid main() { gl_Position=vec4(0.0); }"
  private val validFragment = "#version 300 es\nprecision mediump float; out vec4 color; void main() { color=vec4(1.0); }"

  private class FakeShaderBackend(private val failure: Failure) : ShaderProgramBackend {
    private var nextId = 1
    val deletedShaders = mutableListOf<Int>()
    val deletedPrograms = mutableListOf<Int>()
    private val stagesByShader = mutableMapOf<Int, ShaderStage>()

    override fun createShader(stage: ShaderStage): Int = nextId++.also { stagesByShader[it] = stage }
    override fun shaderSource(shader: Int, source: String) = Unit
    override fun compileShader(shader: Int): Boolean {
      if (failure == Failure.CONTEXT_LOST) throw GlContextLostException("FakeCompile")
      return when {
      failure == Failure.VERTEX_COMPILE && stagesByShader[shader] == ShaderStage.VERTEX -> false
      failure == Failure.FRAGMENT_COMPILE && stagesByShader[shader] == ShaderStage.FRAGMENT -> false
      else -> true
      }
    }
    override fun shaderInfoLog(shader: Int): String = "fake ${stagesByShader[shader]} compile failure"
    override fun deleteShader(shader: Int) { deletedShaders += shader }
    override fun createProgram(): Int = if (failure == Failure.PROGRAM_CREATE) 0 else nextId++
    override fun attachShader(program: Int, shader: Int) = Unit
    override fun linkProgram(program: Int): Boolean = failure != Failure.LINK
    override fun programInfoLog(program: Int): String = "fake link failure"
    override fun deleteProgram(program: Int) { deletedPrograms += program }
  }
}
