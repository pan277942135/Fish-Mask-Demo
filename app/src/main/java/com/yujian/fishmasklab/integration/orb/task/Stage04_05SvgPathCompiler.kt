package com.yujian.fishmasklab.integration.orb.task

import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

internal data class SvgViewBox(val minX: Float, val minY: Float, val width: Float, val height: Float)

internal data class SvgCubicSegment(
  val p0: Vec2,
  val p1: Vec2,
  val p2: Vec2,
  val p3: Vec2,
)

internal data class CompiledSvgPath(
  val pathId: String,
  val sourceCommands: String,
  val sourceTransform: String,
  val sourceSegments: List<SvgCubicSegment>,
  val segments: List<SvgCubicSegment>,
  val closed: Boolean,
  val strokeWidth: Float,
  val strokeColor: String?,
  val opacity: Float,
) {
  val originalControlPoints: List<Vec2> = buildList {
    sourceSegments.forEachIndexed { index, segment ->
      if (index == 0) add(segment.p0)
      add(segment.p1)
      add(segment.p2)
      add(segment.p3)
    }
  }
}

internal data class CompiledSvgAsset(
  val viewBox: SvgViewBox,
  val paths: List<CompiledSvgPath>,
  val geometryFingerprint: String,
)

/** Parses the actual SVG command stream once when the existing Stage04–05 GL assets load. */
internal object Stage04_05SvgPathCompiler {
  private val tagRegex = Regex("<(/?)([A-Za-z][A-Za-z0-9:_.-]*)([^>]*)>")
  private val attrRegex = Regex("([A-Za-z_:][A-Za-z0-9:_.-]*)\\s*=\\s*([\"'])(.*?)\\2", setOf(RegexOption.DOT_MATCHES_ALL))
  private val tokenRegex = Regex("[A-Za-z]|[-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?")

  fun compile(svg: String): CompiledSvgAsset {
    require(svg.contains("<svg")) { "SVG_ROOT_MISSING" }
    val rootTag = tagRegex.find(svg)?.takeIf { it.groupValues[2].substringAfter(':') == "svg" }
      ?: error("SVG_ROOT_MISSING")
    val rootAttrs = attributes(rootTag.groupValues[3])
    val viewBoxValues = rootAttrs["viewBox"]?.let(::numberList)
    val viewBox = when {
      viewBoxValues != null && viewBoxValues.size == 4 && viewBoxValues[2] > 0f && viewBoxValues[3] > 0f ->
        SvgViewBox(viewBoxValues[0], viewBoxValues[1], viewBoxValues[2], viewBoxValues[3])
      else -> {
        val width = rootAttrs["width"]?.trimEnd('p', 'x')?.toFloatOrNull() ?: error("SVG_VIEWBOX_MISSING")
        val height = rootAttrs["height"]?.trimEnd('p', 'x')?.toFloatOrNull() ?: error("SVG_VIEWBOX_MISSING")
        check(width > 0f && height > 0f) { "SVG_VIEWBOX_INVALID" }
        SvgViewBox(0f, 0f, width, height)
      }
    }

    val transforms = mutableListOf<Affine>()
    var currentTransform = Affine.Identity
    val paths = ArrayList<CompiledSvgPath>()
    for (match in tagRegex.findAll(svg)) {
      val closing = match.groupValues[1] == "/"
      val name = match.groupValues[2].substringAfter(':')
      val rawAttributes = match.groupValues[3]
      val selfClosing = rawAttributes.trimEnd().endsWith("/")
      if (closing) {
        if (name == "g") currentTransform = transforms.removeLastOrNull() ?: Affine.Identity
        continue
      }
      val attrs = attributes(rawAttributes)
      when (name) {
        "g" -> {
          transforms += currentTransform
          currentTransform = currentTransform * parseTransform(attrs["transform"].orEmpty())
          if (selfClosing) currentTransform = transforms.removeLastOrNull() ?: Affine.Identity
        }
        "path" -> {
          val d = attrs["d"] ?: error("SVG_PATH_DATA_MISSING")
          val pathTransformText = attrs["transform"].orEmpty()
          val transform = currentTransform * parseTransform(pathTransformText)
          val parsed = parsePathData(d)
          val transformed = parsed.first.map { segment ->
            SvgCubicSegment(
              transform.map(segment.p0), transform.map(segment.p1),
              transform.map(segment.p2), transform.map(segment.p3),
            )
          }
          paths += CompiledSvgPath(
            pathId = attrs["id"] ?: error("SVG_PATH_ID_MISSING"),
            sourceCommands = d,
            sourceTransform = pathTransformText,
          sourceSegments = parsed.first,
            segments = transformed,
            closed = parsed.second,
            strokeWidth = attrs["stroke-width"]?.toFloatOrNull() ?: 1f,
            strokeColor = attrs["stroke"],
            opacity = attrs["opacity"]?.toFloatOrNull() ?: 1f,
          )
        }
      }
    }
    check(paths.isNotEmpty()) { "SVG_PATH_MISSING" }
    check(paths.all { it.segments.isNotEmpty() && it.originalControlPoints.all(Vec2::isFinite) }) {
      "SVG_PATH_GEOMETRY_INVALID"
    }
    return CompiledSvgAsset(viewBox, paths, sha256(svg.toByteArray(Charsets.UTF_8)))
  }

  /** Adaptive cubic flattening; the tolerance is measured in the destination coordinate space. */
  fun flatten(segments: List<SvgCubicSegment>, maxErrorPx: Float): List<Vec2> {
    require(maxErrorPx.isFinite() && maxErrorPx > 0f) { "SVG_FLATTEN_TOLERANCE_INVALID" }
    if (segments.isEmpty()) return emptyList()
    val out = ArrayList<Vec2>()
    out += segments.first().p0
    segments.forEach { flattenCubic(it, maxErrorPx, 0, out) }
    return out.distinctAdjacent()
  }

  private fun flattenCubic(segment: SvgCubicSegment, tolerance: Float, depth: Int, out: MutableList<Vec2>) {
    val chord = segment.p3 - segment.p0
    val chordLength = chord.length()
    val d1 = if (chordLength <= 1e-6f) (segment.p1 - segment.p0).length() else abs(cross(chord, segment.p1 - segment.p0)) / chordLength
    val d2 = if (chordLength <= 1e-6f) (segment.p2 - segment.p0).length() else abs(cross(chord, segment.p2 - segment.p0)) / chordLength
    if (depth >= 14 || max(d1, d2) <= tolerance) {
      out += segment.p3
      return
    }
    val p01 = Vec2.lerp(segment.p0, segment.p1, 0.5f)
    val p12 = Vec2.lerp(segment.p1, segment.p2, 0.5f)
    val p23 = Vec2.lerp(segment.p2, segment.p3, 0.5f)
    val p012 = Vec2.lerp(p01, p12, 0.5f)
    val p123 = Vec2.lerp(p12, p23, 0.5f)
    val middle = Vec2.lerp(p012, p123, 0.5f)
    flattenCubic(SvgCubicSegment(segment.p0, p01, p012, middle), tolerance, depth + 1, out)
    flattenCubic(SvgCubicSegment(middle, p123, p23, segment.p3), tolerance, depth + 1, out)
  }

  private fun parsePathData(d: String): Pair<List<SvgCubicSegment>, Boolean> {
    val tokens = tokenRegex.findAll(d).map { it.value }.toList()
    require(tokens.isNotEmpty()) { "SVG_PATH_COMMANDS_EMPTY" }
    var index = 0
    var command: Char? = null
    var current = Vec2(0f, 0f)
    var subpathStart = current
    var previousCommand: Char? = null
    var previousCubicControl: Vec2? = null
    var previousQuadControl: Vec2? = null
    var hasMove = false
    var closed = false
    val segments = ArrayList<SvgCubicSegment>()

    fun isCommand(value: String) = value.length == 1 && value[0].isLetter()
    fun number(): Float {
      check(index < tokens.size && !isCommand(tokens[index])) { "SVG_PATH_PARAMETER_MISSING" }
      return tokens[index++].toFloatOrNull() ?: error("SVG_PATH_PARAMETER_INVALID")
    }
    fun point(relative: Boolean): Vec2 {
      val x = number(); val y = number()
      return if (relative) Vec2(current.x + x, current.y + y) else Vec2(x, y)
    }
    fun lineTo(end: Vec2) {
      val delta = end - current
      segments += SvgCubicSegment(current, current + delta * (1f / 3f), current + delta * (2f / 3f), end)
      current = end
    }

    while (index < tokens.size) {
      if (isCommand(tokens[index])) command = tokens[index++][0]
      val rawCommand = command ?: error("SVG_PATH_COMMAND_EXPECTED")
      val upper = rawCommand.uppercaseChar()
      val relative = rawCommand.isLowerCase()
      if (upper == 'Z') {
        if ((current - subpathStart).length() > 1e-5f) lineTo(subpathStart)
        current = subpathStart
        closed = true
        previousCommand = rawCommand
        previousCubicControl = null
        previousQuadControl = null
        command = null
        continue
      }
      val before = index
      var firstMovePair = true
      do {
        when (upper) {
          'M' -> {
            val destination = point(relative)
            if (!hasMove || firstMovePair) {
              current = destination
              subpathStart = destination
              hasMove = true
            } else lineTo(destination)
            firstMovePair = false
            previousCubicControl = null; previousQuadControl = null
          }
          'L' -> lineTo(point(relative))
          'H' -> {
            val x = number(); lineTo(Vec2(if (relative) current.x + x else x, current.y))
          }
          'V' -> {
            val y = number(); lineTo(Vec2(current.x, if (relative) current.y + y else y))
          }
          'C' -> {
            val p0 = current
            val p1 = point(relative); val p2 = point(relative); val p3 = point(relative)
            segments += SvgCubicSegment(p0, p1, p2, p3)
            current = p3; previousCubicControl = p2; previousQuadControl = null
          }
          'S' -> {
            val p0 = current
            val p1 = if (previousCommand?.uppercaseChar() in setOf('C', 'S')) {
              reflect(previousCubicControl ?: current, current)
            } else current
            val p2 = point(relative); val p3 = point(relative)
            segments += SvgCubicSegment(p0, p1, p2, p3)
            current = p3; previousCubicControl = p2; previousQuadControl = null
          }
          'Q' -> {
            val p0 = current; val q = point(relative); val p3 = point(relative)
            segments += quadraticToCubic(p0, q, p3)
            current = p3; previousQuadControl = q; previousCubicControl = null
          }
          'T' -> {
            val p0 = current
            val q = if (previousCommand?.uppercaseChar() in setOf('Q', 'T')) reflect(previousQuadControl ?: current, current) else current
            val p3 = point(relative)
            segments += quadraticToCubic(p0, q, p3)
            current = p3; previousQuadControl = q; previousCubicControl = null
          }
          'A' -> {
            val rx = number(); val ry = number(); val rotation = number()
            val large = number() != 0f; val sweep = number() != 0f
            val p3 = point(relative)
            segments += arcToCubics(current, rx, ry, rotation, large, sweep, p3)
            current = p3; previousCubicControl = null; previousQuadControl = null
          }
          else -> error("SVG_PATH_COMMAND_UNSUPPORTED:$rawCommand")
        }
        previousCommand = if (upper == 'M' && !firstMovePair) if (relative) 'l' else 'L' else rawCommand
        if (upper == 'M' && !firstMovePair) command = if (relative) 'l' else 'L'
      } while (index < tokens.size && !isCommand(tokens[index]))
      if (index == before) error("SVG_PATH_COMMAND_HAS_NO_PARAMETERS:$rawCommand")
    }
    check(hasMove) { "SVG_PATH_MOVE_MISSING" }
    return segments to closed
  }

  private fun quadraticToCubic(p0: Vec2, q: Vec2, p3: Vec2) = SvgCubicSegment(
    p0,
    p0 + (q - p0) * (2f / 3f),
    p3 + (q - p3) * (2f / 3f),
    p3,
  )

  private fun reflect(control: Vec2, around: Vec2) = around * 2f - control

  private fun arcToCubics(start: Vec2, rxInput: Float, ryInput: Float, rotationDeg: Float, large: Boolean, sweep: Boolean, end: Vec2): List<SvgCubicSegment> {
    var rx = abs(rxInput); var ry = abs(ryInput)
    if (rx <= 1e-6f || ry <= 1e-6f || (start - end).length() <= 1e-6f) {
      val delta = end - start
      return listOf(SvgCubicSegment(start, start + delta * (1f / 3f), start + delta * (2f / 3f), end))
    }
    val phi = Math.toRadians(rotationDeg.toDouble())
    val cphi = cos(phi).toFloat(); val sphi = sin(phi).toFloat()
    val dx2 = (start.x - end.x) * 0.5f; val dy2 = (start.y - end.y) * 0.5f
    val xp = cphi * dx2 + sphi * dy2
    val yp = -sphi * dx2 + cphi * dy2
    val lambda = xp * xp / (rx * rx) + yp * yp / (ry * ry)
    if (lambda > 1f) { val scale = sqrt(lambda); rx *= scale; ry *= scale }
    val rx2 = rx * rx; val ry2 = ry * ry; val xp2 = xp * xp; val yp2 = yp * yp
    val denom = rx2 * yp2 + ry2 * xp2
    val sign = if (large == sweep) -1f else 1f
    val factor = if (denom <= 1e-8f) 0f else sign * sqrt(max(0f, (rx2 * ry2 - rx2 * yp2 - ry2 * xp2) / denom))
    val cxp = factor * (rx * yp / ry)
    val cyp = factor * (-ry * xp / rx)
    val cx = cphi * cxp - sphi * cyp + (start.x + end.x) * 0.5f
    val cy = sphi * cxp + cphi * cyp + (start.y + end.y) * 0.5f
    fun angle(ux: Float, uy: Float, vx: Float, vy: Float) = atan2((ux * vy - uy * vx).toDouble(), (ux * vx + uy * vy).toDouble())
    val ux = (xp - cxp) / rx; val uy = (yp - cyp) / ry
    val vx = (-xp - cxp) / rx; val vy = (-yp - cyp) / ry
    var theta = atan2(uy.toDouble(), ux.toDouble())
    var delta = angle(ux, uy, vx, vy)
    if (!sweep && delta > 0.0) delta -= 2.0 * PI
    if (sweep && delta < 0.0) delta += 2.0 * PI
    val count = kotlin.math.ceil(abs(delta) / (PI / 2.0)).toInt().coerceAtLeast(1)
    val step = delta / count
    fun eval(a: Double): Vec2 {
      val ex = rx * cos(a).toFloat(); val ey = ry * sin(a).toFloat()
      return Vec2(cx + cphi * ex - sphi * ey, cy + sphi * ex + cphi * ey)
    }
    val result = ArrayList<SvgCubicSegment>(count)
    var p0 = start
    repeat(count) { i ->
      val a0 = theta
      val a1 = theta + step
      val alpha = (4.0 / 3.0 * kotlin.math.tan((a1 - a0) / 4.0)).toFloat()
      val tangent0 = Vec2(-rx * sin(a0).toFloat(), ry * cos(a0).toFloat())
      val tangent1 = Vec2(-rx * sin(a1).toFloat(), ry * cos(a1).toFloat())
      val p3 = if (i == count - 1) end else eval(a1)
      result += SvgCubicSegment(p0, eval(a0) + tangent0 * alpha, p3 - tangent1 * alpha, p3)
      p0 = p3; theta = a1
    }
    return result
  }

  private fun parseTransform(text: String): Affine {
    var result = Affine.Identity
    val regex = Regex("([A-Za-z]+)\\s*\\(([^)]*)\\)")
    var consumed = 0
    for (match in regex.findAll(text)) {
      if (text.substring(consumed, match.range.first).any { !it.isWhitespace() && it != ',' }) error("SVG_TRANSFORM_INVALID")
      val values = numberList(match.groupValues[2])
      val next = when (match.groupValues[1]) {
        "matrix" -> { check(values.size == 6); Affine(values[0], values[1], values[2], values[3], values[4], values[5]) }
        "translate" -> { check(values.size in 1..2); Affine(1f, 0f, 0f, 1f, values[0], values.getOrElse(1) { 0f }) }
        "scale" -> { check(values.size in 1..2); Affine(values[0], 0f, 0f, values.getOrElse(1) { values[0] }, 0f, 0f) }
        "rotate" -> {
          check(values.size == 1 || values.size == 3)
          val a = Math.toRadians(values[0].toDouble()); val c = cos(a).toFloat(); val s = sin(a).toFloat()
          val rotation = Affine(c, s, -s, c, 0f, 0f)
          if (values.size == 1) rotation else Affine.translation(values[1], values[2]) * rotation * Affine.translation(-values[1], -values[2])
        }
        "skewX" -> { check(values.size == 1); Affine(1f, 0f, kotlin.math.tan(Math.toRadians(values[0].toDouble())).toFloat(), 1f, 0f, 0f) }
        "skewY" -> { check(values.size == 1); Affine(1f, kotlin.math.tan(Math.toRadians(values[0].toDouble())).toFloat(), 0f, 1f, 0f, 0f) }
        else -> error("SVG_TRANSFORM_UNSUPPORTED:${match.groupValues[1]}")
      }
      result *= next
      consumed = match.range.last + 1
    }
    if (text.substring(consumed).any { !it.isWhitespace() && it != ',' }) error("SVG_TRANSFORM_UNSUPPORTED")
    return result
  }

  private data class Affine(val a: Float, val b: Float, val c: Float, val d: Float, val e: Float, val f: Float) {
    fun map(p: Vec2) = Vec2(a * p.x + c * p.y + e, b * p.x + d * p.y + f)
    operator fun times(o: Affine) = Affine(
      a * o.a + c * o.b, b * o.a + d * o.b,
      a * o.c + c * o.d, b * o.c + d * o.d,
      a * o.e + c * o.f + e, b * o.e + d * o.f + f,
    )
    companion object {
      val Identity = Affine(1f, 0f, 0f, 1f, 0f, 0f)
      fun translation(x: Float, y: Float) = Affine(1f, 0f, 0f, 1f, x, y)
    }
  }

  private fun attributes(text: String): Map<String, String> = attrRegex.findAll(text).associate { it.groupValues[1] to it.groupValues[3] }

  private fun numberList(text: String): List<Float> = Regex("[-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?")
    .findAll(text).map { it.value.toFloat() }.toList()

  private fun cross(a: Vec2, b: Vec2): Float = a.x * b.y - a.y * b.x

  private fun List<Vec2>.distinctAdjacent(): List<Vec2> {
    if (size < 2) return this
    val result = ArrayList<Vec2>(size)
    for (point in this) if (result.isEmpty() || (result.last() - point).length() > 1e-4f) result += point
    return result
  }

  private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }
}
