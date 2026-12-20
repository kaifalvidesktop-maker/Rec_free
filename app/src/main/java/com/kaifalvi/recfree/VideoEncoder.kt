package com.kaifalvi.recfree

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.view.Surface
import java.io.IOException

data class VideoConfig(
    val width: Int,
    val height: Int,
    val bitRate: Int = 8_000_000,
    val frameRate: Int = 30,
    val useHevc: Boolean = false
)

/**
 * Hardware-accelerated encoder wrapping MediaCodec in Surface input mode
 * (so MediaProjection can render directly into it) and MediaMuxer for MP4
 * container output.
 */
class VideoEncoder(private val config: VideoConfig, private val outputPath: String) {

    private var encoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var trackIndex = -1
    private var muxerStarted = false
    private var inputSurface: Surface? = null

    @Throws(IOException::class)
    fun prepare(): Surface {
        val mimeType = if (config.useHevc) "video/hevc" else "video/avc"
        val format = MediaFormat.createVideoFormat(mimeType, config.width, config.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, config.bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, config.frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }

        encoder = MediaCodec.createEncoderByType(mimeType).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        inputSurface = encoder!!.createInputSurface()
        encoder!!.start()

        muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        return inputSurface!!
    }

    /** Call repeatedly (e.g. from a dedicated drain thread) while recording is active. */
    fun drainEncoder(endOfStream: Boolean) {
        val codec = encoder ?: return
        if (endOfStream) {
            codec.signalEndOfInputStream()
        }

        val bufferInfo = MediaCodec.BufferInfo()
        while (true) {
            val outputBufferId = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                outputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) return else continue
                }
                outputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIndex = muxer!!.addTrack(codec.outputFormat)
                    muxer!!.start()
                    muxerStarted = true
                }
                outputBufferId >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outputBufferId)
                        ?: throw RuntimeException("Encoder output buffer $outputBufferId was null")

                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        bufferInfo.size = 0
                    }

                    if (bufferInfo.size != 0 && muxerStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer!!.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }

                    codec.releaseOutputBuffer(outputBufferId, false)

                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        return
                    }
                }
            }
        }
    }

    fun release() {
        try {
            encoder?.stop()
        } catch (_: IllegalStateException) {
            // Already stopped or never started — safe to ignore during cleanup.
        }
        encoder?.release()
        encoder = null

        if (muxerStarted) {
            try {
                muxer?.stop()
            } catch (_: IllegalStateException) {
                // Nothing was written — nothing to stop.
            }
        }
        muxer?.release()
        muxer = null
        inputSurface = null
    }
}
