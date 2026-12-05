package com.yujian.fishmasklab.runtime

import android.net.Uri
import android.graphics.Bitmap
import android.os.SystemClock
import android.app.Instrumentation
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.BuildConfig
import com.example.MainActivity
import com.yujian.fishmasklab.app.FishMaskUiState
import com.yujian.fishmasklab.app.FishMaskViewModel
import com.yujian.fishmasklab.domain.PipelineState
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the Debug Inspector over the real MainActivity result and production renderer. */
@RunWith(AndroidJUnit4::class)
class FishMaskF2InspectorInstrumentationTest {
  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun realResultOpensInspectorAndDebugControlsLeaveProductionHandoffUnchanged() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val target = instrumentation.targetContext
    val fixtureBytes = instrumentation.context.assets.open(FIXTURE_NAME).use { it.readBytes() }
    val fixture = File(target.cacheDir, "fishmask_f2_inspector_$FIXTURE_NAME").apply { writeBytes(fixtureBytes) }
    val reportFile = File(target.filesDir, "api36_f2_inspector/f2_inspector_runtime_report.json")
    reportFile.parentFile?.mkdirs()
    reportFile.delete()
    val viewModel = ViewModelProvider(composeRule.activity)[FishMaskViewModel::class.java]
    val startedAtMs = SystemClock.elapsedRealtime()
    var actions: JSONObject? = null
    var handoffReport: JSONObject? = null

    try {
      // The Compose test rule installs a test MonotonicFrameClock. Advance it explicitly while
      // production inference runs on its real worker threads, so the photo/result timeline is not
      // left in PLAYING while this test thread polls with Thread.sleep.
      composeRule.mainClock.autoAdvance = false
      instrumentation.runOnMainSync { viewModel.onPhotoPicked(Uri.fromFile(fixture)) }
      val deadlineMs = startedAtMs + FLOW_TIMEOUT_MS
      var resultState: FishMaskUiState? = null
      while (SystemClock.elapsedRealtime() < deadlineMs) {
        val state = viewModel.uiState.value
        if (state.pipelineState == PipelineState.ERROR) {
          throw AssertionError("Real fixture recognition failed: ${state.errorReason} ${state.diagnosticDetail}")
        }
        if (state.pipelineState == PipelineState.RESULT && state.resultHandoffReceipt != null &&
          state.resultActionsPresentationReceipt != null
        ) {
          resultState = state
          break
        }
        composeRule.mainClock.advanceTimeByFrame()
        Thread.sleep(POLL_INTERVAL_MS)
      }
      val before = requireNotNull(resultState) {
        "Production recognition did not reach a hardware-presented Result Handoff within ${FLOW_TIMEOUT_MS}ms; " +
          "lastState=${viewModel.uiState.value.pipelineState}"
      }
      assertEquals(PipelineState.RESULT, before.pipelineState)
      val handoffBefore = requireNotNull(before.resultHandoffReceipt)
      assertNotNull(before.resultActionsPresentationReceipt)
      assertEquals("snakehead", before.speciesRevealReceipt?.speciesKey)
      assertEquals("黑鱼", before.speciesRevealReceipt?.displayNameZh)

      composeRule.onNodeWithTag("result_photo_viewport").performTouchInput { longClick() }
      composeRule.mainClock.advanceTimeByFrame()
      instrumentation.waitForIdleSync()
      SystemClock.sleep(120L)
      composeRule.onNodeWithTag("f2_renderer_inspector").assertIsDisplayed()
      val baselineScreen = captureScreen(instrumentation, reportFile.parentFile!!, "f2_inspector_baseline_screen.png")

      assertToggleRoundTrip(
        tag = "f2_inspector_chip_b02",
        selectedText = "✓ B02",
        unselectedText = "· B02",
      )
      assertToggleRoundTrip(
        tag = "f2_inspector_pass_P01_TRANSPARENT_WATER_BODY",
        selectedText = "✓ 1 WATER BODY",
        unselectedText = "· 1 WATER BODY",
      )

      val wireframe = composeRule.onNodeWithTag("f2_inspector_chip_wireframe")
      clickAndAdvance("f2_inspector_chip_wireframe")
      wireframe.assertTextContains("✓ Wireframe")

      val complete = composeRule.onNodeWithTag("f2_inspector_chip_complete")
      clickAndAdvance("f2_inspector_chip_complete")
      complete.assertTextContains("✓ Complete")
      composeRule.onNodeWithTag("f2_inspector_slider_Propagation").assertIsDisplayed()

      val mainWidth = composeRule.onNodeWithTag("f2_inspector_slider_Main")
      mainWidth.performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
        assertTrue("Inspector must apply an in-range width adjustment", setProgress(1.8f))
      }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Main width 1.80×").assertIsDisplayed()
      composeRule.onNodeWithTag("f2_inspector_slider_Water")
        .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range body-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Water alpha 1.50×").assertIsDisplayed()
      composeRule.onNodeWithTag("f2_inspector_slider_Emerald")
        .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range emerald-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Emerald alpha 1.50×").assertIsDisplayed()
      composeRule.onNodeWithTag("f2_inspector_slider_Gold")
        .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range gold-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Gold alpha 1.50×").assertIsDisplayed()
      val tunedScreen = captureScreen(instrumentation, reportFile.parentFile!!, "f2_inspector_tuned_screen.png")

      clickAndAdvance("f2_inspector_chip_reset_default")
      composeRule.onNodeWithTag("f2_inspector_chip_b02").assertTextContains("✓ B02")
      composeRule.onNodeWithTag("f2_inspector_chip_wireframe").assertTextContains("· Wireframe")
      composeRule.onNodeWithText("Main width 1.00×").assertIsDisplayed()

      clickAndAdvance("f2_inspector_chip_export_current_profile")
      val clipboard = composeRule.activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
      val profileText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(composeRule.activity)?.toString().orEmpty()
      val profile = JSONObject(profileText)
      assertEquals("fish-mask-f2-debug-profile-v1.1", profile.getString("schemaVersion"))
      assertEquals("DEBUG_INSPECTION", profile.getString("debugMode"))
      assertEquals(BuildConfig.GIT_BUILD_SHA, profile.getString("sourceCommitSha"))
      assertTrue(profile.getJSONObject("parameterValues").getDouble("mainWidthScale") in 0.3..1.8)

      clickAndAdvance("f2_inspector_chip_close")
      val after = viewModel.uiState.value
      assertEquals(PipelineState.RESULT, after.pipelineState)
      assertEquals("Closing the render-only Inspector must not mutate Result Handoff", handoffBefore,
        after.resultHandoffReceipt)
      assertEquals(before.activeContourGateIdentity, after.activeContourGateIdentity)
      assertTrue("Production result identity must survive Inspector use",
        after.resultHandoffReceipt?.identity == handoffBefore.identity)
      handoffReport = JSONObject()
        .put("frameTimestampNs", handoffBefore.frameTimestampNs)
        .put("sessionId", handoffBefore.identity.sessionId)
        .put("hostInstanceId", handoffBefore.identity.hostInstanceId)
        .put("contextEpoch", handoffBefore.identity.contextEpoch)
        .put("photoGenerationId", handoffBefore.identity.photoGenerationId)
        .put("taskId", handoffBefore.identity.taskId)
        .put("replayToken", handoffBefore.identity.replayToken)
        .put("layoutRevision", handoffBefore.identity.layoutRevision)

      actions = JSONObject()
        .put("openedFromRealResultPhoto", true)
        .put("renderer", "PerimeterWaterLightRenderer")
        .put("glesHost", "Tab2WaterWorldCanvas")
        .put("independentMeshToggleB02", true)
        .put("independentMaterialToggleP01", true)
        .put("wireframeToggle", true)
        .put("deterministicCompletePhase", true)
        .put("mainWidthParameterAdjusted", true)
        .put("waterAlphaParameterAdjusted", true)
        .put("emeraldAlphaParameterAdjusted", true)
        .put("goldAlphaParameterAdjusted", true)
        .put("resetDefault", true)
        .put("profileExportClipboard", true)
        .put("baselineScreenshot", baselineScreen)
        .put("tunedScreenshot", tunedScreen)
        .put("formalResultHandoffUnchanged", after.resultHandoffReceipt == handoffBefore)
        .put("productionReceiptMutation", false)
        .put("businessEvidence", false)
    } catch (failure: Throwable) {
      reportFile.writeText(
        JSONObject()
          .put("status", "FAIL")
          .put("executionMode", "DEBUG_INSPECTION_ON_REAL_PRODUCTION_RESULT")
          .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
          .put("failureType", failure.javaClass.name)
          .put("failureMessage", failure.message ?: "")
          .put("elapsedMs", SystemClock.elapsedRealtime() - startedAtMs)
          .toString(2) + "\n",
      )
      runCatching {
        publishFileToDownloads(target, reportFile, "f2-inspector-runtime-report.json", "application/json")
      }
      listOf("f2_inspector_baseline_screen.png", "f2_inspector_tuned_screen.png").forEach { name ->
        val screenshot = File(reportFile.parentFile!!, name)
        if (screenshot.isFile) {
          runCatching { publishFileToDownloads(target, screenshot, name, "image/png") }
        }
      }
      throw failure
    } finally {
      fixture.delete()
    }

    val result = requireNotNull(actions)
    reportFile.writeText(
      JSONObject()
        .put("status", "PASS")
        .put("executionMode", "DEBUG_INSPECTION_ON_REAL_PRODUCTION_RESULT")
        .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
        .put("androidApi", android.os.Build.VERSION.SDK_INT)
        .put("deviceModel", android.os.Build.MODEL)
        .put("fixture", FIXTURE_NAME)
        .put("productionFlowElapsedMs", SystemClock.elapsedRealtime() - startedAtMs)
        .put("resultHandoff", requireNotNull(handoffReport))
        .put("inspectorActions", result)
        .toString(2) + "\n",
    )
    check(publishFileToDownloads(target, reportFile, "f2-inspector-runtime-report.json", "application/json") != null) {
      "F2_INSPECTOR_REPORT_DOWNLOAD_EXPORT_FAILED"
    }
  }

  companion object {
    private const val FIXTURE_NAME = "preset_snakehead.jpg"
    private const val FLOW_TIMEOUT_MS = 3 * 60 * 1000L
    private const val POLL_INTERVAL_MS = 16L
  }

  private fun captureScreen(
    instrumentation: Instrumentation,
    outputDirectory: File,
    filename: String,
  ): JSONObject {
    val destination = File(outputDirectory, filename)
    val bitmap = instrumentation.uiAutomation.takeScreenshot()
    FileOutputStream(destination).use { output ->
      check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "INSPECTOR_SCREENSHOT_ENCODE_FAILED" }
    }
    val result = JSONObject()
      .put("file", filename)
      .put("widthPx", bitmap.width)
      .put("heightPx", bitmap.height)
      .put("bytes", destination.length())
    bitmap.recycle()
    check(publishFileToDownloads(instrumentation.targetContext, destination, filename, "image/png") != null) {
      "F2_INSPECTOR_SCREENSHOT_DOWNLOAD_EXPORT_FAILED:$filename"
    }
    return result
  }

  private fun assertToggleRoundTrip(tag: String, selectedText: String, unselectedText: String) {
    composeRule.onNodeWithTag(tag).assertTextContains(selectedText)
    clickAndAdvance(tag)
    composeRule.onNodeWithTag(tag).assertTextContains(unselectedText)
    clickAndAdvance(tag)
    composeRule.onNodeWithTag(tag).assertTextContains(selectedText)
  }

  private fun clickAndAdvance(tag: String) {
    composeRule.onNodeWithTag(tag).performScrollTo()
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.onNodeWithTag(tag).performClick()
    composeRule.mainClock.advanceTimeByFrame()
  }

  private fun publishFileToDownloads(
    context: android.content.Context,
    source: File,
    displayName: String,
    mimeType: String,
  ): Uri? {
    val existingUris = mutableListOf<Uri>()
    context.contentResolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      arrayOf(MediaStore.MediaColumns._ID),
      "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
      arrayOf(displayName),
      null,
    )?.use { cursor ->
      val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
      while (cursor.moveToNext()) {
        existingUris += android.content.ContentUris.withAppendedId(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI,
          cursor.getLong(idColumn),
        )
      }
    }
    existingUris.forEach { context.contentResolver.delete(it, null, null) }
    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
      put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
      put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FishMaskApi36")
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      val output = context.contentResolver.openOutputStream(uri, "w") ?: error("Downloads output is unavailable")
      output.use { stream -> source.inputStream().use { it.copyTo(stream) } }
      val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      check(context.contentResolver.update(uri, published, null, null) == 1)
      uri
    } catch (_: Throwable) {
      context.contentResolver.delete(uri, null, null)
      null
    }
  }
}
