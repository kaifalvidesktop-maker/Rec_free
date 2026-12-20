package com.kaifalvi.recfree

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.nio.ByteBuffer

data class MuteRange(val startMs: Long, val endMs: Long)

/**
 * Combines a video's existing track(s) with an additional user-supplied
 * audio file (voiceover or local background music, Part 15 — "from
 * user-owned local files" only, never a bundled copyrighted track).
 * Mute ranges simply skip writing samples that fall inside them.
 */
object AudioTrackMixer {

    fun addAudioTrack(
        videoPath: String,
        audioPath: String,
        outputPath: String,
        audioVolume: Float = 1.0f,
        muteRanges: List<MuteRange> = emptyList()
    ) {
        val videoExtractor = MediaExtractor().apply { setDataSource(videoPath) }
        val audioExtractor = MediaExtractor().apply { setDataSource(audioPath) }

        val videoTrack = (0 until videoExtractor.trackCount).first { i ->
            videoExtractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        val audioTrack = (0 until audioExtractor.trackCount).first { i ->
            audioExtractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        }

        videoExtractor.selectTrack(videoTrack)
        audioExtractor.selectTrack(audioTrack)

        val muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val outVideoTrack = muxer.addTrack(videoExtractor.getTrackFormat(videoTrack))
        val outAudioTrack = muxer.addTrack(audioExtractor.getTrackFormat(audioTrack))
        muxer.start()

        copyTrack(videoExtractor, muxer, outVideoTrack)
        copyTrack(audioExtractor, muxer, outAudioTrack, muteRanges)

        muxer.stop()
        muxer.release()
        videoExtractor.release()
        audioExtractor.release()

        // Note: audioVolume (gain) requires decoding to PCM, scaling samples,
        // and re-encoding — AudioMixer.mix() from Phase 4 does the scaling
        // math; wiring it into this sample-copy path is the next increment
        // once this base mux path is confirmed working on a real device.
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        outTrackIndex: Int,
        muteRanges: List<MuteRange> = emptyList()
    ) {
        val buffer = ByteBuffer.allocate(2_000_000)
        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val sampleTimeMs = extractor.sampleTime / 1000
            val isMuted = muteRanges.any { sampleTimeMs in it.startMs until it.endMs }

            if (!isMuted) {
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
            }
            extractor.advance()
        }
    }
}
