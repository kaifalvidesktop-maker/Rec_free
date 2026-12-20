package com.kaifalvi.recfree

data class GamingPreset(
    val name: String = "Balanced",
    val videoConfig: VideoConfig,
    val lowResourceMode: Boolean = false,
    val instantReplaySeconds: Int = 0, // 0 = disabled, OFF by default per Part 10
    val showHud: Boolean = true,
    val touchIndicatorsEnabled: Boolean = false,
    val facecamEnabled: Boolean = false
)

object GamingPresets {
    fun defaultFor(recommended: RecommendedProfile): GamingPreset = GamingPreset(
        name = if (recommended.lowResourceMode) "Low Resource" else "Balanced",
        videoConfig = VideoConfig(
            width = recommended.width,
            height = recommended.height,
            bitRate = recommended.bitRate,
            frameRate = recommended.frameRate
        ),
        lowResourceMode = recommended.lowResourceMode
    )
}
