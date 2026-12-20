package com.kaifalvi.recfree

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Trim/split/merge operate directly on encoded samples (MediaExtractor ->
 * MediaMuxer, no decode/encode round-trip) — fast, lossless, and avoids
 * loading whole files into RAM (Part 15). Crop/rotate/speed/text, which DO
 * need pixel-level changes, go through VideoTranscoder instead.
 */
object VideoEditorEngine {

    /** Keeps only [startMs, endMs) of the source file. */
    fun trim(inputPath: String, outputPath: String, startMs: Long, endMs: Long) {
        copySampleRange(inputPath, outputPath, startMs * 1000, endMs * 1000)
    }

    /** Produces two files: [0, atMs) and [atMs, end). */
    fun split(inputPath: String, outputDir: File, atMs: Long): Pair<File, File> {
        val duration = MediaExtractor().apply { setDataSource(inputPath) }.let { ext ->
            val trackFormat = (0 until ext.trackCount).map { ext.getTrackFormat(it) }
                .first { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
            val d = trackFormat.getLong(MediaFormat.KEY_DURATION) / 1000 // to ms
            ext.release()
            d
        }
        val first = File(outputDir, "split_part1.mp4")
        val second = File(outputDir, "split_part2.mp4")
        trim(inputPath, first.absolutePath, 0, atMs)
        trim(inputPath, second.absolutePath, atMs, duration)
        return first to second
    }

    /**
     * Concatenates clips that share codec, resolution and frame rate (the
     * common case for clips recorded by RecFree itself). Mixed-source
     * merging across different encodings would require a transcode pass
     * first — not attempted here to avoid silently producing a broken file.
     */
    fun merge(inputPaths: List<String>, outputPath: String) {
        require(inputPaths.isNotEmpty())
        val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var muxerStarted = false
        var timeOffsetUs = 0L
        val buffer = ByteBuffer.allocate(2_000_000)
        val bufferInfo = MediaCodec.BufferInfo()

        for (path in inputPaths) {
            val extractor = MediaExtractor().apply { setDataSource(path) }
            val trackIndex = (0 until extractor.trackCount).first { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            }
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)

            if (!muxerStarted) {
                videoTrackIndex = muxer.addTrack(format)
                muxer.start()
                muxerStarted = true
            }

            var segmentMaxTimeUs = 0L
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime + timeOffsetUs
                bufferInfo.flags = extractor.sampleFlags
                segmentMaxTimeUs = maxOf(segmentMaxTimeUs, bufferInfo.presentationTimeUs)
                muxer.writeSampleData(videoTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }
            timeOffsetUs = segmentMaxTimeUs + 1
            extractor.release()
        }

        muxer.stop()
        muxer.release()
    }

    private fun copySampleRange(inputPath: String, outputPath: String, startUs: Long, endUs: Long) {
        val extractor = MediaExtractor().apply { setDataSource(inputPath) }
        val trackIndex = (0 until extractor.trackCount).first { i ->
            extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        extractor.selectTrack(trackIndex)
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val format = extractor.getTrackFormat(trackIndex)
        val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val outTrackIndex = muxer.addTrack(format)
        muxer.start()

        val buffer = ByteBuffer.allocate(2_000_000)
        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            val sampleTime = extractor.sampleTime
            if (sampleTime < 0 || sampleTime > endUs) break

            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = sampleTime - startUs
            bufferInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }

        muxer.stop()
        muxer.release()
        extractor.release()
    }
}
