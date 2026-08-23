package com.example.vcam

import android.content.Context
import android.os.Environment
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Configuration model for G Thang Virtual Camera Engine
 */
data class GThangConfig(
    val isVirtualCameraEnabled: Boolean = true,
    val sourceType: SourceType = SourceType.LOCAL_VIDEO,
    val localVideoPath: String = "/sdcard/DCIM/Camera1/virtual.mp4",
    val streamUrl: String = "rtsp://192.168.1.100:8554/live",
    val rotationDegrees: Int = 0,
    val mirrorMode: MirrorMode = MirrorMode.FRONT_ONLY,
    val targetCameraApi: TargetCameraApi = TargetCameraApi.BOTH,
    val autoPlayLoop: Boolean = true,
    val muteAudio: Boolean = false,
    val resolutionPreset: String = "1080p (1920x1080)"
)

typealias GThangState = GThangConfig

enum class SourceType(val displayName: String, val description: String) {
    LOCAL_VIDEO("Local Video File", "Play MP4/MKV file from device storage"),
    RTSP_STREAM("RTSP Network Stream", "Real-time RTSP stream input"),
    RTMP_STREAM("RTMP Network Stream", "Low latency RTMP feed"),
    TEST_PATTERN("Test Pattern (SMPTE)", "Built-in color bars & diagnostic overlay")
}

enum class MirrorMode(val displayName: String) {
    DISABLED("No Mirroring"),
    FRONT_ONLY("Front Camera Only"),
    ALL_CAMERAS("Mirror All Cameras")
}

enum class TargetCameraApi(val displayName: String) {
    BOTH("Camera1 & Camera2 (Auto)"),
    CAMERA1_LEGACY("Camera1 Legacy Only"),
    CAMERA2_NDK("Camera2 Pipeline Only")
}

object GThangConfigManager {
    private const val TAG = "GThangConfig"
    private const val PREFS_NAME = "g_thang_vcam_prefs"
    private const val CONFIG_FILE_NAME = "g_thang_config.json"
    private const val SHARED_CONFIG_DIR = "/sdcard/DCIM/Camera1"
    private const val SHARED_CONFIG_PATH = "$SHARED_CONFIG_DIR/$CONFIG_FILE_NAME"

    private const val KEY_ENABLED = "isVirtualCameraEnabled"
    private const val KEY_SOURCE_TYPE = "sourceType"
    private const val KEY_LOCAL_PATH = "localVideoPath"
    private const val KEY_STREAM_URL = "streamUrl"
    private const val KEY_ROTATION = "rotationDegrees"
    private const val KEY_MIRROR = "mirrorMode"
    private const val KEY_API = "targetCameraApi"
    private const val KEY_LOOP = "autoPlayLoop"
    private const val KEY_MUTE = "muteAudio"

    /**
     * Resolves the primary shared configuration file accessible across processes.
     */
    private fun getSharedConfigFile(): File {
        val primaryDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Camera1")
        if (!primaryDir.exists()) {
            primaryDir.mkdirs()
        }
        val file = File(primaryDir, CONFIG_FILE_NAME)
        if (file.exists()) {
            return file
        }
        return File(SHARED_CONFIG_PATH)
    }

    /**
     * Loads the active configuration.
     * In hooked third-party processes (LSPatch), this reads from the shared JSON file on external storage.
     * In the companion application, it prioritizes the shared JSON file and syncs with SharedPreferences.
     */
    fun loadConfig(context: Context? = null): GThangState {
        val sharedFile = getSharedConfigFile()
        Log.d(TAG, "[CONFIG_READ] Attempting to read cross-process config from: ${sharedFile.absolutePath}")

        if (sharedFile.exists() && sharedFile.canRead()) {
            try {
                val jsonStr = sharedFile.readText()
                val json = JSONObject(jsonStr)

                val enabled = json.optBoolean(KEY_ENABLED, true)
                val sourceTypeName = json.optString(KEY_SOURCE_TYPE, SourceType.LOCAL_VIDEO.name)
                val sourceType = runCatching { SourceType.valueOf(sourceTypeName) }.getOrDefault(SourceType.LOCAL_VIDEO)
                val localPath = json.optString(KEY_LOCAL_PATH, "/sdcard/DCIM/Camera1/virtual.mp4")
                val streamUrl = json.optString(KEY_STREAM_URL, "rtsp://192.168.1.100:8554/live")
                val rotation = json.optInt(KEY_ROTATION, 0)
                val mirrorName = json.optString(KEY_MIRROR, MirrorMode.FRONT_ONLY.name)
                val mirror = runCatching { MirrorMode.valueOf(mirrorName) }.getOrDefault(MirrorMode.FRONT_ONLY)
                val apiName = json.optString(KEY_API, TargetCameraApi.BOTH.name)
                val api = runCatching { TargetCameraApi.valueOf(apiName) }.getOrDefault(TargetCameraApi.BOTH)
                val loop = json.optBoolean(KEY_LOOP, true)
                val mute = json.optBoolean(KEY_MUTE, false)

                val state = GThangState(
                    isVirtualCameraEnabled = enabled,
                    sourceType = sourceType,
                    localVideoPath = localPath,
                    streamUrl = streamUrl,
                    rotationDegrees = rotation,
                    mirrorMode = mirror,
                    targetCameraApi = api,
                    autoPlayLoop = loop,
                    muteAudio = mute
                )

                val rtspPresent = streamUrl.startsWith("rtsp://", ignoreCase = true)
                Log.i(TAG, "[CONFIG_READ_SUCCESS] Successfully parsed shared configuration.")
                Log.i(TAG, "[SOURCE_TYPE] Active source: ${sourceType.name}")
                Log.i(TAG, "[RTSP_URL_PRESENT] RTSP URL present: $rtspPresent")

                return state
            } catch (e: Throwable) {
                Log.w(TAG, "[CONFIG_READ_FAIL] Failed to parse shared JSON config: ${e.message}", e)
            }
        } else {
            Log.w(TAG, "[CONFIG_READ_FAIL] Shared config file not found or not readable at ${sharedFile.absolutePath}")
        }

        // Fallback to local SharedPreferences if available in current process
        if (context != null) {
            try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                if (prefs.contains(KEY_SOURCE_TYPE)) {
                    val sourceTypeName = prefs.getString(KEY_SOURCE_TYPE, SourceType.LOCAL_VIDEO.name) ?: SourceType.LOCAL_VIDEO.name
                    val sourceType = runCatching { SourceType.valueOf(sourceTypeName) }.getOrDefault(SourceType.LOCAL_VIDEO)
                    val mirrorName = prefs.getString(KEY_MIRROR, MirrorMode.FRONT_ONLY.name) ?: MirrorMode.FRONT_ONLY.name
                    val apiName = prefs.getString(KEY_API, TargetCameraApi.BOTH.name) ?: TargetCameraApi.BOTH.name
                    val streamUrl = prefs.getString(KEY_STREAM_URL, "rtsp://192.168.1.100:8554/live") ?: "rtsp://192.168.1.100:8554/live"

                    val state = GThangState(
                        isVirtualCameraEnabled = prefs.getBoolean(KEY_ENABLED, true),
                        sourceType = sourceType,
                        localVideoPath = prefs.getString(KEY_LOCAL_PATH, "/sdcard/DCIM/Camera1/virtual.mp4") ?: "/sdcard/DCIM/Camera1/virtual.mp4",
                        streamUrl = streamUrl,
                        rotationDegrees = prefs.getInt(KEY_ROTATION, 0),
                        mirrorMode = runCatching { MirrorMode.valueOf(mirrorName) }.getOrDefault(MirrorMode.FRONT_ONLY),
                        targetCameraApi = runCatching { TargetCameraApi.valueOf(apiName) }.getOrDefault(TargetCameraApi.BOTH),
                        autoPlayLoop = prefs.getBoolean(KEY_LOOP, true),
                        muteAudio = prefs.getBoolean(KEY_MUTE, false)
                    )
                    Log.i(TAG, "[CONFIG_READ_SUCCESS] Loaded from local SharedPreferences fallback.")
                    Log.i(TAG, "[SOURCE_TYPE] Active source: ${sourceType.name}")
                    return state
                }
            } catch (e: Throwable) {
                Log.w(TAG, "SharedPreferences fallback failed: ${e.message}")
            }
        }

        Log.i(TAG, "[CONFIG_READ] Using default baseline configuration.")
        return GThangState()
    }

    /**
     * Saves the active configuration atomically both to SharedPreferences (for companion UI)
     * and to the shared JSON file (for hooked target processes).
     */
    fun saveConfig(context: Context, state: GThangState) {
        val rtspPresent = state.streamUrl.startsWith("rtsp://", ignoreCase = true)
        Log.i(TAG, "[CONFIG_WRITE] Writing configuration: SourceType=${state.sourceType.name}, RTSP_URL_PRESENT=$rtspPresent, Enabled=${state.isVirtualCameraEnabled}")

        // 1. Save to SharedPreferences
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean(KEY_ENABLED, state.isVirtualCameraEnabled)
                putString(KEY_SOURCE_TYPE, state.sourceType.name)
                putString(KEY_LOCAL_PATH, state.localVideoPath)
                putString(KEY_STREAM_URL, state.streamUrl)
                putInt(KEY_ROTATION, state.rotationDegrees)
                putString(KEY_MIRROR, state.mirrorMode.name)
                putString(KEY_API, state.targetCameraApi.name)
                putBoolean(KEY_LOOP, state.autoPlayLoop)
                putBoolean(KEY_MUTE, state.muteAudio)
                apply()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to write SharedPreferences: ${e.message}")
        }

        // 2. Atomically write to shared JSON file
        try {
            val primaryDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Camera1")
            if (!primaryDir.exists()) {
                primaryDir.mkdirs()
            }

            val targetFile = File(primaryDir, CONFIG_FILE_NAME)
            val tempFile = File(primaryDir, "$CONFIG_FILE_NAME.tmp")

            val json = JSONObject().apply {
                put(KEY_ENABLED, state.isVirtualCameraEnabled)
                put(KEY_SOURCE_TYPE, state.sourceType.name)
                put(KEY_LOCAL_PATH, state.localVideoPath)
                put(KEY_STREAM_URL, state.streamUrl)
                put(KEY_ROTATION, state.rotationDegrees)
                put(KEY_MIRROR, state.mirrorMode.name)
                put(KEY_API, state.targetCameraApi.name)
                put(KEY_LOOP, state.autoPlayLoop)
                put(KEY_MUTE, state.muteAudio)
            }

            FileOutputStream(tempFile).use { out ->
                out.write(json.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            }

            if (tempFile.exists()) {
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                val renamed = tempFile.renameTo(targetFile)
                if (!renamed) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
            }

            Log.i(TAG, "[CONFIG_WRITE] Successfully wrote shared config to ${targetFile.absolutePath}")
        } catch (e: Throwable) {
            Log.e(TAG, "[CONFIG_WRITE] Failed to write shared cross-process config file: ${e.message}", e)
        }
    }
}

