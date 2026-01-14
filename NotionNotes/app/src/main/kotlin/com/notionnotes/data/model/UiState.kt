package com.notionnotes.data.model

/**
 * Save operation state
 */
sealed class SaveState {
    data object Idle : SaveState()
    data object Loading : SaveState()
    data object Success : SaveState()
    data class Error(val message: String) : SaveState()
}

/**
 * Database loading state
 */
sealed class DatabasesState {
    data object Idle : DatabasesState()
    data object Loading : DatabasesState()
    data class Success(val databases: List<NotionDatabase>) : DatabasesState()
    data class Error(val message: String) : DatabasesState()
}

/**
 * Templates loading state
 */
sealed class TemplatesState {
    data object Idle : TemplatesState()
    data object Loading : TemplatesState()
    data class Success(val templates: List<NotionTemplate>) : TemplatesState()
    data class Error(val message: String) : TemplatesState()
}
