package com.yujian.fishmasklab.integration.orb.task

import java.nio.ByteBuffer

/** Converts GLES RGBA readback rows into Android's top-left ARGB pixel order. */
internal fun rgbaBottomUpToArgbPremultiplied(rgba: ByteBuffer, width: Int, height: Int): IntArray {
  require(width > 0 && height > 0) { "F2_READBACK_SIZE_INVALID" }
  val requiredBytes = width.toLong() * height.toLong() * 4L
  require(requiredBytes <= Int.MAX_VALUE && rgba.capacity() >= requiredBytes) { "F2_READBACK_BUFFER_TOO_SMALL" }
  val pixels = IntArray(width * height)
  for (y in 0 until height) {
    val sourceRow = height - 1 - y
    for (x in 0 until width) {
      val source = (sourceRow * width + x) * 4
      val red = rgba.get(source).toInt() and 0xff
      val green = rgba.get(source + 1).toInt() and 0xff
      val blue = rgba.get(source + 2).toInt() and 0xff
      val alpha = rgba.get(source + 3).toInt() and 0xff
      pixels[y * width + x] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
    }
  }
  return pixels
}
