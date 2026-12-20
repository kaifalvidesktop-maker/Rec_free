package com.kaifalvi.recfree

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Environment
import android.os.StatFs

data class RecommendedProfile(
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitRate: Int,
    val lowResourceMode: Boolean,
    val availableStorageBytes: Long,
    val availableMemoryBytes: Long,
    val warnings: List<String>
)

/**
 * Inspects storage, memory and encoder capability BEFORE recording starts
 * and recommends a stable profile (Part 9). Never reports device
 * temperature or system-wide FPS — Android does not expose either reliably
 * to third-party apps, so we do not pretend otherwise.
 */
object PerformanceGuard {

    fun inspect(context: Context, targetWidth: Int, targetHeight: Int): RecommendedProfile {
        val warnings = mutableListOf<String>()

        val statFs = StatFs(Environment.getDataDirectory().path)
        val availableStorage = statFs.availableBytes
        if (availableStorage < MIN_STORAGE_BYTES) {
            warnings += "Low storage: recording may stop early."
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val lowMemory = memInfo.lowMemory || memInfo.availMem < MIN_MEMORY_BYTES

        val hardwareEncoderAvailable = hasHardwareEncoder("video/avc")
        if (!hardwareEncoderAvailable) {
            warnings += "No hardware H.264 encoder found; falling back to software encoding may increase CPU load."
        }

        val lowResource = lowMemory || !hardwareEncoderAvailable
        val recommendedHeight = if (lowResource) minOf(targetHeight, 480) else targetHeight
        val recommendedWidth = if (lowResource) (targetWidth * recommendedHeight / targetHeight) else targetWidth
        val recommendedFps = if (lowResource) 30 else 60
        val recommendedBitrate = if (lowResource) 4_000_000 else 10_000_000

        if (lowResource) {
            warnings += "Low-resource mode recommended for stable recording on this device."
        }

        return RecommendedProfile(
            width = recommendedWidth,
            height = recommendedHeight,
            frameRate = recommendedFps,
            bitRate = recommendedBitrate,
            lowResourceMode = lowResource,
            availableStorageBytes = availableStorage,
            availableMemoryBytes = memInfo.availMem,
            warnings = warnings
        )
    }

    private fun hasHardwareEncoder(mimeType: String): Boolean {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        return codecList.codecInfos.any { info ->
            info.isEncoder &&
                info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) } &&
                isLikelyHardware(info)
        }
    }

    private fun isLikelyHardware(info: MediaCodecInfo): Boolean {
        // Android does not expose a direct "is hardware" boolean pre-API 29;
        // OMX.google.* names are the known software fallback implementations.
        return !info.name.startsWith("OMX.google", ignoreCase = true)
    }

    private const val MIN_STORAGE_BYTES = 300L * 1024 * 1024 // 300 MB
    private const val MIN_MEMORY_BYTES = 150L * 1024 * 1024 // 150 MB
}
