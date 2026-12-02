package com.example

import android.app.Application
import com.yujian.fishmasklab.runtime.CrashDiagnosticsStore
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore

class FishMaskApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    RuntimeBreadcrumbStore.initialize(applicationContext)
    RuntimeBreadcrumbStore.record("APP_PROCESS_START", "SUCCESS", "Application", durable = true)
    val crashDiagnostics = CrashDiagnosticsStore(applicationContext)
    crashDiagnostics.installUncaughtExceptionHandler()
    crashDiagnostics.captureHistoricalProcessExits()
  }
}
