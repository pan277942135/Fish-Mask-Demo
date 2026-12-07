package com.yujian.fishmasklab.integration.orb.gl

import android.opengl.GLES30
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean

/** Small GLES 3 shader wrapper used by the migrated Water World renderers. */
class GlShaderProgram(vertexSource: String, fragmentSource: String, label: String) {
  val programId: Int = createLinkedShaderProgram(vertexSource, fragmentSource, label)
  private val uniformLocations = HashMap<String, Int>()
  private val released = AtomicBoolean(false)

  fun use() {
    check(!released.get()) { "Cannot use released GL program $programId" }
    GLES30.glUseProgram(programId)
  }

  /** Exposes the linked-program location for runtime inspection receipts. */
  fun uniformLocation(name: String): Int = location(name)

  fun setInt(name: String, value: Int) = GLES30.glUniform1i(location(name), value)
  fun setFloat(name: String, value: Float) = GLES30.glUniform1f(location(name), value)
  fun setVec2(name: String, x: Float, y: Float) = GLES30.glUniform2f(location(name), x, y)
  fun setVec3(name: String, x: Float, y: Float, z: Float) = GLES30.glUniform3f(location(name), x, y, z)
  fun setVec3(name: String, values: FloatArray) {
    require(values.size >= 3)
    GLES30.glUniform3f(location(name), values[0], values[1], values[2])
  }
  fun setVec4(name: String, x: Float, y: Float, z: Float, w: Float) = GLES30.glUniform4f(location(name), x, y, z, w)
  fun setVec4(name: String, values: FloatArray) {
    require(values.size >= 4)
    GLES30.glUniform4f(location(name), values[0], values[1], values[2], values[3])
  }
  fun setMat3(name: String, values: FloatArray) {
    require(values.size >= 9)
    GLES30.glUniformMatrix3fv(location(name), 1, false, values, 0)
  }
  fun setMat4(name: String, values: FloatArray) {
    require(values.size >= 16)
    GLES30.glUniformMatrix4fv(location(name), 1, false, values, 0)
  }
  fun setFloatArray(name: String, values: FloatArray) =
    GLES30.glUniform1fv(location(name), values.size, values, 0)

  fun release() {
    if (!released.compareAndSet(false, true)) return
    uniformLocations.clear()
    GLES30.glDeleteProgram(programId)
  }

  private fun location(name: String): Int = uniformLocations.getOrPut(name) {
    GLES30.glGetUniformLocation(programId, name)
  }

}

object GlBufferUtils {
  fun toFloatBuffer(values: FloatArray): FloatBuffer =
    java.nio.ByteBuffer.allocateDirect(values.size * 4)
      .order(java.nio.ByteOrder.nativeOrder())
      .asFloatBuffer()
      .apply { put(values); position(0) }

  fun toIntBuffer(values: IntArray): java.nio.IntBuffer =
    java.nio.ByteBuffer.allocateDirect(values.size * 4)
      .order(java.nio.ByteOrder.nativeOrder())
      .asIntBuffer()
      .apply { put(values); position(0) }

  fun toShortBuffer(values: ShortArray): java.nio.ShortBuffer =
    java.nio.ByteBuffer.allocateDirect(values.size * 2)
      .order(java.nio.ByteOrder.nativeOrder())
      .asShortBuffer()
      .apply { put(values); position(0) }
}
