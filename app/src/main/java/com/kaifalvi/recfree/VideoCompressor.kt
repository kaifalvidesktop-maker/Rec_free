package com.kaifalvi.recfree

import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File

enum class CompressionLevel(val bitRateFactor: Float, val maxHeight: Int) {
    LIGHT(0.7f, Int.MAX_VALUE),
    MEDIUM(0.45f, 720),
    HEAVY(0.25f, 480)
}

/**
 * Re-encodes a video at a reduced bitrate/resolution. Reuses the same
 * CropRotateProcessor/VideoTranscoder pipeline with crop = null (no
 * cropping, just a straight re-encode at new target dimensions).
 */
object VideoCompressor {

    fun compress(inputPath: String, outputPath: String, level: CompressionLevel) {
        val (width, height) = readDimensions(inputPath)
        val originalBitrate = estimateBitrate(inputPath)

        val scale = if (height > level.maxHeight) level.maxHeight.toFloat() / height else 1f
        val targetWidth = (width * scale).toInt().coerceAtLeast(2) / 2 * 2 // keep even dimensions
        val targetHeight = (height * scale).toInt().coerceAtLeast(2) / 2 * 2

        val config = VideoConfig(
            width = targetWidth,
            height = targetHeight,
            bitRate = (originalBitrate * level.bitRateFactor).toInt().coerceAtLeast(500_000)
        )

        CropRotateProcessor(
            inputPath = inputPath,
            outputPath = outputPath,
            crop = null,
            rotationDegrees = 0,
            outputConfig = config
        ).run()
    }

    fun compressBatch(inputPaths: List<String>, outputDir: File, level: CompressionLevel): List<File> {
        return inputPaths.map { path ->
            val outFile = File(outputDir, "compressed_${File(path).name}")
            compress(path, outFile.absolutePath, level)
            outFile
        }
    }

    private fun readDimensions(path: String): Pair<Int, Int> {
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

    private fun estimateBitrate(path: String): Int {
        val file = File(path)
        val retriever = android.media.MediaMetadataRetriever().apply { setDataSource(path) }
        val durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1L
        retriever.release()
        val durationSeconds = (durationMs / 1000).coerceAtLeast(1)
        return ((file.length() * 8) / durationSeconds).toInt()
    }
}
