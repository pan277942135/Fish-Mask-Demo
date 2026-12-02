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
}
