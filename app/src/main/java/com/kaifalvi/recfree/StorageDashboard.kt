package com.kaifalvi.recfree

import android.content.Context
import android.os.Environment
import android.os.StatFs

data class StorageDashboardState(
    val totalRecordingsBytes: Long,
    val availableStorageBytes: Long,
    val totalDeviceStorageBytes: Long,
    val recordingCount: Int,
    val cleanupSuggestions: List<RecordingItem>
)

/**
 * Part 19. Never deletes anything itself — only surfaces numbers and
 * suggestions; the actual delete goes through RecordingRepository.delete()
 * (which soft-deletes via RecentlyDeletedManager), always on explicit user
 * action.
 */
class StorageDashboard(private val context: Context) {

    private val repository = RecordingRepository(context)

    fun loadState(): StorageDashboardState {
        val items = repository.queryAll()
        val totalBytes = items.sumOf { it.sizeBytes }

        val statFs = StatFs(Environment.getDataDirectory().path)
        val available = statFs.availableBytes
        val total = statFs.totalBytes

        // Cleanup suggestion heuristic: largest, non-favorited recordings
        // older than 30 days — presented as suggestions only, never acted
        // on automatically.
        val thirtyDaysAgoSeconds = (System.currentTimeMillis() / 1000) - (30L * 24 * 3600)
        val suggestions = items
            .filter { !it.isFavorite && it.dateAddedSeconds < thirtyDaysAgoSeconds }
            .sortedByDescending { it.sizeBytes }
            .take(10)

        return StorageDashboardState(
            totalRecordingsBytes = totalBytes,
            availableStorageBytes = available,
            totalDeviceStorageBytes = total,
            recordingCount = items.size,
            cleanupSuggestions = suggestions
        )
    }

    fun sortedByLargest(): List<RecordingItem> = repository.queryAll().sortedByDescending { it.sizeBytes }
    fun sortedByOldest(): List<RecordingItem> = repository.queryAll().sortedBy { it.dateAddedSeconds }
}
