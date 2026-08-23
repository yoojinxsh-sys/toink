package com.example.vcam

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import java.io.File

/**
 * G Thang Video Decoding & Feed Feeder Engine
 *
 * Implements the core video decoding and stream ingestion pipeline:
 * 1. Local Video Files (MP4, MKV, AVI, WebM) via Stagefright/MediaCodec
 * 2. RTSP Network Streams (rtsp://...) via native Android MediaPlayer (NuPlayer/Stagefright)
 * 3. RTMP / HTTP / HLS Streams (rtmp://, http://...m3u8)
 *
 * RTSP Pipeline Architecture & Limitations:
 * - Transport Protocol: RTP/AVP over UDP and RTP/AVP over TCP (interleaved) handled dynamically
 *   by Android NuPlayer/Stagefright RTSP demuxer.
 * - Video Codecs: H.264 (AVC Baseline, Main, High Profiles). H.265 (HEVC) supported on hardware-capable devices.
 * - Audio Codecs: AAC, AMR-NB, MP3.
 * - Failure Behavior: Connection resets, 401/404 HTTP/RTSP error codes trigger MediaPlayer.OnErrorListener.
 * - Reconnection Policy: Up to 5 retries with a 3000ms backoff interval on active hardware surfaces.
 * - Process Sandbox: Target app must possess INTERNET permission under LSPatch for external socket connectivity.
 *
 * Direct Rendering:
 * - Decoded frames are rendered directly into target Camera Surfaces intercepted by Camera1 and Camera2 hooks.
 */
object GThangVideoEngine {
    private const val TAG = "GThangVideoEngine"

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null
    private var currentSurface: Surface? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isReconnecting = false
    private var retryCount = 0
    private const val MAX_RETRIES = 5

    @Synchronized
    fun bindSurfaceAndPlay(surface: Surface, state: GThangState) {
        playToSurface(surface, state)
    }

    /**
     * Starts feeding video/stream frames to the intercepted Camera surface.
     *
     * @param surface Target Surface captured from Camera1 or Camera2 hook.
     * @param state Configuration state containing SourceType, local path, RTSP stream URL, etc.
     */
    @Synchronized
    fun playToSurface(surface: Surface, state: GThangState) {
        if (!state.isVirtualCameraEnabled) {
            Log.d(TAG, "Virtual Camera disabled in settings. Skipping feed.")
            return
        }

        currentSurface = surface
        releasePlayer()

        try {
            val mediaPlayer = MediaPlayer()
            activeMediaPlayer = mediaPlayer

            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )

            if (state.muteAudio) {
                mediaPlayer.setVolume(0f, 0f)
            } else {
                mediaPlayer.setVolume(1f, 1f)
            }

            mediaPlayer.isLooping = state.autoPlayLoop
            mediaPlayer.setSurface(surface)

            when (state.sourceType) {
                SourceType.LOCAL_VIDEO -> {
                    val videoFile = File(state.localVideoPath)
                    if (videoFile.exists() && videoFile.canRead()) {
                        Log.i(TAG, "Binding Local MP4 source: ${state.localVideoPath}")
                        mediaPlayer.setDataSource(state.localVideoPath)
                        prepareAndStartPlayer(mediaPlayer, "Local MP4")
                    } else {
                        Log.w(TAG, "Local video file not accessible: ${state.localVideoPath}. Checking fallback path.")
                        val fallback = File("/sdcard/DCIM/Camera1/virtual.mp4")
                        if (fallback.exists() && fallback.canRead()) {
                            mediaPlayer.setDataSource(fallback.absolutePath)
                            prepareAndStartPlayer(mediaPlayer, "Fallback Local MP4")
                        } else {
                            Log.e(TAG, "No video file found at ${state.localVideoPath}. Virtual feed idle.")
                            GThangHookBridge.logEvent("[Engine] Local video missing at ${state.localVideoPath}")
                        }
                    }
                }

                SourceType.RTSP_STREAM -> {
                    val rtspUrl = state.streamUrl.trim()
                    Log.i(TAG, "[RTSP_INGEST] Initializing RTSP stream connection: $rtspUrl")
                    GThangHookBridge.logEvent("[Engine] Connecting RTSP pipeline to $rtspUrl")

                    if (rtspUrl.isEmpty() || !rtspUrl.startsWith("rtsp://", ignoreCase = true)) {
                        Log.e(TAG, "[RTSP_INGEST_ERROR] Invalid RTSP URL format: '$rtspUrl'")
                        GThangHookBridge.logEvent("[Engine Error] Invalid RTSP URL: $rtspUrl")
                        return
                    }

                    // Direct Uri DataSource for native NuPlayer RTSP stack
                    val uri = Uri.parse(rtspUrl)
                    mediaPlayer.setDataSource(uri.toString())

                    mediaPlayer.setOnBufferingUpdateListener { _, percent ->
                        if (percent % 25 == 0) {
                            Log.d(TAG, "RTSP stream buffering: $percent%")
                        }
                    }

                    prepareAndStartPlayer(mediaPlayer, "RTSP Network Stream ($rtspUrl)", isNetworkStream = true, state = state)
                }

                SourceType.RTMP_STREAM -> {
                    val streamUrl = state.streamUrl.trim()
                    Log.i(TAG, "Connecting to RTMP/Network stream: $streamUrl")
                    GThangHookBridge.logEvent("[Engine] Connecting Stream pipeline to $streamUrl")
                    mediaPlayer.setDataSource(streamUrl)
                    prepareAndStartPlayer(mediaPlayer, "RTMP/Network Stream", isNetworkStream = true, state = state)
                }

                SourceType.TEST_PATTERN -> {
                    Log.i(TAG, "Test pattern requested.")
                    GThangHookBridge.logEvent("[Engine] Test Pattern mode armed.")
                }
            }

        } catch (e: Throwable) {
            Log.e(TAG, "Failed to initialize video decoder pipeline", e)
            GThangHookBridge.logEvent("[Engine Error] Decoder failed: ${e.localizedMessage}")
        }
    }

    private fun prepareAndStartPlayer(
        player: MediaPlayer,
        sourceLabel: String,
        isNetworkStream: Boolean = false,
        state: GThangState? = null
    ) {
        player.setOnPreparedListener { mp ->
            try {
                mp.start()
                retryCount = 0
                isReconnecting = false
                Log.i(TAG, "Successfully started playback for: $sourceLabel [${mp.videoWidth}x${mp.videoHeight}]")
                GThangHookBridge.logEvent("[Engine Success] Ingesting frames from $sourceLabel (${mp.videoWidth}x${mp.videoHeight})")
            } catch (e: Throwable) {
                Log.e(TAG, "Error starting MediaPlayer playback", e)
            }
        }

        player.setOnErrorListener { mp, what, extra ->
            Log.w(TAG, "MediaPlayer error occurred: what=$what, extra=$extra for $sourceLabel")
            GThangHookBridge.logEvent("[Engine Warning] Playback error: code $what / $extra")

            if (isNetworkStream && state != null && retryCount < MAX_RETRIES && !isReconnecting) {
                isReconnecting = true
                retryCount++
                Log.i(TAG, "Attempting RTSP/Network stream reconnect (attempt $retryCount/$MAX_RETRIES) in 3000ms...")
                GThangHookBridge.logEvent("[Engine] Reconnecting stream in 3s (attempt $retryCount)")
                mainHandler.postDelayed({
                    currentSurface?.let { surf ->
                        if (surf.isValid) {
                            playToSurface(surf, state)
                        }
                    }
                }, 3000)
            }
            true // Handled error
        }

        player.setOnCompletionListener {
            Log.d(TAG, "Playback completed for $sourceLabel")
            if (player.isLooping) {
                player.start()
            }
        }

        // Asynchronous preparation prevents UI / Hook thread blocking
        player.prepareAsync()
    }

    /**
     * Feeds video to a SurfaceTexture intercepted from Camera1 (setPreviewTexture).
     */
    fun playToSurfaceTexture(surfaceTexture: SurfaceTexture, state: GThangState) {
        val surface = Surface(surfaceTexture)
        playToSurface(surface, state)
    }

    /**
     * Feeds video to a SurfaceHolder intercepted from Camera1 (setPreviewDisplay).
     */
    fun playToSurfaceHolder(holder: SurfaceHolder, state: GThangState) {
        val surface = holder.surface
        if (surface != null && surface.isValid) {
            playToSurface(surface, state)
        }
    }

    /**
     * Releases active MediaPlayer and clears active surface.
     */
    @Synchronized
    fun releasePlayer() {
        try {
            activeMediaPlayer?.let {
                if (it.isPlaying) {
                    it.stop()
                }
                it.reset()
                it.release()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Error releasing MediaPlayer", e)
        } finally {
            activeMediaPlayer = null
        }
    }
}

