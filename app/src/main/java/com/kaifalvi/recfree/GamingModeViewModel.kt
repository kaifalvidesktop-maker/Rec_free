package com.kaifalvi.recfree

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class GamingUiState(
    val preset: GamingPreset? = null,
    val recommended: RecommendedProfile? = null,
    val health: HealthStatus = HealthStatus(),
    val replayEnabled: Boolean = false,
    val bookmarks: List<Bookmark> = emptyList()
)

class GamingModeViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(GamingUiState())
    val uiState: StateFlow<GamingUiState> = _uiState

    private val bookmarkManager = BookmarkManager()
    private var healthMonitor: RecordingHealthMonitor? = null
    private var replayManager: InstantReplayManager? = null

    /** Call before starting the gaming recording session. */
    fun prepareSession(targetWidth: Int, targetHeight: Int, replaySeconds: Int) {
        viewModelScope.launch {
            val recommended = PerformanceGuard.inspect(getApplication(), targetWidth, targetHeight)
            val preset = GamingPresets.defaultFor(recommended).copy(instantReplaySeconds = replaySeconds)

            replayManager = InstantReplayManager(getApplication(), bufferSeconds = replaySeconds)

            _uiState.value = _uiState.value.copy(
                preset = preset,
                recommended = recommended,
                replayEnabled = replaySeconds > 0
            )
        }
    }

    fun startMonitoring(recordingId: String) {
        val preset = _uiState.value.preset ?: return
        val monitor = RecordingHealthMonitor(
            context = getApplication(),
            targetFps = preset.videoConfig.frameRate,
            resolutionLabel = "${preset.videoConfig.width}x${preset.videoConfig.height}"
        ) { null /* wired to RecordingEngine's current output file in Phase 7 integration */ }
        healthMonitor = monitor
        monitor.start()

        viewModelScope.launch {
            monitor.status.collect { health ->
                _uiState.value = _uiState.value.copy(health = health)
            }
        }
    }

    fun addBookmark(recordingId: String) {
        val elapsed = _uiState.value.health.durationSeconds * 1000
        bookmarkManager.addBookmark(recordingId, elapsed)
        _uiState.value = _uiState.value.copy(bookmarks = bookmarkManager.bookmarksFor(recordingId))
    }

    fun saveReplay(): java.io.File? = replayManager?.saveReplay()

    fun stopMonitoring() {
        healthMonitor?.stop()
        healthMonitor = null
    }
}
