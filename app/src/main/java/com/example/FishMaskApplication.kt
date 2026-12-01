package com.example

import android.app.Application
import com.yujian.fishmasklab.runtime.CrashDiagnosticsStore

class FishMaskApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    val crashDiagnostics = CrashDiagnosticsStore(applicationContext)
    crashDiagnostics.installUncaughtExceptionHandler()
    crashDiagnostics.captureHistoricalProcessExits()
  }
}
