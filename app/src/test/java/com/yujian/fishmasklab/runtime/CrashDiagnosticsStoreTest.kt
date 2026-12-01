package com.yujian.fishmasklab.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashDiagnosticsStoreTest {

  @Suppress("DEPRECATION")
  @Test
  fun `uncaught exception evidence is complete persistent and bounded`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val tempRoot = File.createTempFile("fishmask-crashes", "dir")
    assertTrue(tempRoot.delete())
    assertTrue(tempRoot.mkdirs())

    try {
      var timestamp = 1_700_000_000_000L
      val crashDirectory = File(tempRoot, "runtime-diagnostics/crashes")
      val store = CrashDiagnosticsStore(context, crashDirectory, clockMs = { timestamp })
      val thread = Thread.currentThread()
      store.persistJavaCrash(thread, IllegalArgumentException("full crash marker"))

      val initialRecord = crashDirectory.listFiles()!!.single()
      val initialJson = JSONObject(initialRecord.readText())
      assertEquals("UNCAUGHT_EXCEPTION", initialJson.getString("recordType"))
      assertEquals("JAVA_CRASH", initialJson.getString("category"))
      assertEquals(thread.name, initialJson.getString("threadName"))
      assertEquals(thread.id, initialJson.getLong("threadId"))
      assertEquals("java.lang.IllegalArgumentException", initialJson.getString("exceptionType"))
      assertEquals("full crash marker", initialJson.getString("message"))
      assertTrue(initialJson.getString("stackTrace").contains("CrashDiagnosticsStoreTest"))
      assertTrue(initialJson.getString("timestampUtc").endsWith("Z"))
      assertTrue(initialJson.getString("buildSha").isNotBlank())
      assertTrue(initialJson.getString("appVersion").isNotBlank())
      assertTrue(initialJson.getString("deviceModel").isNotBlank())
      assertTrue(initialJson.getInt("androidApi") > 0)

      repeat(CrashDiagnosticsStore.MAX_RETAINED_RECORDS + 2) { index ->
        timestamp += 1_000
        store.persistJavaCrash(thread, RuntimeException("retained-$index"))
      }

      val retained = crashDirectory.listFiles()!!.filter { it.extension == "json" }.sortedBy { it.name }
      assertEquals(CrashDiagnosticsStore.MAX_RETAINED_RECORDS, retained.size)
      assertTrue(JSONObject(retained.last().readText()).getString("message").contains("retained-"))
      assertEquals(CrashDiagnosticsStore.MAX_RETAINED_RECORDS, store.exportEntries().size)
    } finally {
      tempRoot.deleteRecursively()
    }
  }
}
