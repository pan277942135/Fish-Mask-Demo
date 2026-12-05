package com.yujian.fishmasklab.integration.orb.task

import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class F2ContributionReadbackTest {
  @Test
  fun convertsBottomUpRgbaIntoTopLeftArgbWithoutLosingAlpha() {
    val rgba = ByteBuffer.allocate(2 * 2 * 4)
    // GLES row zero is the bottom row: blue, then white.
    rgba.put(byteArrayOf(
      0, 0, 100, 40,
      -1, -1, -1, -1,
      -1, 0, 0, 127,
      0, -1, 0, 64,
    ))

    val pixels = rgbaBottomUpToArgbPremultiplied(rgba, 2, 2)

    assertArrayEquals(
      intArrayOf(0x7fff0000, 0x4000ff00, 0x28000064, 0xffffffff.toInt()),
      pixels,
    )
  }

  @Test
  fun rejectsIncompleteReadbackBuffers() {
    try {
      rgbaBottomUpToArgbPremultiplied(ByteBuffer.allocate(3), 1, 1)
      throw AssertionError("Expected incomplete readback to be rejected")
    } catch (expected: IllegalArgumentException) {
      assertEquals("F2_READBACK_BUFFER_TOO_SMALL", expected.message)
    }
  }
}
