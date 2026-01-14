package com.notionnotes.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notionnotes.data.model.SaveState
import com.notionnotes.data.repository.ConfigurationRepository
import com.notionnotes.data.repository.NotionRepository
import com.notionnotes.util.NetworkMonitor
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * ViewModel for main note input screen
 */
class NoteViewModel(
    private val configRepository: ConfigurationRepository,
    private val notionRepository: NotionRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _noteText = MutableStateFlow("")
    val noteText: StateFlow<String> = _noteText.asStateFlow()

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val configurationState = configRepository.configurationState

    /**
     * Save button enabled state based on:
     * - Note text is not empty
     * - Device is online
     * - Configuration is complete
     */
    val isSaveEnabled: StateFlow<Boolean> = combine(
        noteText,
        isOnline,
        configurationState
    ) { text, online, config ->
        text.isNotBlank() && online && config.isConfigComplete
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /**
     * Update note text
     */
    fun updateNoteText(text: String) {
        _noteText.value = text
    }

    /**
     * Save note to Notion
     */
    fun saveNote() {
        val text = _noteText.value
        if (text.isBlank()) return

        val token = configRepository.getAccessToken()
        val config = configurationState.value
        
        if (token == null || config.selectedDatabase == null) {
            _saveState.value = SaveState.Error("Please complete Notion setup first")
            return
        }

        viewModelScope.launch {
            _saveState.value = SaveState.Loading
            
            notionRepository.createPage(
                accessToken = token,
                databaseId = config.selectedDatabase.databaseId,
                noteContent = text,
                templateConfig = config.selectedTemplate
            )
                .onSuccess {
                    _saveState.value = SaveState.Success
                    _noteText.value = "" // Clear input on success
                }
                .onFailure { error ->
                    _saveState.value = SaveState.Error(error.message ?: "Failed to save note")
                }
        }
    }

    /**
     * Reset save state to idle
     */
    fun resetSaveState() {
        _saveState.value = SaveState.Idle
    }

    /**
     * Check if configuration is complete
     */
    fun isConfigComplete(): Boolean = configRepository.isConfigComplete()
}
