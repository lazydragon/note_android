package com.notionnotes.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notionnotes.data.model.*
import com.notionnotes.data.repository.ConfigurationRepository
import com.notionnotes.data.repository.NotionRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * State for token validation
 */
sealed class TokenState {
    object Idle : TokenState()
    object Loading : TokenState()
    object Success : TokenState()
    data class Error(val message: String) : TokenState()
}

/**
 * ViewModel for configuration screen
 */
class ConfigViewModel(
    private val configRepository: ConfigurationRepository,
    private val notionRepository: NotionRepository
) : ViewModel() {

    val configurationState: StateFlow<ConfigurationState> = configRepository.configurationState

    private val _tokenState = MutableStateFlow<TokenState>(TokenState.Idle)
    val tokenState: StateFlow<TokenState> = _tokenState.asStateFlow()

    private val _databasesState = MutableStateFlow<DatabasesState>(DatabasesState.Idle)
    val databasesState: StateFlow<DatabasesState> = _databasesState.asStateFlow()

    private val _templatesState = MutableStateFlow<TemplatesState>(TemplatesState.Idle)
    val templatesState: StateFlow<TemplatesState> = _templatesState.asStateFlow()

    /**
     * Validate and save Internal Integration Token
     */
    fun connectWithToken(token: String) {
        // Basic validation
        val trimmedToken = token.trim()
        if (!isValidTokenFormat(trimmedToken)) {
            _tokenState.value = TokenState.Error("Invalid token format. Token should start with ntn_ or secret_")
            return
        }

        viewModelScope.launch {
            _tokenState.value = TokenState.Loading
            
            // Validate token by making a test API call
            notionRepository.validateToken(trimmedToken)
                .onSuccess { userInfo ->
                    configRepository.saveToken(trimmedToken, userInfo.name, userInfo.avatarUrl)
                    _tokenState.value = TokenState.Success
                    fetchDatabases()
                }
                .onFailure { error ->
                    _tokenState.value = TokenState.Error(error.message ?: "Token validation failed")
                }
        }
    }

    /**
     * Check if token has valid format
     */
    private fun isValidTokenFormat(token: String): Boolean {
        return token.startsWith("ntn_") || token.startsWith("secret_")
    }

    /**
     * Fetch available databases from Notion
     */
    fun fetchDatabases() {
        val token = configRepository.getAccessToken() ?: return
        
        viewModelScope.launch {
            _databasesState.value = DatabasesState.Loading
            
            notionRepository.searchDatabases(token)
                .onSuccess { databases ->
                    _databasesState.value = DatabasesState.Success(databases)
                }
                .onFailure { error ->
                    _databasesState.value = DatabasesState.Error(error.message ?: "Failed to fetch databases")
                }
        }
    }

    /**
     * Select a database
     */
    fun selectDatabase(database: NotionDatabase) {
        val config = DatabaseConfig(
            databaseId = database.id,
            databaseName = database.displayName
        )
        configRepository.saveDatabase(config)
        fetchTemplates(database.id)
    }

    /**
     * Fetch templates for selected database
     */
    fun fetchTemplates(databaseId: String) {
        val token = configRepository.getAccessToken() ?: return
        
        viewModelScope.launch {
            _templatesState.value = TemplatesState.Loading
            
            notionRepository.listTemplates(token, databaseId)
                .onSuccess { templates ->
                    _templatesState.value = TemplatesState.Success(templates)
                }
                .onFailure { error ->
                    // Templates might not be available for all databases
                    _templatesState.value = TemplatesState.Success(emptyList())
                }
        }
    }

    /**
     * Select template configuration
     */
    fun selectTemplate(config: TemplateConfig) {
        configRepository.saveTemplate(config)
    }

    /**
     * Disconnect from Notion
     */
    fun disconnect() {
        configRepository.disconnect()
        _tokenState.value = TokenState.Idle
        _databasesState.value = DatabasesState.Idle
        _templatesState.value = TemplatesState.Idle
    }

    /**
     * Reset token state after handling
     */
    fun resetTokenState() {
        _tokenState.value = TokenState.Idle
    }
}
