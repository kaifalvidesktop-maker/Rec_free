package com.kaifalvi.recfree

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaMuxer
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Implements the rolling replay buffer (Part 10) using short rotating
 * segment files rather than holding raw frames in RAM — this keeps memory
 * use bounded and predictable on low-RAM devices (Part 27).
 *
 * The VideoEncoder/RecordingEngine periodically calls rotateSegment() to
 * close the current segment and start a new one. Older segments beyond the
 * configured buffer length are deleted automatically. Nothing here writes
 * a *permanent* file until the user explicitly presses Save Replay —
 * "avoid unnecessary permanent storage writes" (Part 10).
 */
class InstantReplayManager(
    private val context: Context,
    private val bufferSeconds: Int, // 15, 30 or 60; 0 disables the feature entirely
    private val segmentSeconds: Int = 5
) {
    private val segments = ArrayDeque<File>()
    private val tempDir = File(context.cacheDir, "recfree_replay").apply { mkdirs() }

    val isEnabled: Boolean get() = bufferSeconds > 0

    private val maxSegments: Int
        get() = (bufferSeconds / segmentSeconds).coerceAtLeast(1)

    fun registerCompletedSegment(file: File) {
        if (!isEnabled) {
            file.delete() // replay is off — don't keep anything around
            return
        }
        segments.addLast(file)
        while (segments.size > maxSegments) {
            segments.pollFirst()?.delete()
        }
    }

    /**
     * Merges the currently buffered segments into one permanent MP4 under
     * Movies/RecFree/ via MediaStoreManager. Returns the resulting file, or
     * null if there was nothing buffered yet.
     */
    fun saveReplay(): File? {
        if (segments.isEmpty()) return null

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outputFile = File(tempDir, "RecFree_Replay_$timestamp.mp4")
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var videoTrackIndex = -1
        var muxerStarted = false
        var timeOffsetUs = 0L

        for (segment in segments.toList()) {
            val extractor = MediaExtractor()
            extractor.setDataSource(segment.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: continue

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)

            if (!muxerStarted) {
                videoTrackIndex = muxer.addTrack(format)
                muxer.start()
                muxerStarted = true
            }

            val buffer = java.nio.ByteBuffer.allocate(1_000_000)
            val bufferInfo = android.media.MediaCodec.BufferInfo()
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

        return if (muxerStarted) outputFile else null.also { outputFile.delete() }
    }

    fun clear() {
        segments.forEach { it.delete() }
        segments.clear()
    }
}
