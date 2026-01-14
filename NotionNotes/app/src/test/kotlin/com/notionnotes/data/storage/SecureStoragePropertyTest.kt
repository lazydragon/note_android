package com.notionnotes.data.storage

import com.notionnotes.data.model.DatabaseConfig
import com.notionnotes.data.model.TemplateConfig
import com.notionnotes.data.model.TemplateType
import io.kotest.core.spec.style.FunSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.*
import io.kotest.property.forAll

/**
 * Property tests for SecureStorage
 * 
 * These tests use a testable interface to verify storage behavior
 * without requiring Android context (actual EncryptedSharedPreferences
 * would need instrumented tests).
 */
class SecureStoragePropertyTest : FunSpec({

    /**
     * Property 5: Configuration Persistence Round-Trip
     * GIVEN any valid configuration state (accessToken, databaseId, databaseName, templateConfig)
     * WHEN the configuration is saved and then loaded
     * THEN loadedConfig == savedConfig for all fields
     * Validates: Requirements 8.1, 8.2, 8.3
     */
    test("Property 5: Configuration persistence round-trip") {
        val storage = InMemorySecureStorage()
        
        val tokenArb = Arb.string(10..100).filter { it.isNotBlank() }
        val workspaceNameArb = Arb.string(1..50).orNull()
        val workspaceIconArb = Arb.string(1..100).orNull()
        
        forAll(tokenArb, workspaceNameArb, workspaceIconArb) { token, workspaceName, workspaceIcon ->
            storage.clearAll()
            storage.saveAccessToken(token, workspaceName, workspaceIcon)
            
            val loaded = storage.getNotionConfig()
            loaded.accessToken == token &&
                loaded.workspaceName == workspaceName &&
                loaded.workspaceIcon == workspaceIcon
        }
    }

    test("Property 5: Database config persistence round-trip") {
        val storage = InMemorySecureStorage()
        
        val databaseIdArb = Arb.string(32..36).filter { it.isNotBlank() }
        val databaseNameArb = Arb.string(1..100).filter { it.isNotBlank() }
        
        forAll(databaseIdArb, databaseNameArb) { id, name ->
            storage.clearAll()
            val config = DatabaseConfig(id, name)
            storage.saveDatabaseConfig(config)
            
            val loaded = storage.getDatabaseConfig()
            loaded != null && loaded.databaseId == id && loaded.databaseName == name
        }
    }

    test("Property 5: Template config persistence round-trip") {
        val storage = InMemorySecureStorage()
        
        val templateTypeArb = Arb.enum<TemplateType>()
        val templateIdArb = Arb.string(32..36).orNull()
        val templateNameArb = Arb.string(1..50).orNull()
        
        forAll(templateTypeArb, templateIdArb, templateNameArb) { type, id, name ->
            storage.clearAll()
            val config = TemplateConfig(type, id, name)
            storage.saveTemplateConfig(config)
            
            val loaded = storage.getTemplateConfig()
            loaded != null &&
                loaded.type == type &&
                loaded.templateId == id &&
                loaded.templateName == name
        }
    }

    /**
     * Property 6: Disconnect Clears All Stored Data
     * GIVEN a connected state with stored tokens and configuration
     * WHEN disconnect() is called
     * THEN accessToken == null AND databaseId == null AND templateConfig == null
     * AND isConnected == false
     * Validates: Requirements 3.6
     */
    test("Property 6: Disconnect clears all stored data") {
        val storage = InMemorySecureStorage()
        
        val tokenArb = Arb.string(10..100).filter { it.isNotBlank() }
        val databaseIdArb = Arb.string(32..36).filter { it.isNotBlank() }
        val databaseNameArb = Arb.string(1..100).filter { it.isNotBlank() }
        val templateTypeArb = Arb.enum<TemplateType>()
        
        forAll(tokenArb, databaseIdArb, databaseNameArb, templateTypeArb) { token, dbId, dbName, templateType ->
            // Setup: Save all configuration
            storage.saveAccessToken(token, "Workspace", null)
            storage.saveDatabaseConfig(DatabaseConfig(dbId, dbName))
            storage.saveTemplateConfig(TemplateConfig(templateType))
            
            // Verify connected state
            val wasConnected = storage.isConnected()
            
            // Action: Clear all
            storage.clearAll()
            
            // Verify all cleared
            val notionConfig = storage.getNotionConfig()
            val databaseConfig = storage.getDatabaseConfig()
            val templateConfig = storage.getTemplateConfig()
            
            wasConnected &&
                notionConfig.accessToken == null &&
                databaseConfig == null &&
                templateConfig == null &&
                !storage.isConnected()
        }
    }
})

/**
 * In-memory implementation of SecureStorage interface for testing
 * Mirrors the behavior of the real SecureStorage without Android dependencies
 */
class InMemorySecureStorage {
    private val data = mutableMapOf<String, String?>()

    fun saveAccessToken(token: String, workspaceName: String?, workspaceIcon: String?) {
        data["access_token"] = token
        data["workspace_name"] = workspaceName
        data["workspace_icon"] = workspaceIcon
    }

    fun getNotionConfig(): com.notionnotes.data.model.NotionConfig {
        return com.notionnotes.data.model.NotionConfig(
            accessToken = data["access_token"],
            workspaceName = data["workspace_name"],
            workspaceIcon = data["workspace_icon"]
        )
    }

    fun getAccessToken(): String? = data["access_token"]

    fun saveDatabaseConfig(config: DatabaseConfig) {
        data["database_id"] = config.databaseId
        data["database_name"] = config.databaseName
    }

    fun getDatabaseConfig(): DatabaseConfig? {
        val id = data["database_id"] ?: return null
        val name = data["database_name"] ?: return null
        return DatabaseConfig(id, name)
    }

    fun saveTemplateConfig(config: TemplateConfig) {
        data["template_type"] = config.type.name
        data["template_id"] = config.templateId
        data["template_name"] = config.templateName
    }

    fun getTemplateConfig(): TemplateConfig? {
        val typeStr = data["template_type"] ?: return null
        val type = try {
            TemplateType.valueOf(typeStr)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return TemplateConfig(
            type = type,
            templateId = data["template_id"],
            templateName = data["template_name"]
        )
    }

    fun clearAll() {
        data.clear()
    }

    fun isConnected(): Boolean = getAccessToken() != null
}
