package com.kaifalvi.recfree

enum class OutputContainer { MP4, WEBM }

/**
 * Honest scope note: Android's MediaMuxer only writes MP4 or WEBM
 * containers — there is no system API to produce MKV, AVI, MOV, etc.
 * "Support common formats based on device codec capabilities" (Part 18)
 * is implemented here as: remux (fast, no quality loss) when the source
 * codec is already compatible with the target container, otherwise fall
 * back to a full transcode through CropRotateProcessor's pipeline with no
 * crop/rotation applied.
 */
object VideoFormatConverter {

    fun convert(inputPath: String, outputPath: String, targetContainer: OutputContainer) {
        val canRemux = canRemuxDirectly(inputPath, targetContainer)

        if (canRemux) {
            VideoEditorEngine.merge(listOf(inputPath), outputPath) // single-file "merge" = remux copy
        } else {
            val (width, height) = readDimensions(inputPath)
            val config = VideoConfig(width = width, height = height, useHevc = false)
            // WEBM output specifically needs a VP8/VP9 encoder; most phones
            // (including the Galaxy A20 test device) only guarantee H.264
            // hardware encode, so WEBM target may fall back to whatever
            // software VP8 encoder the device exposes, if any — flagged
            // here rather than assumed to always succeed.
            CropRotateProcessor(
                inputPath = inputPath,
                outputPath = outputPath,
                crop = null,
                rotationDegrees = 0,
                outputConfig = config
            ).run()
        }
    }

    private fun readDimensions(path: String): Pair<Int, Int> {
        val extractor = android.media.MediaExtractor().apply { setDataSource(path) }
        val trackIndex = (0 until extractor.trackCount).first { i ->
            extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }
        val format = extractor.getTrackFormat(trackIndex)
        val width = format.getInteger(android.media.MediaFormat.KEY_WIDTH)
        val height = format.getInteger(android.media.MediaFormat.KEY_HEIGHT)
        extractor.release()
        return width to height
    }

    private fun canRemuxDirectly(inputPath: String, target: OutputContainer): Boolean {
        val extractor = android.media.MediaExtractor().apply { setDataSource(inputPath) }
        val mime = (0 until extractor.trackCount)
            .map { extractor.getTrackFormat(it) }
            .firstOrNull { it.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true }
            ?.getString(android.media.MediaFormat.KEY_MIME)
        extractor.release()

        return when (target) {
            OutputContainer.MP4 -> mime == "video/avc" || mime == "video/hevc"
            OutputContainer.WEBM -> mime == "video/x-vnd.on2.vp8" || mime == "video/x-vnd.on2.vp9"
        }
    }
}
