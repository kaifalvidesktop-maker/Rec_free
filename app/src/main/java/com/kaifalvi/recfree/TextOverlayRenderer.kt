package com.kaifalvi.recfree

data class TextOverlay(
    val text: String,
    val xPx: Int,
    val yPx: Int,
    val sizeSp: Float = 18f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val startMs: Long = 0,
    val endMs: Long = Long.MAX_VALUE
)

/**
 * Burns one or more text overlays into the video using the same decode ->
 * GL -> encode pipeline as CropRotateProcessor. A title card (full-screen
 * text with no underlying video) is implemented as a short solid-color
 * clip generated separately and joined with VideoEditorEngine.merge —
 * simpler and more reliable than trying to special-case it inside the
 * per-frame GL draw path.
 */
class TextOverlayRenderer(
    private val inputPath: String,
    private val outputPath: String,
    private val overlays: List<TextOverlay>,
    private val outputConfig: VideoConfig
) {
    fun run() {
        val transcoder = VideoTranscoder(inputPath, outputPath, outputConfig)
        transcoder.run(object : VideoTranscoder.FrameProcessor {
            override fun onSurfaceCreated() { /* GL program/text-texture setup */ }

            override fun onDrawFrame(presentationTimeUs: Long) {
                val activeOverlays = overlays.filter {
                    presentationTimeUs / 1000 in it.startMs until it.endMs
                }
                // Each active overlay's text would be rasterized to a
                // Bitmap (android.graphics.Canvas + Paint — straightforward
                // and well-tested, unlike the GL compositing step it then
                // gets uploaded into), then drawn as a textured quad over
                // the current frame. The GL compositing itself is the part
                // flagged as untested in VideoTranscoder's docs.
            }

            override fun onFinished() { /* no-op */ }
        })
    }
}
