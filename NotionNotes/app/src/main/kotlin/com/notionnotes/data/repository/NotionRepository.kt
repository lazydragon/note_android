package com.notionnotes.data.repository

import android.util.Base64
import com.notionnotes.data.api.*
import com.notionnotes.data.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Response
import java.io.IOException

/**
 * Repository for Notion API operations with error handling
 */
class NotionRepository(
    private val apiService: NotionApiService = NotionApiClient.service
) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    /**
     * Validate Internal Integration Token by fetching current user info
     */
    suspend fun validateToken(token: String): Result<UserInfoResponse> {
        return try {
            val bearerToken = "Bearer $token"
            val response = apiService.getCurrentUser(bearerToken)
            handleResponse(response)
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * Exchange authorization code for access token
     */
    suspend fun exchangeToken(
        code: String,
        clientId: String,
        clientSecret: String,
        redirectUri: String
    ): Result<OAuthTokenResponse> {
        return try {
            val credentials = "$clientId:$clientSecret"
            val basicAuth = "Basic " + Base64.encodeToString(
                credentials.toByteArray(),
                Base64.NO_WRAP
            )
            
            val request = TokenExchangeRequest(
                code = code,
                redirect_uri = redirectUri
            )
            
            val response = apiService.exchangeToken(basicAuth, request)
            handleResponse(response)
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * Search for databases accessible to the user
     */
    suspend fun searchDatabases(accessToken: String): Result<List<NotionDatabase>> {
        return try {
            val bearerToken = "Bearer $accessToken"
            val request = SearchRequest(filter = SearchFilter())
            
            val response = apiService.searchDatabases(bearerToken, request)
            handleResponse(response).map { searchResponse ->
                searchResponse.results
                    .filter { it.`object` == "database" }
                    .map { result ->
                        NotionDatabase(
                            id = result.id,
                            title = result.title,
                            icon = result.icon
                        )
                    }
            }
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * List templates for a database
     */
    suspend fun listTemplates(
        accessToken: String,
        databaseId: String
    ): Result<List<NotionTemplate>> {
        return try {
            val bearerToken = "Bearer $accessToken"
            val response = apiService.listTemplates(bearerToken, databaseId)
            handleResponse(response).map { it.results }
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * Create a page in a database with optional template
     * Content goes into the page body as paragraph blocks
     * For template pages: creates page first, then appends content blocks
     * For non-template pages: includes content blocks in initial request
     */
    suspend fun createPage(
        accessToken: String,
        databaseId: String,
        noteContent: String,
        templateConfig: TemplateConfig?
    ): Result<CreatePageResponse> {
        return try {
            val bearerToken = "Bearer $accessToken"
            
            val templateSpec = when (templateConfig?.type) {
                TemplateType.DEFAULT -> TemplateSpec(type = "default")
                TemplateType.SPECIFIC -> TemplateSpec(
                    type = "template_id",
                    templateId = templateConfig.templateId
                )
                TemplateType.NONE -> TemplateSpec(type = "none")
                null -> null
            }
            
            // Check if we're using a template (can't include children with templates)
            val isUsingTemplate = templateSpec != null && templateSpec.type != "none"
            
            // Generate title from first line or timestamp
            val title = noteContent.lines().firstOrNull()?.take(50)?.ifBlank { null }
                ?: "Note ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}"
            
            // Build paragraph blocks for page body content
            val contentBlocks = noteContent.lines().map { line ->
                Block(
                    type = "paragraph",
                    paragraph = ParagraphBlock(
                        richText = listOf(
                            RichTextInput(text = TextContent(content = line))
                        )
                    )
                )
            }
            
            val request = CreatePageRequest(
                parent = PageParent(databaseId = databaseId),
                properties = mapOf(
                    "title" to PropertyValue(
                        title = listOf(
                            TitleContent(text = TextContent(content = title))
                        )
                    )
                ),
                children = if (isUsingTemplate) null else contentBlocks,
                template = templateSpec
            )
            
            val response = apiService.createPage(bearerToken, request)
            val createResult = handleResponse(response)
            
            // If using template and page created successfully, append content blocks
            if (isUsingTemplate && createResult.isSuccess && contentBlocks.isNotEmpty()) {
                val pageId = createResult.getOrNull()?.id
                if (pageId != null) {
                    appendBlockChildren(bearerToken, pageId, contentBlocks)
                }
            }
            
            createResult
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * Append block children to a page
     */
    private suspend fun appendBlockChildren(
        bearerToken: String,
        pageId: String,
        blocks: List<Block>
    ): Result<AppendBlockChildrenResponse> {
        return try {
            val request = AppendBlockChildrenRequest(children = blocks)
            val response = apiService.appendBlockChildren(bearerToken, pageId, request)
            handleResponse(response)
        } catch (e: IOException) {
            Result.failure(NotionApiException.NetworkError(e.message ?: "Network error"))
        } catch (e: Exception) {
            Result.failure(NotionApiException.UnknownError(e.message ?: "Unknown error"))
        }
    }

    /**
     * Handle API response and map errors to user-friendly messages
     */
    private fun <T> handleResponse(response: Response<T>): Result<T> {
        return if (response.isSuccessful) {
            response.body()?.let { Result.success(it) }
                ?: Result.failure(NotionApiException.UnknownError("Empty response"))
        } else {
            val errorBody = response.errorBody()?.string()
            val notionError = try {
                errorBody?.let {
                    moshi.adapter(NotionErrorResponse::class.java).fromJson(it)
                }
            } catch (e: Exception) {
                null
            }
            
            val exception = mapHttpError(response.code(), notionError?.message)
            Result.failure(exception)
        }
    }

    companion object {
        /**
         * Map HTTP status codes to appropriate exceptions with user-friendly messages
         */
        fun mapHttpError(statusCode: Int, apiMessage: String?): NotionApiException {
            return when (statusCode) {
                401 -> NotionApiException.AuthenticationError(
                    "Authentication failed. Please reconnect to Notion."
                )
                403 -> NotionApiException.PermissionError(
                    "Permission denied. Check your Notion access."
                )
                404 -> NotionApiException.NotFoundError(
                    "Database or template not found. It may have been deleted."
                )
                429 -> NotionApiException.RateLimitError(
                    "Too many requests. Please wait a moment."
                )
                in 500..599 -> NotionApiException.ServerError(
                    "Notion server error. Please try again later."
                )
                else -> NotionApiException.UnknownError(
                    apiMessage ?: "Something went wrong (Error $statusCode)"
                )
            }
        }
    }
}

/**
 * Notion API exceptions with user-friendly messages
 */
sealed class NotionApiException(override val message: String) : Exception(message) {
    class AuthenticationError(message: String) : NotionApiException(message)
    class PermissionError(message: String) : NotionApiException(message)
    class NotFoundError(message: String) : NotionApiException(message)
    class RateLimitError(message: String) : NotionApiException(message)
    class ServerError(message: String) : NotionApiException(message)
    class NetworkError(message: String) : NotionApiException(message)
    class UnknownError(message: String) : NotionApiException(message)
}
