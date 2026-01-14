package com.notionnotes.data.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.notionnotes.data.model.DatabaseConfig
import com.notionnotes.data.model.NotionConfig
import com.notionnotes.data.model.TemplateConfig
import com.notionnotes.data.model.TemplateType

/**
 * Secure storage for OAuth tokens and configuration using EncryptedSharedPreferences
 */
class SecureStorage(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    // OAuth Token
    fun saveAccessToken(token: String, workspaceName: String?, workspaceIcon: String?) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, token)
            .putString(KEY_WORKSPACE_NAME, workspaceName)
            .putString(KEY_WORKSPACE_ICON, workspaceIcon)
            .apply()
    }

    fun getNotionConfig(): NotionConfig {
        return NotionConfig(
            accessToken = prefs.getString(KEY_ACCESS_TOKEN, null),
            workspaceName = prefs.getString(KEY_WORKSPACE_NAME, null),
            workspaceIcon = prefs.getString(KEY_WORKSPACE_ICON, null)
        )
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    // Database Configuration
    fun saveDatabaseConfig(config: DatabaseConfig) {
        prefs.edit()
            .putString(KEY_DATABASE_ID, config.databaseId)
            .putString(KEY_DATABASE_NAME, config.databaseName)
            .apply()
    }

    fun getDatabaseConfig(): DatabaseConfig? {
        val id = prefs.getString(KEY_DATABASE_ID, null) ?: return null
        val name = prefs.getString(KEY_DATABASE_NAME, null) ?: return null
        return DatabaseConfig(id, name)
    }

    // Template Configuration
    fun saveTemplateConfig(config: TemplateConfig) {
        prefs.edit()
            .putString(KEY_TEMPLATE_TYPE, config.type.name)
            .putString(KEY_TEMPLATE_ID, config.templateId)
            .putString(KEY_TEMPLATE_NAME, config.templateName)
            .apply()
    }

    fun getTemplateConfig(): TemplateConfig? {
        val typeStr = prefs.getString(KEY_TEMPLATE_TYPE, null) ?: return null
        val type = try {
            TemplateType.valueOf(typeStr)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return TemplateConfig(
            type = type,
            templateId = prefs.getString(KEY_TEMPLATE_ID, null),
            templateName = prefs.getString(KEY_TEMPLATE_NAME, null)
        )
    }

    // Clear all data (disconnect)
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    fun isConnected(): Boolean = getAccessToken() != null

    companion object {
        private const val PREFS_NAME = "notion_notes_secure_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_WORKSPACE_NAME = "workspace_name"
        private const val KEY_WORKSPACE_ICON = "workspace_icon"
        private const val KEY_DATABASE_ID = "database_id"
        private const val KEY_DATABASE_NAME = "database_name"
        private const val KEY_TEMPLATE_TYPE = "template_type"
        private const val KEY_TEMPLATE_ID = "template_id"
        private const val KEY_TEMPLATE_NAME = "template_name"
    }
}
