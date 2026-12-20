package com.kaifalvi.recfree

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

/**
 * Moves a completed recording from private app storage into the public
 * Movies/RecFree/ collection via MediaStore, so it is visible in the
 * Android Gallery — never kept only in private app storage (Part 14).
 */
object MediaStoreManager {

    fun publishRecording(context: Context, tempFile: File): android.net.Uri? {
        if (!tempFile.exists()) return null

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, tempFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/RecFree")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null

        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(tempFile).use { input ->
                input.copyTo(out)
            }
        }

        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)

        // Temp copy in app-private storage is no longer needed.
        tempFile.delete()

        return uri
    }
}
