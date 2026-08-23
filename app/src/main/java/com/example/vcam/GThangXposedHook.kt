package com.example.vcam

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * G Thang Xposed / LSPatch Hook Entry Point
 *
 * Intercepts Camera1 (legacy) and Camera2 (NDK/Java) preview pipelines in target applications
 * and routes video/stream frames directly from GThangVideoEngine.
 *
 * Architecture & Pipeline Audit:
 * - Camera1 Surface Preview: Intercepted via setPreviewTexture and setPreviewDisplay. [SUPPORTED]
 * - Camera2 Surface Preview: Intercepted via CaptureRequest.Builder.addTarget. [SUPPORTED]
 * - Camera1 PreviewCallback (NV21 byte buffer): Requires CPU-side YUV frame decoder. [NOT IMPLEMENTED]
 * - Camera2 ImageReader (YUV_420_888 / Image): Requires synthetic Image allocation. [NOT IMPLEMENTED]
 */
class GThangXposedHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "GThangHook"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        // Skip hooking G Thang companion manager itself
        if (lpparam.packageName == "com.aistudio.gthang.vcam" || lpparam.packageName == "com.example") {
            return
        }

        XposedBridge.log("[G Thang] Injected into target package: ${lpparam.packageName}")
        GThangHookBridge.isHookInjected = true
        GThangHookBridge.logEvent("Hook injected into target: ${lpparam.packageName}")

        hookCamera1(lpparam.classLoader)
        hookCamera2(lpparam.classLoader)
    }

    /**
     * Intercepts Camera1 API methods (setPreviewTexture, setPreviewDisplay, startPreview).
     */
    private fun hookCamera1(classLoader: ClassLoader) {
        try {
            // Hook Camera.setPreviewTexture(SurfaceTexture)
            XposedHelpers.findAndHookMethod(
                "android.hardware.Camera",
                classLoader,
                "setPreviewTexture",
                SurfaceTexture::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val surfaceTexture = param.args[0] as? SurfaceTexture
                        if (surfaceTexture != null) {
                            Log.i(TAG, "Camera1 setPreviewTexture intercepted")
                            GThangHookBridge.logEvent("Camera1 preview texture captured")
                            val context = getApplicationContext(classLoader)
                            val state = GThangConfigManager.loadConfig(context)
                            GThangVideoEngine.playToSurfaceTexture(surfaceTexture, state)
                        }
                    }
                }
            )

            // Hook Camera.setPreviewDisplay(SurfaceHolder)
            XposedHelpers.findAndHookMethod(
                "android.hardware.Camera",
                classLoader,
                "setPreviewDisplay",
                SurfaceHolder::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val holder = param.args[0] as? SurfaceHolder
                        if (holder != null) {
                            Log.i(TAG, "Camera1 setPreviewDisplay intercepted")
                            GThangHookBridge.logEvent("Camera1 preview surface holder captured")
                            val context = getApplicationContext(classLoader)
                            val state = GThangConfigManager.loadConfig(context)
                            GThangVideoEngine.playToSurfaceHolder(holder, state)
                        }
                    }
                }
            )

            // Hook Camera.startPreview()
            XposedHelpers.findAndHookMethod(
                "android.hardware.Camera",
                classLoader,
                "startPreview",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        Log.i(TAG, "Camera1 startPreview() hooked")
                        GThangHookBridge.logEvent("Camera1 startPreview() active")
                    }
                }
            )

            Log.i(TAG, "Camera1 hooks registered successfully")
        } catch (e: Throwable) {
            Log.w(TAG, "Camera1 hooking not supported or failed: ${e.message}")
        }
    }

    /**
     * Intercepts Camera2 API methods (createCaptureSession, CaptureRequest.Builder.addTarget).
     */
    private fun hookCamera2(classLoader: ClassLoader) {
        try {
            // Hook CaptureRequest.Builder.addTarget(Surface)
            XposedHelpers.findAndHookMethod(
                "android.hardware.camera2.CaptureRequest\$Builder",
                classLoader,
                "addTarget",
                Surface::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val targetSurface = param.args[0] as? Surface
                        if (targetSurface != null && targetSurface.isValid) {
                            Log.i(TAG, "Camera2 CaptureRequest target surface intercepted: $targetSurface")
                            GThangHookBridge.logEvent("Camera2 CaptureRequest surface intercepted")
                            val context = getApplicationContext(classLoader)
                            val state = GThangConfigManager.loadConfig(context)
                            GThangVideoEngine.playToSurface(targetSurface, state)
                        }
                    }
                }
            )

            Log.i(TAG, "Camera2 hooks registered successfully")
        } catch (e: Throwable) {
            Log.w(TAG, "Camera2 hooking not supported or failed: ${e.message}")
        }
    }

    private fun getApplicationContext(classLoader: ClassLoader): Context? {
        return runCatching {
            XposedHelpers.callStaticMethod(
                XposedHelpers.findClass("android.app.ActivityThread", classLoader),
                "currentApplication"
            ) as? Context
        }.getOrNull()
    }
}

