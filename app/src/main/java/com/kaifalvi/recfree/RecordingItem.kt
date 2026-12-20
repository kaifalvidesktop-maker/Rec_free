package com.kaifalvi.recfree

import android.net.Uri

data class RecordingItem(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val width: Int,
    val height: Int,
    val isFavorite: Boolean = false
)

enum class LibrarySortOrder { NEWEST_FIRST, OLDEST_FIRST, LARGEST_FIRST, SMALLEST_FIRST }
