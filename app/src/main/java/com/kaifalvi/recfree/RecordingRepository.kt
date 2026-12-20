package com.kaifalvi.recfree

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/**
 * Single source of truth for the Library screen. Reads from MediaStore —
 * recordings live in the public Movies/RecFree/ collection (Part 14), never
 * only in private app storage, so they always show up in the Gallery too.
 */
class RecordingRepository(private val context: Context) {

    private val favoritesPrefs = context.getSharedPreferences(FAVORITES_PREFS, Context.MODE_PRIVATE)

    fun queryAll(): List<RecordingItem> {
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.RELATIVE_PATH
        )
        val selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%Movies/RecFree%")

        val results = mutableListOf<RecordingItem>()
        context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                val name = cursor.getString(nameCol)
                results.add(
                    RecordingItem(
                        uri = uri,
                        displayName = name,
                        durationMs = cursor.getLong(durationCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedSeconds = cursor.getLong(dateCol),
                        width = cursor.getInt(widthCol),
                        height = cursor.getInt(heightCol),
                        isFavorite = favoritesPrefs.getBoolean(name, false)
                    )
                )
            }
        }
        return results
    }

    fun setFavorite(item: RecordingItem, favorite: Boolean) {
        favoritesPrefs.edit().putBoolean(item.displayName, favorite).apply()
    }

    fun rename(item: RecordingItem, newDisplayName: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, newDisplayName)
        }
        val rows = context.contentResolver.update(item.uri, values, null, null)
        return rows > 0
    }

    /** Hands off to RecentlyDeletedManager so the item is soft-deleted, not wiped. */
    fun delete(item: RecordingItem) {
        RecentlyDeletedManager(context).moveToTrash(item.uri)
    }

    companion object {
        private const val FAVORITES_PREFS = "recfree_favorites"
    }
}
