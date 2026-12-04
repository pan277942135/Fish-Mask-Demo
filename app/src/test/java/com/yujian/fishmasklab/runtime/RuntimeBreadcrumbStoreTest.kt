package com.yujian.fishmasklab.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuntimeBreadcrumbStoreTest {
  @Test
  fun `non-durable render receipts avoid file IO and remain in diagnostic snapshot`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    RuntimeBreadcrumbStore.initialize(context)
    val breadcrumbFile = File(context.filesDir, "runtime_diagnostics/runtime_breadcrumbs.jsonl")
    val event = "VOLATILE_RENDER_TEST_${UUID.randomUUID()}"

    RuntimeBreadcrumbStore.record(
      event = event,
      status = "SUCCESS",
      module = "OrbCoreVolume",
      durable = false,
    )

    val persistedText = breadcrumbFile.takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty()
    assertFalse("non-durable render receipt must not synchronously append to disk", persistedText.contains(event))

    val snapshot = RuntimeBreadcrumbStore.snapshotJsonl()
    assertTrue(
      "diagnostic snapshots must merge the buffered render receipt",
      snapshot.lineSequence().filter(String::isNotBlank).any { line ->
        JSONObject(line).optString("event") == event
      },
    )
  }

  @Test
  fun `breadcrumb schema includes stable event identity and nullable flow dimensions`() {
    assertTrue(DiagnosticPrivacySanitizer.isSensitiveKey("photoUri"))
    assertTrue(DiagnosticPrivacySanitizer.isSensitiveKey("uri"))
    assertFalse(DiagnosticPrivacySanitizer.isSensitiveKey("contourIdentity"))
    val context = ApplicationProvider.getApplicationContext<Context>()
    RuntimeBreadcrumbStore.initialize(context)
    val event = "FLOW_SCHEMA_TEST_${UUID.randomUUID()}"

    RuntimeBreadcrumbStore.record(
      event = event,
      status = "SUCCESS",
      module = "FishEnergyBranch",
      sessionId = "session-test",
      hostInstanceId = "host-test",
      contextEpoch = 4L,
      photoGenerationId = 11L,
      taskId = 3L,
      layoutRevision = 8L,
      replayToken = 2L,
      metrics = mapOf(
        "frameId" to 27L,
        "contourIdentity" to "contour-test",
        "branchId" to "branch-test",
        "durationMs" to 412L,
        "sourceOwner" to "TaskEnergyRibbonRenderer",
        "targetOwner" to "TaskEnergyRibbonMaterial",
      ),
      durable = false,
    )

    val json = RuntimeBreadcrumbStore.snapshotJsonl().lineSequence().filter(String::isNotBlank)
      .map(::JSONObject).last { it.optString("event") == event }
    assertTrue(json.getString("eventId").isNotBlank())
    assertTrue(json.getString("eventType") == event)
    assertTrue(json.getLong("timestampMonotonicNs") > 0L)
    assertTrue(json.getLong("frameId") == 27L)
    assertTrue(json.getString("contourIdentity") == "contour-test")
    assertTrue(json.getString("branchId") == "branch-test")
    assertTrue(json.getLong("durationMs") == 412L)
    assertTrue(json.has("failureCode") && json.has("failureReason") && json.has("targetOwner"))
    assertTrue(json.getString("sourceOwner") == "TaskEnergyRibbonRenderer")
    assertTrue(json.getString("targetOwner") == "TaskEnergyRibbonMaterial")
  }
}
