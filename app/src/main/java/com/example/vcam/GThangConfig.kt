package com.example.vcam

import android.content.Context
import android.content.SharedPreferences

/**
 * Configuration model for G Thang Virtual Camera Engine
 */
data class GThangState(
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
    private const val PREFS_NAME = "g_thang_vcam_prefs"
    private const val KEY_ENABLED = "vcam_enabled"
    private const val KEY_SOURCE_TYPE = "vcam_source_type"
    private const val KEY_LOCAL_PATH = "vcam_local_path"
    private const val KEY_STREAM_URL = "vcam_stream_url"
    private const val KEY_ROTATION = "vcam_rotation"
    private const val KEY_MIRROR = "vcam_mirror"
    private const val KEY_API = "vcam_target_api"
    private const val KEY_LOOP = "vcam_loop"
    private const val KEY_MUTE = "vcam_mute"

    fun loadConfig(context: Context): GThangState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sourceTypeName = prefs.getString(KEY_SOURCE_TYPE, SourceType.LOCAL_VIDEO.name) ?: SourceType.LOCAL_VIDEO.name
        val mirrorName = prefs.getString(KEY_MIRROR, MirrorMode.FRONT_ONLY.name) ?: MirrorMode.FRONT_ONLY.name
        val apiName = prefs.getString(KEY_API, TargetCameraApi.BOTH.name) ?: TargetCameraApi.BOTH.name

        return GThangState(
            isVirtualCameraEnabled = prefs.getBoolean(KEY_ENABLED, true),
            sourceType = runCatching { SourceType.valueOf(sourceTypeName) }.getOrDefault(SourceType.LOCAL_VIDEO),
            localVideoPath = prefs.getString(KEY_LOCAL_PATH, "/sdcard/DCIM/Camera1/virtual.mp4") ?: "/sdcard/DCIM/Camera1/virtual.mp4",
            streamUrl = prefs.getString(KEY_STREAM_URL, "rtsp://192.168.1.100:8554/live") ?: "rtsp://192.168.1.100:8554/live",
            rotationDegrees = prefs.getInt(KEY_ROTATION, 0),
            mirrorMode = runCatching { MirrorMode.valueOf(mirrorName) }.getOrDefault(MirrorMode.FRONT_ONLY),
            targetCameraApi = runCatching { TargetCameraApi.valueOf(apiName) }.getOrDefault(TargetCameraApi.BOTH),
            autoPlayLoop = prefs.getBoolean(KEY_LOOP, true),
            muteAudio = prefs.getBoolean(KEY_MUTE, false)
        )
    }

    fun saveConfig(context: Context, state: GThangState) {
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
    }
}
