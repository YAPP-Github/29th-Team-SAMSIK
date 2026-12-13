package com.samsik.global.security

import com.samsik.IntegrationTest
import com.samsik.assertProblem
import jakarta.servlet.DispatcherType
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.head
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.request
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertNull

@IntegrationTest
class SecurityChainTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private fun unauthorized(
        response: MockHttpServletResponse,
        instance: String,
    ) = assertProblem(
        response,
        HttpStatus.UNAUTHORIZED,
        "AUTHENTICATION_REQUIRED",
        "로그인이 필요합니다.",
        instance,
    )

    private fun forbidden(
        response: MockHttpServletResponse,
        instance: String,
    ) = assertProblem(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "접근 권한이 없습니다.", instance)

    private fun get(path: String) = mockMvc.get(path).andReturn().response

    @Test
    fun `health는 인증 없이 200이고 본문은 상태와 그룹 이름뿐이다`() {
        val body = mockMvc.get("/actuator/health").andExpect { status { isOk() } }.andReturn()
        val json = jsonMapper.readTree(body.response.contentAsByteArray)
        assertEquals("UP", json.path("status").asString())
        assertEquals(setOf("status", "groups"), json.propertyNames().asSequence().toSet())
        mockMvc.head("/actuator/health").andExpect { status { isOk() } }
    }

    @Test
    fun `liveness는 GET만 인증 없이 200이고 본문에 상세가 없다`() {
        mockMvc.get("/actuator/health/liveness").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
            jsonPath("$.components") { doesNotExist() }
        }
        val path = "/actuator/health/liveness"
        unauthorized(mockMvc.head(path).andReturn().response, path)
        unauthorized(mockMvc.post(path).andReturn().response, path)
    }

    @Test
    fun `응답에 보안 헤더가 붙는다`() {
        val response = get("/nope")
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"))
        assertEquals("DENY", response.getHeader("X-Frame-Options"))
        assertEquals("no-referrer", response.getHeader("Referrer-Policy"))
        assertEquals("frame-ancestors 'none'", response.getHeader("Content-Security-Policy"))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/actuator/env",
            "/actuator/health/readiness",
            "/actuator/health/liveness/",
            "/actuator/health/",
        ],
    )
    fun `health 이외의 actuator 경로는 인증이 없으면 401이고 인증이 있어도 403이다`(path: String) {
        unauthorized(get(path), path)
        forbidden(
            mockMvc.get(path) { with(user("member").roles("ADMIN")) }.andReturn().response,
            path,
        )
    }

    @Test
    fun `명세와 Swagger UI 경로는 속성을 켜지 않으면 닫혀 있다`() {
        unauthorized(get("/v3/api-docs"), "/v3/api-docs")
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(
        "Accept,text/html",
        "Accept,*/*",
        "Authorization,Basic dXNlcjpwYXNz",
    )
    fun `인증 없는 보호 경로 접근은 헤더와 무관하게 401이고 세션과 헤더 힌트가 없다`(
        name: String,
        value: String,
    ) {
        val result = mockMvc.get("/secured/member") { header(name, value) }.andReturn()
        unauthorized(result.response, "/secured/member")
        assertNull(result.response.getHeader("WWW-Authenticate"))
        assertNull(result.response.getHeader("Set-Cookie"))
        assertNull(result.request.getSession(false))
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource("GET,/nope", "PUT,/secured/member", "GET,/login", "POST,/logout")
    fun `없는 경로와 허용하지 않는 메서드와 login과 logout도 인증 없이는 401이다`(
        method: String,
        path: String,
    ) {
        unauthorized(mockMvc.request(HttpMethod.valueOf(method), path).andReturn().response, path)
    }

    @Test
    fun `ERROR 디스패치도 error 경로 밖에서는 인증이 필요하다`() {
        val response =
            mockMvc
                .get("/secured/member") {
                    with { request -> request.also { it.dispatcherType = DispatcherType.ERROR } }
                }.andReturn()
                .response
        unauthorized(response, "/secured/member")
    }

    @Test
    fun `인증된 사용자는 세션 없이 보호 경로에 접근하고 없는 경로는 404 공통 오류이다`() {
        val result = mockMvc.get("/secured/member") { with(user("member")) }.andReturn()
        assertEquals(200, result.response.status)
        assertNull(result.request.getSession(false))
        assertNull(result.response.getHeader("Set-Cookie"))
        assertProblem(
            mockMvc.get("/nope") { with(user("member")) }.andReturn().response,
            HttpStatus.NOT_FOUND,
            "NOT_FOUND",
            "요청한 경로를 찾을 수 없습니다.",
            "/nope",
        )
    }

    @Test
    fun `역할이 필요한 경로는 인증이 없으면 401이고 역할이 없으면 403이며 역할이 있으면 통과한다`() {
        unauthorized(get("/secured/admin"), "/secured/admin")
        forbidden(
            mockMvc.get("/secured/admin") { with(user("member")) }.andReturn().response,
            "/secured/admin",
        )
        mockMvc
            .get("/secured/admin") { with(user("admin").roles("ADMIN")) }
            .andExpect { status { isOk() } }
    }
}
