package com.notionnotes.data.repository

import com.notionnotes.data.model.*
import com.notionnotes.data.storage.SecureStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository for managing app configuration with secure storage and in-memory caching
 */
class ConfigurationRepository(
    private val secureStorage: SecureStorage
) {

    private val _configurationState = MutableStateFlow(loadInitialState())
    val configurationState: StateFlow<ConfigurationState> = _configurationState.asStateFlow()

    private fun loadInitialState(): ConfigurationState {
        val notionConfig = secureStorage.getNotionConfig()
        val databaseConfig = secureStorage.getDatabaseConfig()
        val templateConfig = secureStorage.getTemplateConfig()
        
        return ConfigurationState(
            isConnected = notionConfig.accessToken != null,
            workspaceName = notionConfig.workspaceName,
            selectedDatabase = databaseConfig,
            selectedTemplate = templateConfig
        )
    }

    /**
     * Save Internal Integration Token and workspace info
     */
    fun saveToken(token: String, workspaceName: String?, workspaceIcon: String?) {
        secureStorage.saveAccessToken(token, workspaceName, workspaceIcon)
        _configurationState.value = _configurationState.value.copy(
            isConnected = true,
            workspaceName = workspaceName
        )
    }

    /**
     * Save selected database configuration
     */
    fun saveDatabase(config: DatabaseConfig) {
        secureStorage.saveDatabaseConfig(config)
        _configurationState.value = _configurationState.value.copy(
            selectedDatabase = config
        )
    }

    /**
     * Save template configuration
     */
    fun saveTemplate(config: TemplateConfig) {
        secureStorage.saveTemplateConfig(config)
        _configurationState.value = _configurationState.value.copy(
            selectedTemplate = config
        )
    }

    /**
     * Get access token for API calls
     */
    fun getAccessToken(): String? = secureStorage.getAccessToken()

    /**
     * Disconnect from Notion and clear all data
     */
    fun disconnect() {
        secureStorage.clearAll()
        _configurationState.value = ConfigurationState()
    }

    /**
     * Reload configuration from storage
     */
    fun loadConfig() {
        _configurationState.value = loadInitialState()
    }

    /**
     * Check if configuration is complete for saving notes
     */
    fun isConfigComplete(): Boolean = _configurationState.value.isConfigComplete
}
