package com.kaifalvi.recfree

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class Bookmark(val recordingId: String, val timestampMs: Long, val label: String = "")

/**
 * In-memory + lightweight persisted bookmark list for the CURRENT recording
 * session (Part 11). Adding a bookmark is a pure state update — it never
 * pauses or otherwise interrupts the active recording.
 */
class BookmarkManager {

    private val _bookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks

    fun addBookmark(recordingId: String, elapsedMs: Long, label: String = "") {
        _bookmarks.update { it + Bookmark(recordingId, elapsedMs, label) }
    }

    fun bookmarksFor(recordingId: String): List<Bookmark> =
        _bookmarks.value.filter { it.recordingId == recordingId }.sortedBy { it.timestampMs }

    fun clear() {
        _bookmarks.update { emptyList() }
    }
}
