package com.yujian.fishmasklab.integration.orb.ui

import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yujian.fishmasklab.integration.orb.task.Tab2DebugOptions
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldSceneRenderer
import com.yujian.fishmasklab.integration.orb.task.TaskSceneLayoutSnapshot
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.domain.ContourData
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface

/**
 * Isolated GLES 3.0 [GLSurfaceView] host for Tab 2 (`TAB2_V22_LAYOUT_PHOTO_PIPELINE_PERIMETER_RUNTIME_CLOSURE_V1`).
 *
 * Lifecycle & GPU Isolation Guarantees:
 * - Mounted ONLY while Tab 2 is active (Tab 1 pauses its own `AIOrbCanvas` when Tab 2 is visible).
 * - Owns its own isolated EGL context completely separate from Tab 1 (`AIOrbScene`) and Tab 3.
 * - Automatically pauses rendering on `ON_PAUSE` and resumes without time jump on `ON_RESUME`.
 */
@Composable
fun Tab2WaterWorldCanvas(
  layoutSnapshot: TaskSceneLayoutSnapshot?,
  photoGenerationId: Long,
  hostInstanceId: String,
  currentTaskId: () -> Long,
  photoMapper: ImageCoordinateMapper?,
  contourIdentity: String?,
  contourData: ContourData?,
  currentPhotoGenerationId: () -> Long,
  currentSessionId: () -> String,
  createPhotoUploadRequest: (Long, Long) -> PhotoTextureUploadRequest?,
  onPhotoUploadReceipt: (PhotoTextureUploadReceipt) -> Unit,
  onFishEnergyArrived: (FishEnergyBranchDrawReceipt) -> Unit,
  restartToken: Int,
  togglePlayPauseToken: Int,
  debugOptions: Tab2DebugOptions,
  debugCaptureToken: Int = 0,
  debugCaptureKind: String = "SURFACE",
  onDebugFrameCaptured: (Bitmap?) -> Unit = {},
  onStatusChanged: (Tab2WaterWorldRuntimeStatus) -> Unit,
  onHostCreated: (String, Long) -> Unit,
  onSurfaceWindowBoundsChanged: (left: Float, top: Float, width: Int, height: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var glViewRef = remember { arrayOfNulls<GLSurfaceView>(1) }
  var glScenePresented by remember { mutableStateOf(false) }
  val latestOnStatusChanged by rememberUpdatedState(onStatusChanged)
  val latestOnDebugFrameCaptured by rememberUpdatedState(onDebugFrameCaptured)

  val renderer = remember(context.applicationContext, hostInstanceId) {
    Tab2WaterWorldSceneRenderer(
      appContext = context.applicationContext,
      hostInstanceId = hostInstanceId,
      readLatestTaskId = currentTaskId,
      readLatestSessionId = currentSessionId,
      onStatusChanged = { status ->
        val receipt = status.sceneBaseDrawReceipt
        val receiptIdentity = receipt?.identity
        glScenePresented = receipt != null && receiptIdentity != null &&
          receipt.isValidFor(receiptIdentity) &&
          status.hostInstanceId == hostInstanceId &&
          status.photoGenerationId == currentPhotoGenerationId() &&
          status.taskId == receiptIdentity.taskId &&
          status.replayToken == receiptIdentity.replayToken &&
          status.layoutRevision == receiptIdentity.layoutRevision
        latestOnStatusChanged(status)
      },
      requestRenderCallback = { glViewRef[0]?.requestRender() },
    )
  }

  renderer.onPhotoUploadReceipt = onPhotoUploadReceipt
  renderer.onFishEnergyArrived = onFishEnergyArrived
  renderer.onPhotoGenerationChanged(photoGenerationId)
  renderer.updateReplayToken(restartToken)
  renderer.readLatestPhotoGenerationId = currentPhotoGenerationId
  renderer.onNeedPhotoUpload = { generation ->
    createPhotoUploadRequest(generation, layoutSnapshot?.layoutRevision ?: 0L)?.let(renderer::offerPhotoUpload)
  }

  LaunchedEffect(layoutSnapshot) {
    glScenePresented = false
    when {
      layoutSnapshot == null -> Unit
      layoutSnapshot.isValid() -> renderer.updateLiveLayout(layoutSnapshot)
      else -> renderer.invalidateLiveLayout(layoutSnapshot)
    }
  }

  LaunchedEffect(photoGenerationId, photoMapper) {
    glScenePresented = false
    renderer.onPhotoGenerationChanged(photoGenerationId)
    if (photoGenerationId > 0L && photoMapper != null) {
      createPhotoUploadRequest(photoGenerationId, layoutSnapshot?.layoutRevision ?: 0L)
        ?.let(renderer::offerPhotoUpload)
    }
  }

  LaunchedEffect(photoGenerationId, contourIdentity, contourData, photoMapper) {
    renderer.updateFishContour(photoGenerationId, contourIdentity, contourData, photoMapper)
  }

  LaunchedEffect(debugOptions) {
    renderer.debugOptions = debugOptions
  }

  LaunchedEffect(debugCaptureToken, debugCaptureKind) {
    if (debugCaptureToken <= 0) return@LaunchedEffect
    if (debugCaptureKind == "TRANSPARENT_WATERLIGHT_CONTRIBUTION") {
      kotlinx.coroutines.delay(120L)
      renderer.requestDebugWaterlightContributionCapture { captured ->
        Handler(Looper.getMainLooper()).post { latestOnDebugFrameCaptured(captured) }
      }
      return@LaunchedEffect
    }
    // Allow the render-only Inspector options to reach the continuous production GLES renderer.
    kotlinx.coroutines.delay(120L)
    val view = glViewRef[0]
    if (view == null || view.width <= 0 || view.height <= 0) {
      latestOnDebugFrameCaptured(null)
      return@LaunchedEffect
    }
    val surface = view.holder.surface
    if (!surface.isValid) {
      latestOnDebugFrameCaptured(null)
      return@LaunchedEffect
    }
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    PixelCopy.request(surface, bitmap, { result ->
      if (result == PixelCopy.SUCCESS) {
        latestOnDebugFrameCaptured(bitmap)
      } else {
        bitmap.recycle()
        latestOnDebugFrameCaptured(null)
      }
    }, Handler(Looper.getMainLooper()))
  }

  LaunchedEffect(restartToken) {
    if (restartToken > 0) {
      renderer.triggerPhotoRecognitionRestart()
    }
  }

  LaunchedEffect(togglePlayPauseToken) {
    if (togglePlayPauseToken > 0) {
      renderer.togglePlayPause()
    }
  }

  DisposableEffect(lifecycleOwner, renderer) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          renderer.onHostResume()
          glViewRef[0]?.onResume()
        }
        Lifecycle.Event.ON_PAUSE -> {
          renderer.onHostPause()
          glViewRef[0]?.onPause()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      val view = glViewRef[0]
      renderer.dispose()
      view?.queueEvent { renderer.releaseGlResourcesOnGlThread() }
      view?.onPause()
      glViewRef[0] = null
    }
  }

  AndroidView(
    factory = { ctx ->
      try {
        onHostCreated(hostInstanceId, photoGenerationId)
        renderer.startSurfaceReadinessWatchdog()
        GLSurfaceView(ctx).apply {
          setEGLContextClientVersion(3)
          setEGLConfigChooser(createGles3ConfigChooser(renderer))
          installEglFailureBoundaries(renderer)
          preserveEGLContextOnPause = true
          setRenderer(renderer)
          renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
          alpha = if (glScenePresented) 1f else 0f
          glViewRef[0] = this
        }
      } catch (failure: Exception) {
        renderer.reportEglFailure("GLSURFACEVIEW_SETUP", failure)
        View(ctx).apply { alpha = 0f }
      }
    },
    update = { view -> view.alpha = if (glScenePresented) 1f else 0f },
    modifier = modifier
      .testTag("tab2_water_world_gl_canvas")
      .onGloballyPositioned { coords ->
        val pos = coords.positionInWindow()
        onSurfaceWindowBoundsChanged(pos.x, pos.y, coords.size.width, coords.size.height)
      },
  )
}

private fun GLSurfaceView.installEglFailureBoundaries(renderer: Tab2WaterWorldSceneRenderer) {
  setEGLContextFactory(object : GLSurfaceView.EGLContextFactory {
    override fun createContext(egl: EGL10, display: EGLDisplay, config: EGLConfig): EGLContext {
      renderer.installGlThreadExceptionBoundary()
      val context = try {
        egl.eglCreateContext(
          display,
          config,
          EGL10.EGL_NO_CONTEXT,
          intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 3, EGL10.EGL_NONE),
        )
      } catch (failure: Exception) {
        renderer.reportEglFailure("CONTEXT_CREATE", failure)
        EGL10.EGL_NO_CONTEXT
      }
      if (context == null || context == EGL10.EGL_NO_CONTEXT) {
        renderer.reportEglFailure(
          "CONTEXT_CREATE",
          IllegalStateException("eglCreateContext returned EGL_NO_CONTEXT; eglError=0x${egl.eglGetError().toString(16)}"),
        )
        return EGL10.EGL_NO_CONTEXT
      }
      return context
    }

    override fun destroyContext(egl: EGL10, display: EGLDisplay, context: EGLContext) {
      try {
        if (!egl.eglDestroyContext(display, context)) {
          renderer.reportEglFailure(
            "CONTEXT_DESTROY",
            IllegalStateException("eglDestroyContext failed; eglError=0x${egl.eglGetError().toString(16)}"),
          )
        }
      } catch (failure: Exception) {
        renderer.reportEglFailure("CONTEXT_DESTROY", failure)
      }
    }
  })

  setEGLWindowSurfaceFactory(object : GLSurfaceView.EGLWindowSurfaceFactory {
    override fun createWindowSurface(egl: EGL10, display: EGLDisplay, config: EGLConfig, nativeWindow: Any): EGLSurface {
      renderer.installGlThreadExceptionBoundary()
      val surface = try {
        egl.eglCreateWindowSurface(display, config, nativeWindow, null)
      } catch (failure: Exception) {
        renderer.reportEglFailure("WINDOW_SURFACE_CREATE", failure)
        EGL10.EGL_NO_SURFACE
      }
      if (surface == null || surface == EGL10.EGL_NO_SURFACE) {
        renderer.reportEglFailure(
          "WINDOW_SURFACE_CREATE",
          IllegalStateException("eglCreateWindowSurface returned EGL_NO_SURFACE; eglError=0x${egl.eglGetError().toString(16)}"),
        )
        return EGL10.EGL_NO_SURFACE
      }
      RuntimeBreadcrumbStore.record(
        event = "EGL_WINDOW_SURFACE_CREATED",
        status = "SUCCESS",
        module = "GLHost",
      )
      return surface
    }

    override fun destroySurface(egl: EGL10, display: EGLDisplay, surface: EGLSurface) {
      try {
        if (!egl.eglDestroySurface(display, surface)) {
          renderer.reportEglFailure(
            "WINDOW_SURFACE_DESTROY",
            IllegalStateException("eglDestroySurface failed; eglError=0x${egl.eglGetError().toString(16)}"),
          )
        }
      } catch (failure: Exception) {
        renderer.reportEglFailure("WINDOW_SURFACE_DESTROY", failure)
      }
    }
  })
}

private fun createGles3ConfigChooser(renderer: Tab2WaterWorldSceneRenderer): GLSurfaceView.EGLConfigChooser =
  GLSurfaceView.EGLConfigChooser { egl, display ->
    renderer.installGlThreadExceptionBoundary()
    fun selected(config: EGLConfig, selection: String): EGLConfig {
      fun attribute(key: Int): Int? = IntArray(1).let { value ->
        if (egl.eglGetConfigAttrib(display, config, key, value)) value[0] else null
      }
      RuntimeBreadcrumbStore.record(
        event = "EGL_CONFIG_SELECTED",
        status = selection,
        module = "GLHost",
        metrics = mapOf(
          "redSize" to attribute(EGL_RED_SIZE),
          "greenSize" to attribute(EGL_GREEN_SIZE),
          "blueSize" to attribute(EGL_BLUE_SIZE),
          "alphaSize" to attribute(EGL_ALPHA_SIZE),
          "depthSize" to attribute(EGL_DEPTH_SIZE),
          "stencilSize" to attribute(EGL_STENCIL_SIZE),
          "renderableType" to attribute(EGL_RENDERABLE_TYPE),
          "surfaceType" to attribute(EGL_SURFACE_TYPE),
        ),
      )
      return config
    }

    fun findConfig(attributes: IntArray): EGLConfig? {
      val count = IntArray(1)
      if (!egl.eglChooseConfig(display, attributes, null, 0, count) || count[0] <= 0) return null
      val configs = arrayOfNulls<EGLConfig>(count[0])
      if (!egl.eglChooseConfig(display, attributes, configs, configs.size, count)) return null
      return configs.firstOrNull { it != null }
    }

    val preferred = findConfig(intArrayOf(
      EGL_RED_SIZE, 8,
      EGL_GREEN_SIZE, 8,
      EGL_BLUE_SIZE, 8,
      EGL_ALPHA_SIZE, 8,
      EGL_DEPTH_SIZE, 16,
      EGL_STENCIL_SIZE, 0,
      EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
      EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
      EGL_NONE,
    ))
    if (preferred != null) return@EGLConfigChooser selected(preferred, "PREFERRED_RGBA8888_DEPTH16")

    RuntimeBreadcrumbStore.record(
      event = "EGL_CONFIG_FALLBACK_ATTEMPT",
      status = "PREFERRED_CONFIG_UNAVAILABLE",
      module = "GLHost",
      metrics = mapOf("fallback" to "GLES3_WINDOW_CONFIG"),
    )
    val gles3Fallback = findConfig(intArrayOf(
      EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
      EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
      EGL_NONE,
    ))
    if (gles3Fallback != null) return@EGLConfigChooser selected(gles3Fallback, "GLES3_FALLBACK")

    val anyWindowConfig = findConfig(intArrayOf(EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_NONE))
    anyWindowConfig?.let { return@EGLConfigChooser selected(it, "ANY_WINDOW_CONFIG_GLES3_CONTEXT_ATTEMPT") }
      ?: throw IllegalStateException("No EGL window config is available for a GLES3 surface")
  }

private const val EGL_CONTEXT_CLIENT_VERSION = 0x3098
private const val EGL_RED_SIZE = 0x3024
private const val EGL_GREEN_SIZE = 0x3023
private const val EGL_BLUE_SIZE = 0x3022
private const val EGL_ALPHA_SIZE = 0x3021
private const val EGL_DEPTH_SIZE = 0x3025
private const val EGL_STENCIL_SIZE = 0x3026
private const val EGL_RENDERABLE_TYPE = 0x3040
private const val EGL_SURFACE_TYPE = 0x3033
private const val EGL_WINDOW_BIT = 0x0004
private const val EGL_OPENGL_ES3_BIT_KHR = 0x0040
private const val EGL_NONE = 0x3038
