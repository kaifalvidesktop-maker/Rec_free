package com.kaifalvi.recfree

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest

/**
 * Implements "Recently deleted" (Part 14) using MediaStore's native trash
 * flag on Android 11+ — files are NOT permanently removed immediately.
 * Never deletes without the explicit user action that triggered this call,
 * and never claims a trashed file is permanently unrecoverable (Part 19).
 */
class RecentlyDeletedManager(private val context: Context) {

    /**
     * On Android 11+, trashing someone else's/MediaStore-owned video requires
     * user confirmation through a system dialog (RecoverableSecurityException
     * / createTrashRequest). The caller must launch the returned IntentSender
     * via an ActivityResultLauncher — this is not something we can skip.
     */
    fun moveToTrash(uri: Uri): IntentSenderRequest? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = MediaStore.createTrashRequest(
                context.contentResolver, listOf(uri), true
            )
            return IntentSenderRequest.Builder(pendingIntent.intentSender).build()
        } else {
            // Pre-Android 11: fall back to a direct delete since there is no
            // native trash API; still gated by the explicit user action that
            // called this function.
            context.contentResolver.delete(uri, null, null)
            return null
        }
    }

    fun restoreFromTrash(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, 0) }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    fun queryTrashed(): List<Uri> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()

        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val bundle = android.os.Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        val results = mutableListOf<Uri>()
        context.contentResolver.query(collection, arrayOf(MediaStore.Video.Media._ID), bundle, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            while (cursor.moveToNext()) {
                results.add(android.content.ContentUris.withAppendedId(collection, cursor.getLong(idCol)))
            }
        }
        return results
    }
}
