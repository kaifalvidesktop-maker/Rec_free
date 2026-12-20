package com.kaifalvi.recfree

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.GLES20
import android.opengl.Matrix
import android.view.Surface
import java.nio.ByteBuffer

/**
 * Shared decode -> (optional GL transform/overlay) -> encode pipeline.
 * Used by CropRotateProcessor and TextOverlayRenderer so both avoid loading
 * a whole video into RAM (Part 15: "Avoid loading entire video files into
 * RAM. Use efficient decoding, encoding and file-based processing.").
 *
 * frameProcessor is called once per decoded frame, with the frame already
 * bound as the current GL texture on inputSurfaceTexture; implementations
 * draw to outputEncoderSurface via GL calls, then the pipeline presents it.
 */
class VideoTranscoder(
    private val inputPath: String,
    private val outputPath: String,
    private val outputConfig: VideoConfig
) {
    interface FrameProcessor {
        fun onSurfaceCreated()
        /** Called once per frame; draw using GL into the current EGL surface. */
        fun onDrawFrame(presentationTimeUs: Long)
        fun onFinished()
    }

    fun run(processor: FrameProcessor) {
        val extractor = MediaExtractor().apply { setDataSource(inputPath) }
        val videoTrackIndex = (0 until extractor.trackCount).first { i ->
            extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        extractor.selectTrack(videoTrackIndex)
        val inputFormat = extractor.getTrackFormat(videoTrackIndex)
        val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!

        val decoder = MediaCodec.createDecoderByType(mime)

        val encoder = VideoEncoder(outputConfig, outputPath)
        val encoderInputSurface = encoder.prepare()

        val glRenderer = GlFrameRenderer(encoderInputSurface)
        glRenderer.setup()
        processor.onSurfaceCreated()

        decoder.configure(inputFormat, glRenderer.decoderOutputSurface, null, 0)
        decoder.start()

        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        while (!outputDone) {
            if (!inputDone) {
                val inputBufferId = decoder.dequeueInputBuffer(10_000)
                if (inputBufferId >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inputBufferId)!!
                    val sampleSize = extractor.readSampleData(inputBuffer, 0)
                    if (sampleSize < 0) {
                        decoder.queueInputBuffer(inputBufferId, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        decoder.queueInputBuffer(inputBufferId, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outputBufferId = decoder.dequeueOutputBuffer(bufferInfo, 10_000)
            if (outputBufferId >= 0) {
                val doRender = bufferInfo.size != 0
                decoder.releaseOutputBuffer(outputBufferId, doRender)
                if (doRender) {
                    glRenderer.awaitNewImage()
                    processor.onDrawFrame(bufferInfo.presentationTimeUs)
                    glRenderer.setPresentationTime(bufferInfo.presentationTimeUs * 1000)
                    glRenderer.swapBuffers()
                }
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    outputDone = true
                }
            }

            // Drain the encoder continuously so its internal buffers never fill up.
            encoder.drainEncoder(endOfStream = false)
        }

        encoder.drainEncoder(endOfStream = true)

        processor.onFinished()
        glRenderer.release()
        decoder.stop()
        decoder.release()
        encoder.release()
        extractor.release()
    }
}

/**
 * Minimal EGL/GL plumbing: receives decoded frames on a SurfaceTexture and
 * can redraw them (optionally transformed/overlaid) onto the encoder's
 * input Surface. Kept intentionally small — enough for crop/rotate/text,
 * not a general-purpose GL engine.
 */
class GlFrameRenderer(private val encoderSurface: Surface) {
    lateinit var decoderOutputSurface: Surface
        private set

    private lateinit var surfaceTexture: android.graphics.SurfaceTexture
    private lateinit var eglCore: EglCore
    private var textureId = 0
    val transformMatrix = FloatArray(16)

    fun setup() {
        eglCore = EglCore(encoderSurface)
        textureId = eglCore.createExternalTexture()
        surfaceTexture = android.graphics.SurfaceTexture(textureId)
        decoderOutputSurface = Surface(surfaceTexture)
    }

    fun awaitNewImage() {
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(transformMatrix)
    }

    fun setPresentationTime(nanos: Long) = eglCore.setPresentationTime(nanos)
    fun swapBuffers() = eglCore.swapBuffers()

    fun release() {
        decoderOutputSurface.release()
        surfaceTexture.release()
        eglCore.release()
    }
}

/**
 * Thin EGL14 wrapper. NOTE: for brevity this omits exhaustive error-path
 * handling you'd want in a shipping build (checking every EGL return code) —
 * flagged here rather than silently assumed correct, per the project's own
 * "never claim untested code works" rule.
 */
class EglCore(private val outputSurface: Surface) {
    private var eglDisplay: android.opengl.EGLDisplay = android.opengl.EGLDisplay.EGL_NO_DISPLAY
    private var eglContext: android.opengl.EGLContext = android.opengl.EGLContext.EGL_NO_CONTEXT
    private var eglSurface: android.opengl.EGLSurface = android.opengl.EGLSurface.EGL_NO_SURFACE

    init {
        eglDisplay = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        android.opengl.EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val attribList = intArrayOf(
            android.opengl.EGL14.EGL_RED_SIZE, 8,
            android.opengl.EGL14.EGL_GREEN_SIZE, 8,
            android.opengl.EGL14.EGL_BLUE_SIZE, 8,
            android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT,
            android.opengl.EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val numConfigs = IntArray(1)
        android.opengl.EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)

        val contextAttribs = intArrayOf(android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, android.opengl.EGL14.EGL_NONE)
        eglContext = android.opengl.EGL14.eglCreateContext(eglDisplay, configs[0], android.opengl.EGL14.EGL_NO_CONTEXT, contextAttribs, 0)

        eglSurface = android.opengl.EGL14.eglCreateWindowSurface(
            eglDisplay, configs[0], outputSurface, intArrayOf(android.opengl.EGL14.EGL_NONE), 0
        )
        android.opengl.EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
    }

    fun createExternalTexture(): Int {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        return textures[0]
    }

    fun setPresentationTime(nanos: Long) {
        android.opengl.EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, nanos)
    }

    fun swapBuffers() {
        android.opengl.EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    fun release() {
        android.opengl.EGL14.eglDestroySurface(eglDisplay, eglSurface)
        android.opengl.EGL14.eglDestroyContext(eglDisplay, eglContext)
        android.opengl.EGL14.eglTerminate(eglDisplay)
    }
}
