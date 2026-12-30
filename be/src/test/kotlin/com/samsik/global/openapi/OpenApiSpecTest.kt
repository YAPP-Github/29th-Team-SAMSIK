package com.samsik.global.openapi

import com.samsik.OpenApiTest
import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.RequestBuilder
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OpenApiTest
class OpenApiSpecTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private val spec: JsonNode by lazy {
        jsonMapper.readTree(
            mockMvc
                .get("/v3/api-docs")
                .andReturn()
                .response.contentAsByteArray,
        )
    }

    private fun schema(name: String): JsonNode = spec.path("components").path("schemas").path(name)

    private fun operation(
        path: String,
        method: String,
    ): JsonNode = spec.path("paths").path(path).path(method)

    private fun keys(node: JsonNode): Set<String> = node.propertyNames().asSequence().toSet()

    private fun strings(node: JsonNode): Set<String> = node.values().map { it.asString() }.toSet()

    private fun errorBody(request: RequestBuilder): JsonNode =
        jsonMapper.readTree(
            mockMvc
                .perform(request)
                .andReturn()
                .response.contentAsByteArray,
        )

    @ParameterizedTest
    @MethodSource("errorRequests")
    fun `실제 오류 응답은 ErrorResponse 스키마의 필드만 쓰고 필수 필드를 모두 가진다`(request: RequestBuilder) {
        val body = errorBody(request)
        val declared = keys(schema("ErrorResponse").path("properties"))
        assertTrue(declared.containsAll(keys(body)), "명세에 없는 필드 ${keys(body) - declared}")
        assertTrue(keys(body).containsAll(strings(schema("ErrorResponse").path("required"))))
        body.path("fieldErrors").forEach {
            assertTrue(keys(schema("FieldError").path("properties")).containsAll(keys(it)))
        }
    }

    @Test
    fun `명세의 필수 필드는 모든 오류 응답에 항상 있는 필드와 같다`() {
        val bodies = errorCases.values.map { errorBody(it) }
        assertEquals(
            bodies.map { keys(it) }.reduce { acc, set -> acc intersect set },
            strings(schema("ErrorResponse").path("required")),
        )
        val fieldErrors = bodies.flatMap { it.path("fieldErrors").values().toList() }
        assertTrue(fieldErrors.isNotEmpty())
        assertEquals(
            fieldErrors.map { keys(it) }.reduce { acc, set -> acc intersect set },
            strings(schema("FieldError").path("required")),
        )
    }

    @Test
    fun `응답에서만 쓰이는 스키마는 모든 필드가 필수다`() {
        assertEquals(setOf("city", "zip"), strings(schema("FixtureAddress").path("required")))
        assertEquals(
            setOf("address", "nickname", "status"),
            strings(schema("FixtureResponse").path("required")),
        )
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
    fun `성공 응답의 미디어 타입은 application json이다`() {
        val content = operation("/fixtures", "post").path("responses").path("200").path("content")
        assertEquals(setOf("application/json"), keys(content))
    }

    @ParameterizedTest
    @CsvSource("FixtureResponse", "FixtureRequest")
    fun `enum은 요청과 응답이 하나의 재사용 스키마를 공유한다`(schemaName: String) {
        assertEquals(setOf("ACTIVE", "INACTIVE"), strings(schema("FixtureStatus").path("enum")))
        assertEquals(
            "#/components/schemas/FixtureStatus",
            schema(schemaName)
                .path("properties")
                .path("status")
                .path("\$ref")
                .asString(),
        )
    }

    @Test
    fun `인증이 필요한 API에 401과 403 공통 오류 응답이 붙는다`() {
        val operations =
            spec
                .path("paths")
                .values()
                .flatMap { it.values().toList() }
                .filterNot { it.has("security") }
        assertTrue(operations.isNotEmpty())
        operations.forEach { operation ->
            listOf("401", "403").forEach { status ->
                val ref =
                    operation
                        .path("responses")
                        .path(status)
                        .path("content")
                        .path("application/problem+json")
                        .path("schema")
                        .path("\$ref")
                assertEquals(
                    "#/components/schemas/ErrorResponse",
                    ref.asString(),
                    "$status ${operation.path("operationId")}",
                )
            }
        }
    }

    @Test
    fun `명세의 모든 스키마 참조는 components에 정의된다`() {
        val refs = mutableListOf<String>()

        fun collect(node: JsonNode) {
            if (node.isObject) {
                node.properties().forEach { (name, value) ->
                    if (name == "\$ref" && value.isString) refs += value.asString()
                    collect(value)
                }
            } else if (node.isArray) {
                node.values().forEach { collect(it) }
            }
        }
        collect(spec)
        val schemas = spec.path("components").path("schemas")
        val missing =
            refs
                .filter { it.startsWith("#/components/schemas/") }
                .filterNot { schemas.has(it.removePrefix("#/components/schemas/")) }
                .distinct()
        assertTrue(missing.isEmpty(), "정의되지 않은 스키마 참조: $missing")
    }

    @Test
    fun `기본은 Bearer 인증이고 인증 API만 공개로 표시된다`() {
        assertEquals(setOf("bearerAuth"), keys(spec.path("security").path(0)))
        val scheme = spec.path("components").path("securitySchemes").path("bearerAuth")
        assertEquals("bearer", scheme.path("scheme").asString())
        val publicPaths =
            spec
                .path("paths")
                .properties()
                .filter { (_, methods) -> methods.values().any { it.has("security") } }
                .map { it.key }
                .toSet()
        assertEquals(setOf("/auth/kakao/login", "/auth/refresh", "/auth/logout"), publicPaths)
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(
        "/auth/kakao/login,200",
        "/auth/refresh,200",
        "/auth/logout,204",
    )
    fun `인증 API는 공개이고 성공 응답에 Set-Cookie를 선언한다`(
        path: String,
        status: String,
    ) {
        val operation = operation(path, "post")
        assertEquals(0, operation.path("security").size(), path)
        assertEquals(0, operation.path("parameters").size(), path)
        assertTrue(
            operation
                .path("responses")
                .path(status)
                .path("headers")
                .has("Set-Cookie"),
            path,
        )
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource("/auth/kakao/login", "/auth/refresh")
    fun `로그인과 재발급의 200 응답은 AuthResponse 스키마를 참조한다`(path: String) {
        assertEquals(
            "#/components/schemas/AuthResponse",
            operation(path, "post")
                .path("responses")
                .path("200")
                .path("content")
                .path("application/json")
                .path("schema")
                .path("\$ref")
                .asString(),
        )
    }

    @Test
    fun `인증 API 응답 스키마와 enum이 components에 등록된다`() {
        val authResponse = schema("AuthResponse")
        assertTrue(authResponse.path("properties").has("accessToken"))
        assertEquals(
            "#/components/schemas/AuthMemberResponse",
            authResponse
                .path("properties")
                .path("member")
                .path("\$ref")
                .asString(),
        )
        assertEquals(
            "#/components/schemas/AuthProvider",
            schema(
                "AuthMemberResponse",
            ).path("properties").path("provider").path("\$ref").asString(),
        )
        assertTrue(schema("AuthProvider").has("enum"))
    }

    @Test
    fun `입력 본문이 없는 재발급과 로그아웃은 400 응답을 선언하지 않는다`() {
        assertEquals(
            setOf("200", "401", "403", "500", "503"),
            keys(operation("/auth/refresh", "post").path("responses")),
        )
        assertEquals(
            setOf("204", "403", "500", "503"),
            keys(operation("/auth/logout", "post").path("responses")),
        )
    }

    companion object {
        private fun fail(kind: String) = get("/examples/fail").param("kind", kind)

        private fun postJson(
            path: String,
            json: String,
        ) = post(path).contentType(MediaType.APPLICATION_JSON).content(json)

        private val errorCases: Map<String, RequestBuilder> =
            mapOf(
                "401 인증 없음" to get("/secured/member"),
                "403 권한 부족" to get("/secured/admin").with(user("member")),
                "404 없는 경로" to get("/examples/nothing-here"),
                "409 업무 오류" to fail("conflict"),
                "500 예상 못한 오류" to fail("boom"),
                "400 본문 검증" to postJson("/examples", """{"name":"","code":"ab"}"""),
                "400 필수 필드 누락" to postJson("/examples/counts", "{}"),
                "400 JSON 구문 오류" to postJson("/examples", "{broken"),
            )

        @JvmStatic
        fun errorRequests(): Stream<Arguments> =
            errorCases.map { (name, request) -> arguments(named(name, request)) }.stream()
    }
}
