package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

@SpringBootTest(properties = ["springdoc.api-docs.enabled=true"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ErrorContractTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private fun schema(name: String): JsonNode {
        val spec =
            mockMvc
                .get("/v3/api-docs")
                .andReturn()
                .response
                .contentAsByteArray
                .let { jsonMapper.readTree(it) }
        return spec.path("components").path("schemas").path(name)
    }

    private fun assertMatches(
        body: JsonNode,
        schema: JsonNode,
        where: String,
    ) {
        val declared =
            schema
                .path("properties")
                .propertyNames()
                .asSequence()
                .toSet()
        val required = schema.path("required").values().map { it.asString() }
        val actual = body.propertyNames().asSequence().toSet()
        check(declared.containsAll(actual)) { "$where: 명세에 없는 필드 ${actual - declared}" }
        check(actual.containsAll(required)) { "$where: 필수 필드 누락 ${required.toSet() - actual}" }
    }

    private fun verify(
        path: String,
        method: String,
        request: MockHttpServletRequestDsl.() -> Unit = {},
    ) {
        val result =
            when (method) {
                "GET" -> mockMvc.get(path, request)
                else -> mockMvc.post(path, request)
            }.andReturn().response
        check(result.contentType?.startsWith("application/problem+json") == true) {
            "$method $path: 오류 응답의 Content-Type이 명세와 다릅니다: ${result.contentType}"
        }
        val body = jsonMapper.readTree(result.contentAsByteArray)
        val errorSchema = schema("ErrorResponse")
        assertMatches(body, errorSchema, "$method $path ${result.status}")
        body.path("fieldErrors").forEach {
            assertMatches(it, schema("FieldError"), "$method $path fieldErrors")
        }
    }

    @Test
    fun `실제 오류 응답은 ErrorResponse 스키마와 일치한다`() {
        val json = MediaType.APPLICATION_JSON
        verify("/secured/member", "GET")
        verify("/secured/admin", "GET") { with(user("member")) }
        verify("/examples/boom", "GET")
        verify("/examples/missing", "GET")
        verify("/examples/conflict", "POST")
        verify("/examples/race", "POST")
        verify("/examples/not-null", "POST")
        verify("/examples/page", "GET") { param("page", "0") }
        verify("/examples/nothing-here", "GET")
        verify("/examples", "POST") {
            contentType = json
            content = """{"name":""}"""
        }
        verify("/examples/orders", "POST") {
            contentType = json
            content = """{"items":[{"name":""}],"address":{"city":""}}"""
        }
        verify("/examples/strict", "POST") {
            contentType = json
            content = """{"name":"a"}"""
        }
        verify("/examples", "POST") {
            contentType = json
            content = "{broken"
        }
    }
}
