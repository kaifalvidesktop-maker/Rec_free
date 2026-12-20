package com.kaifalvi.recfree

import android.media.MediaExtractor
import android.media.MediaFormat

/**
 * Resolves a SocialPreset into a concrete crop + output size, then reuses
 * CropRotateProcessor's pipeline. Safe-zone guides are informational only
 * (shown in the preview UI before export) — they are never burned into the
 * exported video, since the platform's own UI position can shift.
 */
class SocialExportProcessor(
    private val inputPath: String,
    private val outputPath: String,
    private val preset: SocialPreset
) {
    fun run() {
        val (sourceWidth, sourceHeight) = readVideoDimensions(inputPath)
        val targetRatio = preset.aspectRatio.value
        val sourceRatio = sourceWidth.toFloat() / sourceHeight

        val crop = if (sourceRatio > targetRatio) {
            // Source is wider than target: crop left/right.
            val targetWidth = (sourceHeight * targetRatio).toInt()
            val excess = sourceWidth - targetWidth
            CropRect(excess / 2, 0, sourceWidth - excess / 2, sourceHeight)
        } else {
            // Source is taller than target: crop top/bottom.
            val targetHeight = (sourceWidth / targetRatio).toInt()
            val excess = sourceHeight - targetHeight
            CropRect(0, excess / 2, sourceWidth, sourceHeight - excess / 2)
        }

        val outputWidth = (preset.targetHeight * targetRatio).toInt()
        val outputConfig = VideoConfig(
            width = outputWidth,
            height = preset.targetHeight,
            bitRate = preset.bitRate
        )

        CropRotateProcessor(
            inputPath = inputPath,
            outputPath = outputPath,
            crop = crop,
            rotationDegrees = 0,
            outputConfig = outputConfig
        ).run()
    }

    private fun readVideoDimensions(path: String): Pair<Int, Int> {
        val extractor = MediaExtractor().apply { setDataSource(path) }
        val trackIndex = (0 until extractor.trackCount).first { i ->
            extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        val format = extractor.getTrackFormat(trackIndex)
        val width = format.getInteger(MediaFormat.KEY_WIDTH)
        val height = format.getInteger(MediaFormat.KEY_HEIGHT)
        extractor.release()
        return width to height
    }
}
