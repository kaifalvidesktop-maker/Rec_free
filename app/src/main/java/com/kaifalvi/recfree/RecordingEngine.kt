package com.kaifalvi.recfree

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecordingState { IDLE, RECORDING, PAUSED, STOPPED }

data class EngineStatus(
    val state: RecordingState = RecordingState.IDLE,
    val outputFile: String? = null,
    val elapsedSeconds: Long = 0L
)

/**
 * Core recording orchestrator. UI-independent (per Part 25: "keep the
 * recording engine independent of UI components"). RecordingService owns
 * the lifecycle of this class.
 */
class RecordingEngine(private val context: Context) {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoder: VideoEncoder? = null
    private var audioCaptureManager: AudioCaptureManager? = null
    private var drainJob: Job? = null
    private var timerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    private val _status = MutableStateFlow(EngineStatus())
    val status: StateFlow<EngineStatus> = _status

    fun start(
        projection: MediaProjection,
        config: VideoConfig? = null,
        audioConfig: AudioConfig = AudioConfig(mode = AudioMode.SILENT)
    ) {
        if (_status.value.state == RecordingState.RECORDING) return

        mediaProjection = projection
        val metrics = screenMetrics()
        val resolvedConfig = config ?: VideoConfig(
            width = metrics.widthPixels,
            height = metrics.heightPixels
        )

        val outputFile = generateOutputFile()
        val videoEncoder = VideoEncoder(resolvedConfig, outputFile.absolutePath)
        encoder = videoEncoder

        val surface = videoEncoder.prepare()

        virtualDisplay = projection.createVirtualDisplay(
            "RecFreeCapture",
            resolvedConfig.width,
            resolvedConfig.height,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface,
            null,
            null
        )

        drainJob = scope.launch {
            while (isActive && _status.value.state != RecordingState.STOPPED) {
                videoEncoder.drainEncoder(endOfStream = false)
            }
        }

        if (audioConfig.mode != AudioMode.SILENT) {
            audioCaptureManager = AudioCaptureManager(audioConfig) { pcmChunk ->
                // Phase 7 (Creator Studio) wires this into the muxer's audio
                // track; for now chunks are available for live-level metering.
                onAudioChunk?.invoke(pcmChunk)
            }.also { it.start(projection) }
        }

        startTimer()

        _status.update {
            it.copy(state = RecordingState.RECORDING, outputFile = outputFile.absolutePath, elapsedSeconds = 0L)
        }
    }

    /** Optional hook for UI-level audio level meters (Part 8: "audio input monitoring"). */
    var onAudioChunk: ((ShortArray) -> Unit)? = null

    fun pause() {
        if (_status.value.state == RecordingState.RECORDING) {
            _status.update { it.copy(state = RecordingState.PAUSED) }
            timerJob?.cancel()
        }
    }

    fun resume() {
        if (_status.value.state == RecordingState.PAUSED) {
            _status.update { it.copy(state = RecordingState.RECORDING) }
            startTimer()
        }
    }

    fun stop(): String? {
        val finalPath = _status.value.outputFile
        _status.update { it.copy(state = RecordingState.STOPPED) }

        encoder?.drainEncoder(endOfStream = true)
        timerJob?.cancel()
        drainJob?.cancel()

        audioCaptureManager?.stop()
        audioCaptureManager = null

        virtualDisplay?.release()
        virtualDisplay = null

        encoder?.release()
        encoder = null

        // Stopping the session discards the MediaProjection token. The next
        // recording MUST request a fresh consent dialog — we never cache or
        // reuse this across sessions.
        mediaProjection?.stop()
        mediaProjection = null

        _status.update { EngineStatus(state = RecordingState.IDLE) }
        return finalPath
    }

    private fun startTimer() {
        timerJob = scope.launch {
            while (isActive && _status.value.state == RecordingState.RECORDING) {
                kotlinx.coroutines.delay(1000)
                _status.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun screenMetrics(): DisplayMetrics {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    private fun generateOutputFile(): File {
        val dir = File(context.getExternalFilesDir(null), "RecFreeTemp").apply { mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir, "RecFree_$timestamp.mp4")
    }
}
