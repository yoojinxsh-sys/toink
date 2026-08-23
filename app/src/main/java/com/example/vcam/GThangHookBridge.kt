package com.example.vcam

import android.util.Log

/**
 * Xposed / LSPatch Hook EntryPoint & Probe for G Thang
 *
 * Technical reference: Based on the Yaahua/vcam hooking architecture.
 * Injected into target apps through LSPatch (No-Root) or Xposed framework.
 */
object GThangHookBridge {
    private const val TAG = "GThangVCAM"
    const val HOOK_SIGNATURE = "GThang_v1.0_LSPatch_Active"

    // Diagnostics flag indicating if the Xposed hook loader has been invoked in the current process
    @Volatile
    var isHookInjected: Boolean = false

    // Diagnostic events log buffer
    val eventLogs = mutableListOf<String>()

    fun logEvent(message: String) {
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        val entry = "[$timestamp] $message"
        synchronized(eventLogs) {
            if (eventLogs.size > 100) {
                eventLogs.removeAt(0)
            }
            eventLogs.add(entry)
        }
        Log.i(TAG, entry)
    }

    init {
        logEvent("G Thang Hook Bridge initialized")
    }

    /**
     * Bridge method called when a Camera surface is intercepted.
     */
    fun onCameraSurfaceCreated(surface: android.view.Surface, state: GThangState) {
        logEvent("Camera surface intercepted via hook bridge")
        GThangVideoEngine.playToSurface(surface, state)
    }

    /**
     * Checks if Xposed framework / LSPatch environment is active.
     */
    fun checkXposedStatus(): Boolean {
        return try {
            val clazz = Class.forName("de.robv.android.xposed.XposedBridge")
            clazz != null
        } catch (e: Throwable) {
            // Not in active Xposed process (standard companion app mode)
            false
        }
    }
}
