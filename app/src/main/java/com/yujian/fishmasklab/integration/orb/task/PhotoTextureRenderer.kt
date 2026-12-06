package com.yujian.fishmasklab.integration.orb.task

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import com.yujian.fishmasklab.integration.orb.geometry.OrbGeometryBuilder
import com.yujian.fishmasklab.integration.orb.gl.GlBufferUtils
import com.yujian.fishmasklab.integration.orb.gl.GlMesh
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.GlContextLostException
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore

/**
 * Renders the fused scene background and the current ViewModel-owned EXIF-normalized photo.
 * It never decodes URIs/assets and never recycles caller-owned Bitmap memory.
 */
class PhotoTextureRenderer {

  private var bgProgram: GlShaderProgram? = null
  private var photoProgram: GlShaderProgram? = null
  private var fullscreenQuad: GlMesh? = null

  private var photoVao: Int = 0
  private var photoVbo: Int = 0
  private var photoTextureId: Int = 0
  private var photoLoaded: Boolean = false
  private var uploadedPhotoGenerationId: Long = 0L
  private var photoSourceWidthPx: Int = 0
  private var photoSourceHeightPx: Int = 0

  private var cachedPhotoFrame: PhotoFrameGeometry? = null
  private var cachedSurfaceW: Int = -1
  private var cachedSurfaceH: Int = -1
  private val photoQuadPadPx: Float = 16f

  val isPhotoTextureLoaded: Boolean get() = photoLoaded
  val loadedPhotoTextureId: Int get() = photoTextureId
  fun isPhotoTextureLoadedFor(photoGenerationId: Long): Boolean =
    photoLoaded && uploadedPhotoGenerationId == photoGenerationId
  val sourceWidthPx: Int get() = photoSourceWidthPx
  val sourceHeightPx: Int get() = photoSourceHeightPx

  fun init() {
    release()
    bgProgram = GlShaderProgram(
      TaskWaterLightShaders.TASK_BG_VERT,
      TaskWaterLightShaders.TASK_BG_FRAG,
      "TaskBackground",
    )
    photoProgram = GlShaderProgram(
      TaskWaterLightShaders.PHOTO_QUAD_VERT,
      TaskWaterLightShaders.PHOTO_QUAD_FRAG,
      "TaskFishingPhoto",
    )
    fullscreenQuad = OrbGeometryBuilder.createFullscreenQuad()

    val vaoArr = IntArray(1)
    val vboArr = IntArray(1)
    GLES30.glGenVertexArrays(1, vaoArr, 0)
    GLES30.glGenBuffers(1, vboArr, 0)
    photoVao = vaoArr[0]
    photoVbo = vboArr[0]
  }

  /** Uploads the existing ViewModel Bitmap on the GL thread; request lease closes on every path. */
  fun upload(request: PhotoTextureUploadRequest): PhotoTextureUploadReceipt {
    val startedNs = System.nanoTime()
    val bitmap = request.lease.bitmap
    var candidateTexture = 0
    var failure: String? = null
    var contextLost = false
    try {
      require(request.lease.photoGenerationId == request.photoGenerationId) { "Bitmap lease generation mismatch" }
      require(!bitmap.isRecycled && bitmap.width == request.originalWidth && bitmap.height == request.originalHeight) {
        "Leased Bitmap is recycled or has unexpected dimensions"
      }
      val staleErrors = collectGlErrors()
      if (GL_CONTEXT_LOST in staleErrors) throw GlContextLostException("PhotoTextureUpload", GL_CONTEXT_LOST)
      check(staleErrors.isEmpty()) {
        "Pre-existing GL errors before photo upload: ${staleErrors.joinToString { "0x${it.toString(16)}" }}"
      }
      val maxTextureSize = IntArray(1)
      GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE, maxTextureSize, 0)
      check(maxTextureSize[0] > 0 && bitmap.width <= maxTextureSize[0] && bitmap.height <= maxTextureSize[0]) {
        "Photo texture ${bitmap.width}x${bitmap.height} exceeds GL_MAX_TEXTURE_SIZE=${maxTextureSize[0]}"
      }
      RuntimeBreadcrumbStore.record(
        event = "PHOTO_TEXTURE_UPLOAD_START",
        status = "STARTED",
        module = "PhotoTextureRenderer",
        photoGenerationId = request.photoGenerationId,
        metrics = mapOf(
          "width" to bitmap.width,
          "height" to bitmap.height,
          "estimatedRgbaMipBytes" to (bitmap.width.toLong() * bitmap.height.toLong() * 4L * 4L / 3L),
          "maxTextureSize" to maxTextureSize[0],
        ),
      )
      val textureIds = IntArray(1)
      GLES30.glGenTextures(1, textureIds, 0)
      candidateTexture = textureIds[0]
      check(candidateTexture != 0) { "glGenTextures returned 0" }
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, candidateTexture)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
      GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
      GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
      val error = GLES30.glGetError()
      if (error == GL_CONTEXT_LOST) throw GlContextLostException("PhotoTextureUpload", error)
      check(error == GLES30.GL_NO_ERROR) { "GL photo upload failed with 0x${error.toString(16)}" }

      val oldTexture = photoTextureId
      photoTextureId = candidateTexture
      candidateTexture = 0
      photoSourceWidthPx = bitmap.width
      photoSourceHeightPx = bitmap.height
      uploadedPhotoGenerationId = request.photoGenerationId
      photoLoaded = true
      if (oldTexture != 0) GLES30.glDeleteTextures(1, intArrayOf(oldTexture), 0)
      RuntimeBreadcrumbStore.record(
        event = "PHOTO_TEXTURE_UPLOAD_END",
        status = "SUCCESS",
        module = "PhotoTextureRenderer",
        photoGenerationId = request.photoGenerationId,
        metrics = mapOf("width" to bitmap.width, "height" to bitmap.height),
      )
    } catch (uploadFailure: Exception) {
      contextLost = uploadFailure is GlContextLostException
      failure = uploadFailure.message ?: uploadFailure.javaClass.simpleName
      RuntimeBreadcrumbStore.record(
        event = "PHOTO_TEXTURE_UPLOAD_FAILED",
        status = "FAILED",
        module = "PhotoTextureRenderer",
        errorCode = uploadFailure.javaClass.simpleName,
        photoGenerationId = request.photoGenerationId,
        metrics = mapOf("reason" to failure),
      )
    } finally {
      try {
        if (!contextLost) {
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
          if (candidateTexture != 0) GLES30.glDeleteTextures(1, intArrayOf(candidateTexture), 0)
        }
      } finally {
        request.lease.close()
      }
    }
    val completeNs = System.nanoTime()
    return PhotoTextureUploadReceipt(
      photoGenerationId = request.photoGenerationId,
      textureId = if (failure == null) photoTextureId else 0,
      width = if (failure == null) request.originalWidth else 0,
      height = if (failure == null) request.originalHeight else 0,
      uploadStartNs = startedNs,
      uploadCompleteNs = completeNs,
      success = failure == null,
      failureReason = failure,
      contextLost = contextLost,
    )
  }

  private fun collectGlErrors(maxErrors: Int = MAX_GL_ERRORS): List<Int> {
    val errors = ArrayList<Int>(maxErrors)
    repeat(maxErrors) {
      val error = GLES30.glGetError()
      if (error == GLES30.GL_NO_ERROR) return errors
      errors += error
      if (error == GL_CONTEXT_LOST) return errors
    }
    return errors
  }

  fun drawBackground(
    time: Float,
    renderWidth: Int,
    renderHeight: Int,
    layout: TaskSceneLayoutSnapshot,
    hdrScale: Float,
  ) {
    val prog = bgProgram ?: return
    val quad = fullscreenQuad ?: return
    val orbUv = layout.orbTransform.orbCenterGlUv

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_BLEND)
    GLES30.glDisable(GLES30.GL_CULL_FACE)

    prog.use()
    prog.setFloat("uTime", time)
    prog.setVec2("uResolution", renderWidth.toFloat(), renderHeight.toFloat())
    prog.setVec2("uOrbCenterUv", orbUv.x, orbUv.y)
    prog.setFloat("uOrbRadiusNormH", layout.orbTransform.orbRadiusNormH)
    prog.setFloat("uHdrScale", hdrScale)
    quad.draw()
  }

  fun drawPhoto(
    layout: TaskSceneLayoutSnapshot,
    hdrScale: Float,
    expectedPhotoGenerationId: Long,
    colorMode: PhotoDisplayColorMode = PhotoDisplayColorMode.LEGACY_HDR_POST_COMP,
    useCenterCropUv: Boolean = false,
    photoEdgeCue: F2PhotoEdgeCueProfile? = null,
  ): Boolean {
    if (!isPhotoTextureLoadedFor(expectedPhotoGenerationId) || photoTextureId == 0 || photoVao == 0) return false
    val prog = photoProgram ?: return false
    val photo = layout.photoFrame
    if (!photo.isValid()) return false

    updatePhotoQuadIfNeeded(photo, layout.surfaceWidthPx, layout.surfaceHeightPx)

    val uvRect = if (useCenterCropUv && photoSourceWidthPx > 0 && photoSourceHeightPx > 0) {
      PhotoUvTransform.compute(
        srcWidthPx = photoSourceWidthPx,
        srcHeightPx = photoSourceHeightPx,
        frameWidthPx = photo.widthPx,
        frameHeightPx = photo.heightPx,
      )
    } else {
      PhotoUvRect.IDENTITY
    }

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

    prog.use()
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photoTextureId)
    prog.setInt("uPhotoTex", 0)
    prog.setVec2("uPhotoSizePx", photo.widthPx, photo.heightPx)
    prog.setFloat("uCornerRadiusPx", photo.clampedCornerRadiusPx)
    prog.setFloat("uPadPx", photoQuadPadPx)
    // Keep the F1 photo edge defaults for callers without F2 assets. Stage 04-05 passes its
    // validated composite-contract profile so the static seam cannot dominate F2 water meshes.
    prog.setFloat("uPhotoEdgeHairlineAlpha", photoEdgeCue?.hairlineAlpha ?: LEGACY_PHOTO_EDGE_HAIRLINE_ALPHA)
    prog.setFloat("uPhotoEdgeShadowAlpha", photoEdgeCue?.outerShadowAlpha ?: LEGACY_PHOTO_EDGE_SHADOW_ALPHA)
    prog.setFloat("uHdrScale", hdrScale)
    prog.setInt("uDirectDisplaySrgb", colorMode.shaderFlag)
    prog.setVec4("uPhotoUvRect", uvRect.uMin, uvRect.vMin, uvRect.uMax, uvRect.vMax)

    GLES30.glBindVertexArray(photoVao)
    GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    GLES30.glBindVertexArray(0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    return true
  }

  private fun updatePhotoQuadIfNeeded(photo: PhotoFrameGeometry, sw: Int, sh: Int) {
    if (cachedPhotoFrame == photo && cachedSurfaceW == sw && cachedSurfaceH == sh) return
    cachedPhotoFrame = photo
    cachedSurfaceW = sw
    cachedSurfaceH = sh

    val w = sw.coerceAtLeast(1).toFloat()
    val h = sh.coerceAtLeast(1).toFloat()
    val l = ((photo.leftPx - photoQuadPadPx) / w) * 2f - 1f
    val r = ((photo.rightPx + photoQuadPadPx) / w) * 2f - 1f
    val t = 1f - ((photo.topPx - photoQuadPadPx) / h) * 2f
    val b = 1f - ((photo.bottomPx + photoQuadPadPx) / h) * 2f

    // Triangle strip: BL, BR, TL, TR with UV (0,0) bottom-left -> (1,1) top-right
    val verts = floatArrayOf(
      l, b, 0f, 0f,
      r, b, 1f, 0f,
      l, t, 0f, 1f,
      r, t, 1f, 1f,
    )

    GLES30.glBindVertexArray(photoVao)
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, photoVbo)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      verts.size * 4,
      GlBufferUtils.toFloatBuffer(verts),
      GLES30.GL_DYNAMIC_DRAW,
    )
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)
    GLES30.glBindVertexArray(0)
  }

  fun release() {
    bgProgram?.release()
    bgProgram = null
    photoProgram?.release()
    photoProgram = null
    fullscreenQuad?.release()
    fullscreenQuad = null
    if (photoVao != 0) {
      GLES30.glDeleteVertexArrays(1, intArrayOf(photoVao), 0)
      photoVao = 0
    }
    if (photoVbo != 0) {
      GLES30.glDeleteBuffers(1, intArrayOf(photoVbo), 0)
      photoVbo = 0
    }
    if (photoTextureId != 0) {
      GLES30.glDeleteTextures(1, intArrayOf(photoTextureId), 0)
      photoTextureId = 0
    }
    photoLoaded = false
    uploadedPhotoGenerationId = 0L
    photoSourceWidthPx = 0
    photoSourceHeightPx = 0
    cachedPhotoFrame = null
  }

  companion object {
    private const val LEGACY_PHOTO_EDGE_HAIRLINE_ALPHA = 0.42f
    private const val LEGACY_PHOTO_EDGE_SHADOW_ALPHA = 0.10f
    private const val MAX_GL_ERRORS = 16
    private const val GL_CONTEXT_LOST = 0x0507
  }
}
