package com.notionnotes.data.model

/**
 * OAuth token and workspace information from Notion
 */
data class NotionConfig(
    val accessToken: String?,
    val workspaceName: String?,
    val workspaceIcon: String?
)

/**
 * Selected database configuration
 */
data class DatabaseConfig(
    val databaseId: String,
    val databaseName: String
)

/**
 * Template configuration for page creation
 */
data class TemplateConfig(
    val type: TemplateType,
    val templateId: String? = null,
    val templateName: String? = null
)

/**
 * Template type options for page creation
 */
enum class TemplateType {
    DEFAULT,    // Use database's default template
    SPECIFIC,   // Use a specific template by ID
    NONE        // No template
}

/**
 * Complete configuration state
 */
data class ConfigurationState(
    val isConnected: Boolean = false,
    val workspaceName: String? = null,
    val selectedDatabase: DatabaseConfig? = null,
    val selectedTemplate: TemplateConfig? = null
) {
    val isConfigComplete: Boolean
        get() = isConnected && selectedDatabase != null
}
