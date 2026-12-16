package com.android.catboxclient.history

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.catboxclient.common.FileType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val repository: HistoryRepository
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = repository.entries
        .map { it.toUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = HistoryUiState.Loading
        )

    init {
        viewModelScope.launch { repository.ensureLoaded() }
    }

    fun onDelete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun onClearAll() {
        viewModelScope.launch { repository.clear() }
    }

    private fun List<HistoryEntry>?.toUiState(): HistoryUiState = when {
        this == null -> HistoryUiState.Loading
        isEmpty() -> HistoryUiState.Empty
        else -> HistoryUiState.Success(
            map { entry ->
                HistoryItemUiModel(
                    id = entry.id,
                    fileName = entry.fileName,
                    fileType = FileType.fromFileName(entry.fileName),
                    url = entry.url,
                    uploadedAt = entry.uploadedAt
                )
            }
        )
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application: Application = checkNotNull(this[APPLICATION_KEY])
                HistoryViewModel(HistoryRepository.getInstance(application))
            }
        }
    }
}