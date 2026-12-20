package com.kaifalvi.recfree

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class StudioOperationStatus { IDLE, RUNNING, DONE, FAILED }

data class StudioUiState(
    val sourcePath: String? = null,
    val status: StudioOperationStatus = StudioOperationStatus.IDLE,
    val resultPath: String? = null,
    val errorMessage: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState

    fun loadSource(path: String) {
        _uiState.value = StudioUiState(sourcePath = path)
    }

    fun trim(startMs: Long, endMs: Long) = runOperation { source, output ->
        VideoEditorEngine.trim(source, output, startMs, endMs)
    }

    fun changeSpeed(factor: Float) = runOperation { source, output ->
        SpeedChangeProcessor.changeSpeed(source, output, factor)
    }

    fun exportAndPublish() {
        val result = _uiState.value.resultPath ?: return
        viewModelScope.launch(Dispatchers.IO) {
            ExportManager(getApplication()).publish(File(result))
        }
    }

    private fun runOperation(block: (source: String, output: String) -> Unit) {
        val source = _uiState.value.sourcePath ?: return
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.value = _uiState.value.copy(status = StudioOperationStatus.RUNNING)
            try {
                val outputFile = File(getApplication<Application>().cacheDir, "studio_${System.currentTimeMillis()}.mp4")
                block(source, outputFile.absolutePath)
                _uiState.value = _uiState.value.copy(
                    status = StudioOperationStatus.DONE,
                    resultPath = outputFile.absolutePath
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    status = StudioOperationStatus.FAILED,
                    errorMessage = e.message
                )
            }
        }
    }
}
