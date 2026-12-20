package com.kaifalvi.recfree

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryUiState(
    val items: List<RecordingItem> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: LibrarySortOrder = LibrarySortOrder.NEWEST_FIRST,
    val selectedUris: Set<android.net.Uri> = emptySet(),
    val isLoading: Boolean = true
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RecordingRepository(application)
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val items = withContext(Dispatchers.IO) { repository.queryAll() }
            _uiState.update { it.copy(items = items, isLoading = false) }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onSortOrderChanged(order: LibrarySortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun toggleSelection(uri: android.net.Uri) {
        _uiState.update {
            val newSelection = if (uri in it.selectedUris) it.selectedUris - uri else it.selectedUris + uri
            it.copy(selectedUris = newSelection)
        }
    }

    fun toggleFavorite(item: RecordingItem) {
        repository.setFavorite(item, !item.isFavorite)
        refresh()
    }

    fun deleteSelected() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = _uiState.value
            state.items.filter { it.uri in state.selectedUris }.forEach { repository.delete(it) }
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(selectedUris = emptySet()) }
                refresh()
            }
        }
    }

    /** Applies search + sort to the raw list; call from the Composable. */
    fun visibleItems(): List<RecordingItem> {
        val state = _uiState.value
        val filtered = if (state.searchQuery.isBlank()) {
            state.items
        } else {
            state.items.filter { it.displayName.contains(state.searchQuery, ignoreCase = true) }
        }
        return when (state.sortOrder) {
            LibrarySortOrder.NEWEST_FIRST -> filtered.sortedByDescending { it.dateAddedSeconds }
            LibrarySortOrder.OLDEST_FIRST -> filtered.sortedBy { it.dateAddedSeconds }
            LibrarySortOrder.LARGEST_FIRST -> filtered.sortedByDescending { it.sizeBytes }
            LibrarySortOrder.SMALLEST_FIRST -> filtered.sortedBy { it.sizeBytes }
        }
    }
}
