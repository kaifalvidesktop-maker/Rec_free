package com.kaifalvi.recfree

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Captures internal playback audio (Android 10+, AudioPlaybackCaptureConfiguration)
 * and/or microphone audio (AudioRecord), optionally mixing them via AudioMixer.
 * Emits raw PCM chunks through onPcmChunk — VideoEncoder/muxer wiring for the
 * audio track is completed in the Creator Studio / advanced export phase.
 */
class AudioCaptureManager(
    private val config: AudioConfig,
    private val onPcmChunk: (ShortArray) -> Unit
) {
    private var internalRecord: AudioRecord? = null
    private var micRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    private val bufferSize = AudioRecord.getMinBufferSize(
        config.sampleRate,
        if (config.stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(2048)

    @SuppressLint("MissingPermission") // RECORD_AUDIO is declared + requested by Settings UI before this is called
    fun start(mediaProjection: MediaProjection?) {
        if (config.mode == AudioMode.SILENT) return

        if (config.mode == AudioMode.INTERNAL_ONLY || config.mode == AudioMode.INTERNAL_PLUS_MICROPHONE) {
            requireNotNull(mediaProjection) { "MediaProjection required for internal audio capture" }
            internalRecord = buildInternalAudioRecord(mediaProjection)
            internalRecord?.startRecording()
        }

        if (config.mode == AudioMode.MICROPHONE_ONLY || config.mode == AudioMode.INTERNAL_PLUS_MICROPHONE) {
            micRecord = buildMicRecord()
            micRecord?.startRecording()
        }

        captureJob = scope.launch {
            val internalBuf = ShortArray(bufferSize)
            val micBuf = ShortArray(bufferSize)

            while (isActive) {
                when (config.mode) {
                    AudioMode.INTERNAL_ONLY -> {
                        val read = internalRecord?.read(internalBuf, 0, bufferSize) ?: 0
                        if (read > 0) onPcmChunk(internalBuf.copyOf(read))
                    }
                    AudioMode.MICROPHONE_ONLY -> {
                        val read = micRecord?.read(micBuf, 0, bufferSize) ?: 0
                        if (read > 0) onPcmChunk(micBuf.copyOf(read))
                    }
                    AudioMode.INTERNAL_PLUS_MICROPHONE -> {
                        val readInternal = internalRecord?.read(internalBuf, 0, bufferSize) ?: 0
                        val readMic = micRecord?.read(micBuf, 0, bufferSize) ?: 0
                        if (readInternal > 0 && readMic > 0) {
                            val mixed = AudioMixer.mix(
                                internalBuf.copyOf(readInternal), config.internalVolume,
                                micBuf.copyOf(readMic), config.micVolume
                            )
                            onPcmChunk(mixed)
                        }
                    }
                    AudioMode.SILENT -> { /* no-op, loop exits via stop() */ }
                }
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        internalRecord?.stop()
        internalRecord?.release()
        internalRecord = null
        micRecord?.stop()
        micRecord?.release()
        micRecord = null
    }

    private fun buildInternalAudioRecord(mediaProjection: MediaProjection): AudioRecord? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null // AudioPlaybackCapture requires API 29+

        val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(config.sampleRate)
            .setChannelMask(if (config.stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO)
            .build()

        return AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSize * 2)
            .setAudioPlaybackCaptureConfig(playbackConfig)
            .build()
    }

    private fun buildMicRecord(): AudioRecord {
        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            config.sampleRate,
            if (config.stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2
        )
    }
}
