package com.notionnotes.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * OAuth token exchange response
 */
@JsonClass(generateAdapter = true)
data class OAuthTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "workspace_name") val workspaceName: String?,
    @Json(name = "workspace_icon") val workspaceIcon: String?,
    @Json(name = "bot_id") val botId: String
)

/**
 * Notion database from search results
 */
@JsonClass(generateAdapter = true)
data class NotionDatabase(
    val id: String,
    val title: List<RichText>?,
    val icon: Icon?
) {
    val displayName: String
        get() = title?.firstOrNull()?.plainText ?: "Untitled"
}

/**
 * Rich text object from Notion API
 */
@JsonClass(generateAdapter = true)
data class RichText(
    @Json(name = "plain_text") val plainText: String?,
    val text: TextContent?
)

@JsonClass(generateAdapter = true)
data class TextContent(
    val content: String?
)

/**
 * Icon object from Notion API
 */
@JsonClass(generateAdapter = true)
data class Icon(
    val type: String?,
    val emoji: String?,
    val external: ExternalIcon?
)

@JsonClass(generateAdapter = true)
data class ExternalIcon(
    val url: String?
)

/**
 * Database template from Notion API
 */
@JsonClass(generateAdapter = true)
data class NotionTemplate(
    val id: String,
    val name: String,
    @Json(name = "is_default") val isDefault: Boolean = false
)

/**
 * Search response wrapper
 */
@JsonClass(generateAdapter = true)
data class SearchResponse(
    val results: List<SearchResult>,
    @Json(name = "has_more") val hasMore: Boolean = false,
    @Json(name = "next_cursor") val nextCursor: String? = null
)

@JsonClass(generateAdapter = true)
data class SearchResult(
    val id: String,
    val `object`: String,
    val title: List<RichText>?,
    val icon: Icon?
)

/**
 * Templates list response
 */
@JsonClass(generateAdapter = true)
data class TemplatesResponse(
    val results: List<NotionTemplate>
)

/**
 * Create page request body
 */
@JsonClass(generateAdapter = true)
data class CreatePageRequest(
    val parent: PageParent,
    val properties: Map<String, PropertyValue>,
    val children: List<Block>? = null,
    val template: TemplateSpec? = null
)

@JsonClass(generateAdapter = true)
data class PageParent(
    @Json(name = "database_id") val databaseId: String
)

@JsonClass(generateAdapter = true)
data class PropertyValue(
    val title: List<TitleContent>? = null
)

@JsonClass(generateAdapter = true)
data class TitleContent(
    val text: TextContent
)

@JsonClass(generateAdapter = true)
data class TemplateSpec(
    val type: String,
    @Json(name = "template_id") val templateId: String? = null
)

/**
 * Block types for page body content
 */
@JsonClass(generateAdapter = true)
data class Block(
    @Json(name = "object") val objectType: String = "block",
    val type: String,
    val paragraph: ParagraphBlock? = null
)

@JsonClass(generateAdapter = true)
data class ParagraphBlock(
    @Json(name = "rich_text") val richText: List<RichTextInput>
)

@JsonClass(generateAdapter = true)
data class RichTextInput(
    val type: String = "text",
    val text: TextContent
)

/**
 * Create page response
 */
@JsonClass(generateAdapter = true)
data class CreatePageResponse(
    val id: String,
    val url: String?
)

/**
 * Append block children request (for adding content to template pages)
 */
@JsonClass(generateAdapter = true)
data class AppendBlockChildrenRequest(
    val children: List<Block>
)

/**
 * Append block children response
 */
@JsonClass(generateAdapter = true)
data class AppendBlockChildrenResponse(
    val results: List<Block>?
)

/**
 * Notion API error response
 */
@JsonClass(generateAdapter = true)
data class NotionErrorResponse(
    val code: String?,
    val message: String?
)

/**
 * User info response from /v1/users/me endpoint
 * Used to validate Internal Integration Token
 */
@JsonClass(generateAdapter = true)
data class UserInfoResponse(
    val id: String,
    val name: String?,
    @Json(name = "avatar_url") val avatarUrl: String?,
    val type: String?
)
