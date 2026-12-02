package com.yujian.fishmasklab.integration.orb.gl

import android.opengl.GLES30
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import org.json.JSONArray
import org.json.JSONObject

internal const val GL_CONTEXT_LOST_ERROR = 0x0507

enum class ShaderStage(val wireName: String) {
  VERTEX("VERTEX"),
  FRAGMENT("FRAGMENT"),
}

class ShaderSourceContractException(
  val module: String,
  val stage: ShaderStage,
  val reason: String,
) : IllegalArgumentException("$module ${stage.wireName} shader source rejected: $reason")

data class ShaderSourceAuditRecord(
  val sourceFile: String,
  val programLabel: String,
  val shaderStage: String,
  val sourceSha256: String,
  val effectiveSourceSha256: String?,
  val versionDirective: String?,
  val normalizationApplied: Boolean,
  val validationResult: String,
) {
  fun toJson(): JSONObject = JSONObject().apply {
    put("sourceFile", sourceFile)
    put("programLabel", programLabel)
    put("shaderStage", shaderStage)
    put("sourceSha256", sourceSha256)
    put("effectiveSourceSha256", effectiveSourceSha256 ?: JSONObject.NULL)
    put("versionDirective", versionDirective ?: JSONObject.NULL)
    put("normalizationApplied", normalizationApplied)
    put("validationResult", validationResult)
  }
}

/** Normalizes only encoding and leading whitespace, then enforces the GLES 3.0 source contract. */
object ShaderSourceContract {
  private val versionDirectivePattern = Regex("^#version[ \\t]+300[ \\t]+es(?:[ \\t]*(?://.*)?)?$")
  private val versionTokenPattern = Regex("^\\s*#\\s*version\\b")

  fun prepare(
    source: String,
    label: String,
    stage: ShaderStage,
    sourceFile: String = inferSourceFile(),
  ): String {
    val normalizedNewlines = source.replace("\r\n", "\n").replace('\r', '\n')
    val prefixLength = normalizedNewlines.indexOfFirst { !it.isWhitespace() && it != '\uFEFF' }
    val effective = if (prefixLength < 0) "" else normalizedNewlines.substring(prefixLength)
    val versionLine = effective.substringBefore('\n')
    val versionCount = effective.lineSequence().count { versionTokenPattern.containsMatchIn(it) }
    val reason = when {
      effective.isBlank() -> "source is empty"
      !effective.startsWith("#version") -> "first non-whitespace character is not '#version'"
      !versionDirectivePattern.matches(versionLine) -> "first line must be '#version 300 es'"
      versionCount != 1 -> "expected exactly one version directive, found $versionCount"
      else -> null
    }
    if (reason != null) {
      val audit = ShaderSourceAuditRecord(
          sourceFile = sourceFile,
          programLabel = label,
          shaderStage = stage.wireName,
          sourceSha256 = sha256(source),
          effectiveSourceSha256 = null,
          versionDirective = versionLine.takeIf { it.startsWith("#version") },
          normalizationApplied = effective != source,
          validationResult = "FAIL: $reason",
      )
      ShaderSourceAuditRegistry.record(audit)
      persistShaderSourceAudit(audit)
      throw ShaderSourceContractException(label, stage, reason)
    }
    val audit = ShaderSourceAuditRecord(
        sourceFile = sourceFile,
        programLabel = label,
        shaderStage = stage.wireName,
        sourceSha256 = sha256(source),
        effectiveSourceSha256 = sha256(effective),
        versionDirective = versionLine,
        normalizationApplied = effective != source,
        validationResult = "PASS",
    )
    ShaderSourceAuditRegistry.record(audit)
    persistShaderSourceAudit(audit)
    return effective
  }

  private fun inferSourceFile(): String = Thread.currentThread().stackTrace
    .firstOrNull { frame ->
      frame.fileName != null &&
        frame.className.contains(".integration.") &&
        !frame.className.endsWith("ShaderSourceContract") &&
        !frame.className.endsWith("GlShaderProgram") &&
        !frame.className.endsWith("WaterWorldProgram")
    }
    ?.fileName
    ?: "unknown"

  private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }
}

object ShaderSourceAuditRegistry {
  private const val MAX_RECORDS = 512
  private val records = CopyOnWriteArrayList<ShaderSourceAuditRecord>()

  internal fun record(record: ShaderSourceAuditRecord) {
    records += record
    while (records.size > MAX_RECORDS) records.removeAt(0)
  }

  fun snapshot(): List<ShaderSourceAuditRecord> = records.toList()

  fun toJson(): JSONObject = JSONObject().apply {
    put("status", if (records.isEmpty()) "NOT_CAPTURED" else "CAPTURED_EFFECTIVE_COMPILE_INPUTS")
    put("recordCount", records.size)
    put("records", JSONArray().apply { records.forEach { put(it.toJson()) } })
  }

  internal fun clearForTests() = records.clear()
}

private fun persistShaderSourceAudit(record: ShaderSourceAuditRecord) {
  try {
    RuntimeBreadcrumbStore.record(
      event = "SHADER_SOURCE_AUDIT",
      status = record.validationResult,
      module = record.programLabel,
      errorCode = record.validationResult.takeIf { it.startsWith("FAIL:") }?.substringAfter(':')?.trim(),
      metrics = mapOf(
        "sourceFile" to record.sourceFile,
        "programLabel" to record.programLabel,
        "shaderStage" to record.shaderStage,
        "sourceSha256" to record.sourceSha256,
        "effectiveSourceSha256" to record.effectiveSourceSha256,
        "versionDirective" to record.versionDirective,
        "normalizationApplied" to record.normalizationApplied,
        "validationResult" to record.validationResult,
      ),
    )
  } catch (_: Exception) {
    // Diagnostic persistence is best-effort and must not turn valid GLSL into a render failure.
  }
}

internal interface ShaderProgramBackend {
  fun createShader(stage: ShaderStage): Int
  fun shaderSource(shader: Int, source: String)
  fun compileShader(shader: Int): Boolean
  fun shaderInfoLog(shader: Int): String
  fun deleteShader(shader: Int)
  fun createProgram(): Int
  fun attachShader(program: Int, shader: Int)
  fun linkProgram(program: Int): Boolean
  fun programInfoLog(program: Int): String
  fun deleteProgram(program: Int)
}

class ShaderProgramInitializationException(
  val programLabel: String,
  val failedStage: String,
  detail: String,
  cause: Throwable? = null,
) : IllegalStateException("$programLabel initialization failed at $failedStage: $detail", cause)

internal class GlContextLostException(val module: String, val error: Int = 0x0507) :
  IllegalStateException("$module reported GL_CONTEXT_LOST (0x${error.toString(16)})")

/** Builds and links a program transactionally; failed candidates never escape to renderers. */
internal fun createLinkedShaderProgram(
  vertexSource: String,
  fragmentSource: String,
  programLabel: String,
  backend: ShaderProgramBackend = GlesShaderProgramBackend,
): Int {
  RuntimeBreadcrumbStore.record(
    event = "SHADER_PROGRAM_INIT_START",
    status = "START",
    module = programLabel,
    metrics = mapOf("shaderStageCount" to 2),
  )
  val vertex: String
  val fragment: String
  try {
    vertex = ShaderSourceContract.prepare(vertexSource, programLabel, ShaderStage.VERTEX)
    fragment = ShaderSourceContract.prepare(fragmentSource, programLabel, ShaderStage.FRAGMENT)
  } catch (failure: ShaderSourceContractException) {
    RuntimeBreadcrumbStore.record(
      event = "SHADER_SOURCE_VALIDATION_FAILED",
      status = "FAILED",
      module = programLabel,
      errorCode = "SHADER_SOURCE_CONTRACT",
      metrics = mapOf("detail" to failure.reason, "shaderStage" to failure.stage.wireName),
    )
    throw failure
  }
  var phase = "VERTEX_CREATE"
  var vertexShader = 0
  var fragmentShader = 0
  var program = 0
  var committed = false
  var primaryFailure: Throwable? = null

  try {
    vertexShader = compileShader(
      backend,
      ShaderStage.VERTEX,
      vertex,
      programLabel,
      onCreated = { vertexShader = it },
      setPhase = { phase = it },
    )
    fragmentShader = compileShader(
      backend,
      ShaderStage.FRAGMENT,
      fragment,
      programLabel,
      onCreated = { fragmentShader = it },
      setPhase = { phase = it },
    )
    phase = "PROGRAM_CREATE"
    program = backend.createProgram()
    if (program == 0) throw ShaderProgramInitializationException(programLabel, phase, "glCreateProgram returned 0")
    phase = "PROGRAM_ATTACH"
    backend.attachShader(program, vertexShader)
    backend.attachShader(program, fragmentShader)
    phase = "PROGRAM_LINK"
    RuntimeBreadcrumbStore.record(
      event = "SHADER_LINK_START",
      status = "START",
      module = programLabel,
      metrics = glRuntimeIdentity(backend),
    )
    if (!backend.linkProgram(program)) {
      val log = backend.programInfoLog(program)
      RuntimeBreadcrumbStore.record(
        event = "SHADER_LINK_FAILED",
        status = "FAILED",
        module = programLabel,
        errorCode = "PROGRAM_LINK_FAILED",
        metrics = glRuntimeIdentity(backend) + ("infoLog" to log),
      )
      throw ShaderProgramInitializationException(programLabel, phase, log)
    }
    committed = true
    RuntimeBreadcrumbStore.record(
      event = "SHADER_PROGRAM_INIT_READY",
      status = "READY",
      module = programLabel,
      metrics = glRuntimeIdentity(backend),
    )
    return program
  } catch (failure: GlContextLostException) {
    primaryFailure = failure
    RuntimeBreadcrumbStore.record(
      event = "SHADER_PROGRAM_CONTEXT_LOST",
      status = "CONTEXT_LOST",
      module = programLabel,
      errorCode = "0x${failure.error.toString(16)}",
      metrics = mapOf("failedStage" to failure.module),
      durable = true,
    )
    throw failure
  } catch (failure: Exception) {
    primaryFailure = failure
    RuntimeBreadcrumbStore.record(
      event = if (phase.endsWith("_COMPILE")) "SHADER_COMPILE_FAILED" else "SHADER_PROGRAM_INIT_FAILED",
      status = "FAILED",
      module = programLabel,
      errorCode = phase,
      metrics = glRuntimeIdentity(backend) + mapOf(
        "exceptionType" to failure.javaClass.name,
        "detail" to (failure.message ?: failure.javaClass.simpleName),
      ),
    )
    if (failure is ShaderProgramInitializationException) throw failure
    throw ShaderProgramInitializationException(programLabel, phase, failure.message ?: failure.javaClass.simpleName, failure)
  } finally {
    val cleanupFailures = ArrayList<Exception>(3)
    val contextLost = primaryFailure is GlContextLostException
    if (contextLost) {
      RuntimeBreadcrumbStore.record(
        event = "SHADER_RESOURCE_ROLLBACK_SKIPPED_CONTEXT_LOST",
        status = "CONTEXT_LOST",
        module = programLabel,
        errorCode = "0x${primaryFailure.error.toString(16)}",
        metrics = mapOf("failedStage" to phase),
        durable = true,
      )
    }
    if (!contextLost && vertexShader != 0) try {
      backend.deleteShader(vertexShader)
    } catch (failure: Exception) {
      cleanupFailures += failure
    }
    if (!contextLost && fragmentShader != 0) try {
      backend.deleteShader(fragmentShader)
    } catch (failure: Exception) {
      cleanupFailures += failure
    }
    if (!contextLost && (!committed || cleanupFailures.isNotEmpty()) && program != 0) try {
      backend.deleteProgram(program)
    } catch (failure: Exception) {
      cleanupFailures += failure
    }
    cleanupFailures.forEach { failure -> primaryFailure?.addSuppressed(failure) }
    if (!committed && !contextLost) {
      RuntimeBreadcrumbStore.record(
        event = if (cleanupFailures.isEmpty()) "SHADER_RESOURCE_ROLLBACK_COMPLETE" else "SHADER_RESOURCE_ROLLBACK_FAILED",
        status = if (cleanupFailures.isEmpty()) "SUCCESS" else "FAILED",
        module = programLabel,
        errorCode = cleanupFailures.firstOrNull()?.javaClass?.simpleName,
        metrics = mapOf(
          "failedStage" to phase,
          "vertexShaderCandidate" to vertexShader,
          "fragmentShaderCandidate" to fragmentShader,
          "programCandidate" to program,
          "cleanupFailures" to cleanupFailures.map { "${it.javaClass.simpleName}: ${it.message.orEmpty()}" },
        ),
        durable = cleanupFailures.isNotEmpty() || primaryFailure != null,
      )
    }
    if (primaryFailure == null && cleanupFailures.isNotEmpty()) {
      throw ShaderProgramInitializationException(programLabel, "RESOURCE_CLEANUP", cleanupFailures.joinToString { it.message.orEmpty() }, cleanupFailures.first())
    }
  }
}

private fun compileShader(
  backend: ShaderProgramBackend,
  stage: ShaderStage,
  source: String,
  label: String,
  onCreated: (Int) -> Unit,
  setPhase: (String) -> Unit,
): Int {
  setPhase("${stage.wireName}_CREATE")
  val shader = backend.createShader(stage)
  if (shader == 0) throw ShaderProgramInitializationException(label, "${stage.wireName}_CREATE", "glCreateShader returned 0")
  onCreated(shader)
  setPhase("${stage.wireName}_SOURCE")
  val firstLine = source.substringBefore('\n')
  RuntimeBreadcrumbStore.record(
    event = "SHADER_COMPILE_START",
    status = "START",
    module = label,
    metrics = glRuntimeIdentity(backend) + mapOf(
      "shaderStage" to stage.wireName,
      "effectiveSourceSha256" to source.sha256Hex(),
      "versionDirective" to firstLine,
      "firstCharacterCode" to source.firstOrNull()?.code,
    ),
  )
  backend.shaderSource(shader, source)
  setPhase("${stage.wireName}_COMPILE")
  if (!backend.compileShader(shader)) {
    val log = backend.shaderInfoLog(shader)
    RuntimeBreadcrumbStore.record(
      event = "SHADER_COMPILE_FAILED",
      status = "FAILED",
      module = label,
      errorCode = "${stage.wireName}_COMPILE_FAILED",
      metrics = glRuntimeIdentity(backend) + mapOf(
        "shaderStage" to stage.wireName,
        "effectiveSourceSha256" to source.sha256Hex(),
        "versionDirective" to firstLine,
        "infoLog" to log,
      ),
    )
    throw ShaderProgramInitializationException(label, "${stage.wireName}_COMPILE", log)
  }
  RuntimeBreadcrumbStore.record(
    event = "SHADER_COMPILE_SUCCESS",
    status = "SUCCESS",
    module = label,
    metrics = mapOf("shaderStage" to stage.wireName, "effectiveSourceSha256" to source.sha256Hex()),
  )
  return shader
}

private fun glRuntimeIdentity(backend: ShaderProgramBackend): Map<String, Any?> {
  if (backend !== GlesShaderProgramBackend) return mapOf("gpuIdentity" to "FAKE_BACKEND_TEST_ONLY")
  fun query(name: Int): String = try {
    GLES30.glGetString(name).orEmpty()
  } catch (failure: Exception) {
    "QUERY_FAILED:${failure.javaClass.simpleName}"
  }
  return mapOf(
    "gpuVendor" to query(GLES30.GL_VENDOR),
    "gpuRenderer" to query(GLES30.GL_RENDERER),
    "glesVersion" to query(GLES30.GL_VERSION),
  )
}

private fun String.sha256Hex(): String = MessageDigest.getInstance("SHA-256")
  .digest(toByteArray(Charsets.UTF_8))
  .joinToString("") { "%02x".format(it) }

private object GlesShaderProgramBackend : ShaderProgramBackend {
  override fun createShader(stage: ShaderStage): Int {
    val shader = GLES30.glCreateShader(
      if (stage == ShaderStage.VERTEX) GLES30.GL_VERTEX_SHADER else GLES30.GL_FRAGMENT_SHADER,
    )
    throwIfContextLost("${stage.wireName}_CREATE")
    return shader
  }

  override fun shaderSource(shader: Int, source: String) = GLES30.glShaderSource(shader, source)
  override fun compileShader(shader: Int): Boolean {
    GLES30.glCompileShader(shader)
    throwIfContextLost("SHADER_COMPILE")
    val status = IntArray(1)
    GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
    return status[0] == GLES30.GL_TRUE
  }
  override fun shaderInfoLog(shader: Int): String = GLES30.glGetShaderInfoLog(shader)
  override fun deleteShader(shader: Int) = GLES30.glDeleteShader(shader)
  override fun createProgram(): Int = GLES30.glCreateProgram().also { throwIfContextLost("PROGRAM_CREATE") }
  override fun attachShader(program: Int, shader: Int) = GLES30.glAttachShader(program, shader)
  override fun linkProgram(program: Int): Boolean {
    GLES30.glLinkProgram(program)
    throwIfContextLost("PROGRAM_LINK")
    val status = IntArray(1)
    GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
    return status[0] == GLES30.GL_TRUE
  }
  override fun programInfoLog(program: Int): String = GLES30.glGetProgramInfoLog(program)
  override fun deleteProgram(program: Int) = GLES30.glDeleteProgram(program)

  private fun throwIfContextLost(stage: String) {
    val error = GLES30.glGetError()
    if (error == 0x0507) throw GlContextLostException(stage, error)
  }
}
