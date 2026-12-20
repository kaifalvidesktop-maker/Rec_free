package com.kaifalvi.recfree

data class AspectRatio(val widthRatio: Int, val heightRatio: Int) {
    val value: Float get() = widthRatio.toFloat() / heightRatio
}

data class SafeZone(val topPercent: Float, val bottomPercent: Float, val sidePercent: Float)

data class SocialPreset(
    val platform: String,
    val label: String,
    val aspectRatio: AspectRatio,
    val targetHeight: Int,
    val bitRate: Int,
    val safeZone: SafeZone? = null
)

/** Part 16 — export presets only; RecFree never claims direct upload to any platform. */
object SocialExportPresets {
    val YOUTUBE_LANDSCAPE = SocialPreset("YouTube", "Landscape 16:9", AspectRatio(16, 9), 1080, 10_000_000)
    val YOUTUBE_SHORTS = SocialPreset("YouTube", "Shorts 9:16", AspectRatio(9, 16), 1920, 8_000_000)
    val INSTAGRAM_REELS = SocialPreset("Instagram", "Reels 9:16", AspectRatio(9, 16), 1920, 8_000_000, SafeZone(0.12f, 0.18f, 0.06f))
    val INSTAGRAM_SQUARE = SocialPreset("Instagram", "Square 1:1", AspectRatio(1, 1), 1080, 6_000_000)
    val INSTAGRAM_PORTRAIT = SocialPreset("Instagram", "Portrait 4:5", AspectRatio(4, 5), 1350, 7_000_000)
    val FACEBOOK_VERTICAL = SocialPreset("Facebook", "Vertical 9:16", AspectRatio(9, 16), 1920, 8_000_000)
    val FACEBOOK_LANDSCAPE = SocialPreset("Facebook", "Landscape 16:9", AspectRatio(16, 9), 1080, 8_000_000)
    val X_LANDSCAPE = SocialPreset("X", "Landscape", AspectRatio(16, 9), 720, 5_000_000)
    val X_PORTRAIT = SocialPreset("X", "Portrait", AspectRatio(9, 16), 1280, 5_000_000)
    val REDDIT_LANDSCAPE = SocialPreset("Reddit", "Landscape", AspectRatio(16, 9), 720, 4_000_000)
    val REDDIT_VERTICAL = SocialPreset("Reddit", "Vertical", AspectRatio(9, 16), 1280, 4_000_000)

    fun all(): List<SocialPreset> = listOf(
        YOUTUBE_LANDSCAPE, YOUTUBE_SHORTS,
        INSTAGRAM_REELS, INSTAGRAM_SQUARE, INSTAGRAM_PORTRAIT,
        FACEBOOK_VERTICAL, FACEBOOK_LANDSCAPE,
        X_LANDSCAPE, X_PORTRAIT,
        REDDIT_LANDSCAPE, REDDIT_VERTICAL
    )
}
