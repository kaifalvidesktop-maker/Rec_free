package com.kaifalvi.recfree

import android.content.Context
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HealthStatus(
    val currentFps: Int = 0,
    val targetFps: Int = 30,
    val droppedFrames: Long = 0,
    val currentBitrate: Int = 0,
    val resolution: String = "",
    val audioOk: Boolean = true,
    val durationSeconds: Long = 0,
    val fileSizeBytes: Long = 0,
    val availableStorageBytes: Long = 0,
    val warnings: List<String> = emptyList()
)

/**
 * Lightweight polling monitor (Part 12). Deliberately avoids any heavy
 * per-frame instrumentation so it does not itself affect recording
 * performance — it only reads cheap system counters on an interval.
 */
class RecordingHealthMonitor(
    private val context: Context,
    private val targetFps: Int,
    private val resolutionLabel: String,
    private val outputFileProvider: () -> java.io.File?
) {
    private var frameCounter = 0L
    private var droppedCounter = 0L
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private var job: Job? = null

    private val _status = MutableStateFlow(HealthStatus(targetFps = targetFps, resolution = resolutionLabel))
    val status: StateFlow<HealthStatus> = _status

    fun onFrameEncoded() {
        frameCounter++
    }

    fun onFrameDropped() {
        droppedCounter++
    }

    fun start() {
        job = scope.launch {
            var elapsed = 0L
            var lastFrameCount = 0L
            while (isActive) {
                delay(1000)
                elapsed++
                val fpsThisSecond = frameCounter - lastFrameCount
                lastFrameCount = frameCounter

                val file = outputFileProvider()
                val sizeBytes = file?.length() ?: 0L
                val availableStorage = StatFs(Environment.getDataDirectory().path).availableBytes

                val warnings = mutableListOf<String>()
                if (availableStorage < 200L * 1024 * 1024) warnings += "Low storage"
                if (fpsThisSecond < targetFps / 2) warnings += "Excessive frame drops"

                _status.update {
                    it.copy(
                        currentFps = fpsThisSecond.toInt(),
                        droppedFrames = droppedCounter,
                        durationSeconds = elapsed,
                        fileSizeBytes = sizeBytes,
                        availableStorageBytes = availableStorage,
                        warnings = warnings
                    )
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        frameCounter = 0
        droppedCounter = 0
    }
}
