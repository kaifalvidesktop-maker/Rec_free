package com.kaifalvi.recfree

/** Part 8: the four supported audio capture modes. */
enum class AudioMode {
    INTERNAL_ONLY,
    MICROPHONE_ONLY,
    INTERNAL_PLUS_MICROPHONE,
    SILENT
}

data class AudioConfig(
    val mode: AudioMode = AudioMode.SILENT,
    val sampleRate: Int = 44_100,
    val stereo: Boolean = true,
    val micVolume: Float = 1.0f,
    val internalVolume: Float = 1.0f
)
