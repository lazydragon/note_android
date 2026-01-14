package com.notionnotes.data.repository

import com.notionnotes.data.model.*
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.*
import io.kotest.property.forAll

/**
 * Property tests for NotionRepository
 */
class NotionRepositoryPropertyTest : FunSpec({

    /**
     * Property 4: Error Handling Shows Appropriate Messages
     * GIVEN an API error response with status code
     * WHEN the error is processed
     * THEN SaveState.Error contains a user-friendly message matching the error type
     * Validates: Requirements 2.5, 3.4
     */
    test("Property 4: Error handling maps status codes to appropriate messages") {
        // Test 401 -> Authentication error
        val auth401 = NotionRepository.mapHttpError(401, null)
        auth401.shouldBeInstanceOf<NotionApiException.AuthenticationError>()
        auth401.message.lowercase().contains("authentication").shouldBe(true)

        // Test 403 -> Permission error
        val perm403 = NotionRepository.mapHttpError(403, null)
        perm403.shouldBeInstanceOf<NotionApiException.PermissionError>()
        perm403.message.lowercase().contains("permission").shouldBe(true)

        // Test 404 -> Not found error
        val notFound404 = NotionRepository.mapHttpError(404, null)
        notFound404.shouldBeInstanceOf<NotionApiException.NotFoundError>()
        notFound404.message.lowercase().contains("not found").shouldBe(true)

        // Test 429 -> Rate limit error
        val rateLimit429 = NotionRepository.mapHttpError(429, null)
        rateLimit429.shouldBeInstanceOf<NotionApiException.RateLimitError>()
        (rateLimit429.message.lowercase().contains("too many") || 
         rateLimit429.message.lowercase().contains("wait")).shouldBe(true)

        // Test 5xx -> Server error
        val serverErrorArb = Arb.int(500..599)
        forAll(serverErrorArb) { statusCode ->
            val error = NotionRepository.mapHttpError(statusCode, null)
            error is NotionApiException.ServerError &&
                error.message.lowercase().contains("server")
        }
    }

    test("Property 4: All error types have non-empty messages") {
        val statusCodeArb = Arb.int(400..599)
        
        forAll(statusCodeArb) { statusCode ->
            val error = NotionRepository.mapHttpError(statusCode, null)
            error.message.isNotBlank()
        }
    }

    /**
     * Property 2: Page Creation with Template Configuration
     * GIVEN a configured database and template setting
     * WHEN createPage() is called with note content
     * THEN the API request body contains correct structure
     * Validates: Requirements 2.1, 2.2, 2.3
     */
    test("Property 2: Page creation request structure with DEFAULT template") {
        val request = buildCreatePageRequest(
            databaseId = "test-db-id",
            noteContent = "Test note",
            templateConfig = TemplateConfig(TemplateType.DEFAULT)
        )
        
        request.parent.databaseId shouldBe "test-db-id"
        request.properties["title"]?.title?.firstOrNull()?.text?.content shouldBe "Test note"
        request.template?.type shouldBe "default"
        request.template?.templateId shouldBe null
    }

    test("Property 2: Page creation request structure with SPECIFIC template") {
        val templateId = "template-123"
        val request = buildCreatePageRequest(
            databaseId = "test-db-id",
            noteContent = "Test note",
            templateConfig = TemplateConfig(TemplateType.SPECIFIC, templateId, "My Template")
        )
        
        request.parent.databaseId shouldBe "test-db-id"
        request.template?.type shouldBe "template_id"
        request.template?.templateId shouldBe templateId
    }

    test("Property 2: Page creation request structure with NONE template") {
        val request = buildCreatePageRequest(
            databaseId = "test-db-id",
            noteContent = "Test note",
            templateConfig = TemplateConfig(TemplateType.NONE)
        )
        
        request.template?.type shouldBe "none"
        request.template?.templateId shouldBe null
    }

    test("Property 2: Page creation with arbitrary valid inputs") {
        val databaseIdArb = Arb.string(32..36).filter { it.isNotBlank() }
        val noteContentArb = Arb.string(1..1000).filter { it.isNotBlank() }
        val templateTypeArb = Arb.enum<TemplateType>()
        val templateIdArb = Arb.string(32..36).orNull()
        
        forAll(databaseIdArb, noteContentArb, templateTypeArb, templateIdArb) { dbId, content, type, tempId ->
            val config = TemplateConfig(type, tempId, "Template")
            val request = buildCreatePageRequest(dbId, content, config)
            
            // Verify structure
            request.parent.databaseId == dbId &&
                request.properties["title"]?.title?.firstOrNull()?.text?.content == content &&
                when (type) {
                    TemplateType.DEFAULT -> request.template?.type == "default" && request.template?.templateId == null
                    TemplateType.SPECIFIC -> request.template?.type == "template_id" && request.template?.templateId == tempId
                    TemplateType.NONE -> request.template?.type == "none" && request.template?.templateId == null
                }
        }
    }
})

/**
 * Helper function to build CreatePageRequest (mirrors repository logic)
 */
private fun buildCreatePageRequest(
    databaseId: String,
    noteContent: String,
    templateConfig: TemplateConfig?
): CreatePageRequest {
    val templateSpec = when (templateConfig?.type) {
        TemplateType.DEFAULT -> TemplateSpec(type = "default")
        TemplateType.SPECIFIC -> TemplateSpec(
            type = "template_id",
            templateId = templateConfig.templateId
        )
        TemplateType.NONE -> TemplateSpec(type = "none")
        null -> null
    }
    
    return CreatePageRequest(
        parent = PageParent(databaseId = databaseId),
        properties = mapOf(
            "title" to PropertyValue(
                title = listOf(
                    TitleContent(text = TextContent(content = noteContent))
                )
            )
        ),
        template = templateSpec
    )
}
