package com.kaifalvi.recfree

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size

/**
 * Memory-cached thumbnail loader. Uses MediaStore's built-in thumbnail
 * loader on Android 10+ (fast, no manual MediaMetadataRetriever decode
 * needed) to keep Library scrolling smooth on low-RAM devices like the
 * Galaxy A20 (Part 27).
 */
class ThumbnailProvider(private val context: Context) {

    private val cache = object : LruCache<Uri, Bitmap>(MAX_CACHE_ENTRIES) {}

    fun load(uri: Uri): Bitmap? {
        cache.get(uri)?.let { return it }

        val bitmap = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    ContentUriUtils.extractId(uri),
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null
                )
            }
        } catch (_: Exception) {
            null
        }

        bitmap?.let { cache.put(uri, it) }
        return bitmap
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 60
    }
}

private object ContentUriUtils {
    fun extractId(uri: Uri): Long = uri.lastPathSegment?.toLongOrNull() ?: -1L
}
