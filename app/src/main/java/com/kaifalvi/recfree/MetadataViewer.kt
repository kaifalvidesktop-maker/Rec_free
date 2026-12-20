package com.kaifalvi.recfree

import android.media.MediaMetadataRetriever
import java.io.File

data class VideoMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val bitRateBps: Int,
    val frameRate: Float?,
    val fileSizeBytes: Long,
    val mimeType: String?
)

object MetadataViewer {

    fun read(path: String): VideoMetadata {
        val retriever = MediaMetadataRetriever().apply { setDataSource(path) }

        fun metaInt(key: Int): Int =
            retriever.extractMetadata(key)?.toIntOrNull() ?: 0

        fun metaLong(key: Int): Long =
            retriever.extractMetadata(key)?.toLongOrNull() ?: 0L

        val frameRate = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
        } else null

        val metadata = VideoMetadata(
            durationMs = metaLong(MediaMetadataRetriever.METADATA_KEY_DURATION),
            width = metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
            height = metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),
            rotationDegrees = metaInt(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION),
            bitRateBps = metaInt(MediaMetadataRetriever.METADATA_KEY_BITRATE),
            frameRate = frameRate,
            fileSizeBytes = File(path).length(),
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        )

        retriever.release()
        return metadata
    }
}
