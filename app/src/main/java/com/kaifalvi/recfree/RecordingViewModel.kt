package com.kaifalvi.recfree

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Thin UI-facing wrapper. The ViewModel does NOT own MediaProjection or the
 * encoder directly — RecordingService does, so capture survives navigation
 * and process changes. This class only reflects state and sends commands.
 */
class RecordingViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EngineStatus())
    val uiState: StateFlow<EngineStatus> = _uiState

    fun requestStop() {
        viewModelScope.launch {
            RecordingService.stop(getApplication())
        }
    }

    fun requestPause() {
        val intent = android.content.Intent(getApplication(), RecordingService::class.java).apply {
            action = RecordingService.ACTION_PAUSE
        }
        getApplication<Application>().startService(intent)
    }

    fun requestResume() {
        val intent = android.content.Intent(getApplication(), RecordingService::class.java).apply {
            action = RecordingService.ACTION_RESUME
        }
        getApplication<Application>().startService(intent)
    }
}
