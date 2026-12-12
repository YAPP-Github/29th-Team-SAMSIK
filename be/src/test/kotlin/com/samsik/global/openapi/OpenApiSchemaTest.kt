package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(properties = ["spring.profiles.active=", "springdoc.api-docs.enabled=true"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiSchemaTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private val spec: JsonNode by lazy {
        val body =
            mockMvc
                .get("/v3/api-docs")
                .andExpect { status { isOk() } }
                .andReturn()
                .response.contentAsByteArray
        jsonMapper.readTree(body)
    }

    private fun schema(name: String): JsonNode = spec.path("components").path("schemas").path(name)

    private fun property(
        schema: String,
        property: String,
    ): JsonNode = schema(schema).path("properties").path(property)

    private fun operation(
        path: String,
        method: String,
    ): JsonNode = spec.path("paths").path(path).path(method)

    private fun strings(node: JsonNode): Set<String> = node.values().map { it.asString() }.toSet()

    private fun required(name: String): Set<String> = strings(schema(name).path("required"))

    @Test
    fun `응답에서만 쓰이는 스키마는 이름과 무관하게 모든 필드가 필수다`() {
        assertEquals(setOf("city", "zip"), required("FixtureAddress"))
        assertEquals(
            setOf("address", "nickname", "previous", "status", "tags"),
            required("FixtureResponse"),
        )
    }

    @Test
    fun `nullable 필드는 필수이면서 null 타입을 함께 가진다`() {
        assertEquals(
            setOf("string", "null"),
            strings(property("FixtureResponse", "nickname").path("type")),
        )
    }

    @Test
    fun `요청 스키마는 선택 필드를 필수로 만들지 않는다`() {
        assertEquals(setOf("name", "status"), required("FixtureRequest"))
    }

    @Test
    fun `요청과 응답에 모두 쓰이는 스키마는 필수를 강제하지 않는다`() {
        assertEquals(setOf("id"), required("FixtureShared"))
    }

    @Test
    fun `쿼리 DTO는 객체 파라미터가 아니라 개별 쿼리 파라미터로 펼쳐진다`() {
        val names =
            operation("/fixtures", "get").path("parameters").values().map {
                it.path("name").asString()
            }
        assertEquals(listOf("keyword", "page"), names)
    }

    @Test
    fun `공통 오류 응답은 입력이 있을 때만 400을 붙이고 500은 항상 붙인다`() {
        val withInput = operation("/fixtures", "post").path("responses")
        val withoutInput = operation("/fixtures/ping", "post").path("responses")
        assertTrue(withInput.has("400") && withInput.has("500"))
        assertFalse(withoutInput.has("400"))
        assertTrue(withoutInput.has("500"))
    }

    @Test
    fun `모든 API에 401과 403 공통 오류 응답이 붙는다`() {
        val errorRef = "#/components/schemas/ErrorResponse"
        val operations =
            spec.path("paths").values().flatMap { path -> path.values().toList() }
        assertTrue(operations.isNotEmpty())
        operations.forEach { operation ->
            listOf("401", "403").forEach { status ->
                val schema =
                    operation
                        .path(
                            "responses",
                        ).path(status)
                        .path("content")
                        .path("application/problem+json")
                assertEquals(
                    errorRef,
                    schema.path("schema").path("\$ref").asString(),
                    "${operation.path("operationId")} $status",
                )
            }
        }
    }

    @Test
    fun `모든 응답이 X-Request-Id 헤더를 문자열로 선언한다`() {
        val responses =
            spec.path("paths").values().flatMap { path ->
                path.values().flatMap { it.path("responses").values().toList() }
            }
        assertTrue(responses.isNotEmpty())
        responses.forEach { response ->
            val header = response.path("headers").path("X-Request-Id")
            assertEquals("string", header.path("schema").path("type").asString(), "$response")
            assertTrue(header.path("description").asString().isNotBlank())
        }
    }

    @Test
    fun `명세에 보안 스킴은 아직 없다`() {
        assertFalse(spec.path("components").has("securitySchemes"))
        assertFalse(spec.has("security"))
    }

    @Test
    fun `enum은 요청과 응답이 하나의 재사용 스키마를 공유한다`() {
        assertEquals(setOf("ACTIVE", "INACTIVE"), strings(schema("FixtureStatus").path("enum")))
        val ref = "#/components/schemas/FixtureStatus"
        assertEquals(ref, property("FixtureResponse", "status").path("\$ref").asString())
        assertEquals(ref, property("FixtureRequest", "status").path("\$ref").asString())
    }
}
