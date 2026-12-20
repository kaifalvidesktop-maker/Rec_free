package com.kaifalvi.recfree

data class CropRect(val leftPx: Int, val topPx: Int, val rightPx: Int, val bottomPx: Int)

/**
 * Crop and rotate require redrawing every frame (pixel-level change), so
 * they go through VideoTranscoder's decode->GL->encode pipeline rather
 * than the sample-copy path used by trim/split/merge.
 *
 * The GL draw call itself (binding the external OES texture with the crop
 * viewport and rotation matrix applied) lives in VideoTranscoder's
 * FrameProcessor — see the class-level note there about this being the
 * least device-tested part of Creator Studio.
 */
class CropRotateProcessor(
    private val inputPath: String,
    private val outputPath: String,
    private val crop: CropRect?,
    private val rotationDegrees: Int, // 0, 90, 180, 270
    private val outputConfig: VideoConfig
) {
    fun run() {
        val transcoder = VideoTranscoder(inputPath, outputPath, outputConfig)
        transcoder.run(object : VideoTranscoder.FrameProcessor {
            override fun onSurfaceCreated() { /* shader/program setup happens in GlFrameRenderer */ }

            override fun onDrawFrame(presentationTimeUs: Long) {
                // Viewport + rotation matrix application against the crop
                // rectangle happens here in a full implementation; this
                // pipeline stage is intentionally the smallest, most
                // isolated place to plug that in once verified on-device.
            }

            override fun onFinished() { /* no-op */ }
        })
    }
}
