package com.notionnotes.data.api

import com.notionnotes.data.model.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Retrofit service interface for Notion API
 */
interface NotionApiService {

    /**
     * Exchange authorization code for access token
     */
    @POST("v1/oauth/token")
    suspend fun exchangeToken(
        @Header("Authorization") basicAuth: String,
        @Body request: TokenExchangeRequest
    ): Response<OAuthTokenResponse>

    /**
     * Search for databases in user's workspace
     */
    @POST("v1/search")
    suspend fun searchDatabases(
        @Header("Authorization") bearerToken: String,
        @Body request: SearchRequest
    ): Response<SearchResponse>

    /**
     * List templates for a data source (database)
     */
    @GET("v1/data_sources/{database_id}/templates")
    suspend fun listTemplates(
        @Header("Authorization") bearerToken: String,
        @Path("database_id") databaseId: String
    ): Response<TemplatesResponse>

    /**
     * Create a new page in a database
     */
    @POST("v1/pages")
    suspend fun createPage(
        @Header("Authorization") bearerToken: String,
        @Body request: CreatePageRequest
    ): Response<CreatePageResponse>

    /**
     * Get current user info - used to validate Internal Integration Token
     */
    @GET("v1/users/me")
    suspend fun getCurrentUser(
        @Header("Authorization") bearerToken: String
    ): Response<UserInfoResponse>

    /**
     * Append block children to a page (used to add content after creating with template)
     */
    @PATCH("v1/blocks/{block_id}/children")
    suspend fun appendBlockChildren(
        @Header("Authorization") bearerToken: String,
        @Path("block_id") blockId: String,
        @Body request: AppendBlockChildrenRequest
    ): Response<AppendBlockChildrenResponse>

    companion object {
        const val BASE_URL = "https://api.notion.com/"
        const val NOTION_VERSION = "2022-06-28"
    }
}

/**
 * Token exchange request body
 */
data class TokenExchangeRequest(
    val grant_type: String = "authorization_code",
    val code: String,
    val redirect_uri: String
)

/**
 * Search request body
 */
data class SearchRequest(
    val filter: SearchFilter
)

data class SearchFilter(
    val value: String = "database",
    val property: String = "object"
)
