package com.kaifalvi.recfree

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.nio.ByteBuffer

/**
 * Changes playback speed by rescaling each sample's presentation timestamp
 * — no video re-encode needed (fast, lossless for the video track).
 *
 * Honest limitation: this only rescales the VIDEO track. Audio pitch/speed
 * changes require resampling (time-stretching) to avoid a chipmunk/slurred
 * effect, which is a separate, heavier DSP step not implemented here yet —
 * for now, apply this to silent or audio-free clips, or mute audio in the
 * output (speedFactor != 1.0 drops the audio track below rather than
 * shipping a desynced one).
 */
object SpeedChangeProcessor {

    fun changeSpeed(inputPath: String, outputPath: String, speedFactor: Float) {
        require(speedFactor > 0f)

        val extractor = MediaExtractor().apply { setDataSource(inputPath) }
        val videoTrackIndex = (0 until extractor.trackCount).first { i ->
            extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        extractor.selectTrack(videoTrackIndex)
        val format = extractor.getTrackFormat(videoTrackIndex)

        val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val outTrackIndex = muxer.addTrack(format)
        muxer.start()

        val buffer = ByteBuffer.allocate(2_000_000)
        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            // Dividing by speedFactor: 2x speed -> timestamps compressed;
            // 0.5x -> timestamps stretched.
            bufferInfo.presentationTimeUs = (extractor.sampleTime / speedFactor).toLong()
            bufferInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }

        muxer.stop()
        muxer.release()
        extractor.release()
    }
}
