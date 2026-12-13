package com.samsik.global.security

import com.samsik.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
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

private const val UNAUTHORIZED_DETAIL = "로그인이 필요합니다."
private const val FORBIDDEN_DETAIL = "접근 권한이 없습니다."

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
        jsonMapper,
        HttpStatus.UNAUTHORIZED,
        "AUTHENTICATION_REQUIRED",
        UNAUTHORIZED_DETAIL,
        instance,
    )

    private fun forbidden(
        response: MockHttpServletResponse,
        instance: String,
    ) = assertProblem(
        response,
        jsonMapper,
        HttpStatus.FORBIDDEN,
        "ACCESS_DENIED",
        FORBIDDEN_DETAIL,
        instance,
    )

    private fun get(path: String) = mockMvc.get(path).andReturn().response

    @Test
    fun `health는 인증 없이 200이다`() {
        mockMvc.get("/actuator/health").andExpect { status { isOk() } }
        mockMvc.head("/actuator/health").andExpect { status { isOk() } }
    }

    @Test
    fun `liveness는 GET만 인증 없이 200이고 본문에 상세가 없다`() {
        mockMvc.get("/actuator/health/liveness").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
            jsonPath("$.components") { doesNotExist() }
        }
        unauthorized(
            mockMvc.head("/actuator/health/liveness").andReturn().response,
            "/actuator/health/liveness",
        )
        unauthorized(
            mockMvc.post("/actuator/health/liveness").andReturn().response,
            "/actuator/health/liveness",
        )
    }

    @Test
    fun `응답에 보안 헤더가 붙는다`() {
        listOf("/actuator/health", "/nope").forEach { path ->
            val response = get(path)
            assertEquals("nosniff", response.getHeader("X-Content-Type-Options"), path)
            assertEquals("DENY", response.getHeader("X-Frame-Options"), path)
            assertEquals("no-referrer", response.getHeader("Referrer-Policy"), path)
            assertEquals(
                "frame-ancestors 'none'",
                response.getHeader("Content-Security-Policy"),
                path,
            )
        }
    }

    @Test
    fun `health 이외의 actuator 경로는 인증이 없으면 401이고 인증이 있어도 403이다`() {
        listOf(
            "/actuator",
            "/actuator/env",
            "/actuator/info",
            "/actuator/beans",
            "/actuator/health/readiness",
            "/actuator/health/liveness/",
            "/actuator/health/",
        ).forEach { path ->
            unauthorized(get(path), path)
            forbidden(
                mockMvc.get(path) { with(user("member").roles("ADMIN")) }.andReturn().response,
                path,
            )
        }
    }

    @Test
    fun `명세와 Swagger UI 경로는 프로파일이 없으면 닫혀 있다`() {
        listOf(
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/swagger-ui/index.html",
            "/swagger-ui.html",
        ).forEach { path -> unauthorized(get(path), path) }
    }

    @Test
    fun `인증 없이 보호 경로에 접근하면 Accept와 무관하게 공통 오류 형식의 401이고 세션과 헤더 힌트가 없다`() {
        val accepts = listOf(null, MediaType.TEXT_HTML, MediaType.APPLICATION_XML, MediaType.ALL)
        accepts.forEach { accept ->
            val result =
                mockMvc.get("/secured/member") { accept?.let { this.accept = it } }.andReturn()
            unauthorized(result.response, "/secured/member")
            assertNull(result.response.getHeader("WWW-Authenticate"))
            assertNull(result.response.getHeader("Set-Cookie"))
            assertNull(result.request.getSession(false))
        }
    }

    @Test
    fun `POST도 CSRF 검사 없이 401이다`() {
        val response =
            mockMvc
                .post("/secured/member") {
                    contentType = MediaType.APPLICATION_JSON
                    content = "{}"
                }.andReturn()
                .response
        unauthorized(response, "/secured/member")
    }

    @Test
    fun `없는 경로와 허용하지 않는 메서드도 인증 없이는 404나 405가 아니라 401이다`() {
        unauthorized(get("/nope"), "/nope")
        unauthorized(get("/"), "/")
        listOf(HttpMethod.PUT, HttpMethod.DELETE, HttpMethod.PATCH).forEach { method ->
            val response = mockMvc.request(method, "/secured/member").andReturn().response
            unauthorized(response, "/secured/member")
        }
    }

    @Test
    fun `form login과 basic과 logout 기본 동작이 꺼져 있다`() {
        unauthorized(get("/login"), "/login")
        unauthorized(mockMvc.post("/login").andReturn().response, "/login")
        unauthorized(mockMvc.post("/logout").andReturn().response, "/logout")
        val basic =
            mockMvc
                .get("/secured/member") { header("Authorization", "Basic dXNlcjpwYXNz") }
                .andReturn()
                .response
        unauthorized(basic, "/secured/member")
        assertNull(basic.getHeader("WWW-Authenticate"))
    }

    @Test
    fun `인증된 사용자는 보호 경로에 접근하고 세션과 쿠키가 만들어지지 않는다`() {
        val result = mockMvc.get("/secured/member") { with(user("member")) }.andReturn()
        assertEquals(200, result.response.status)
        assertNull(result.request.getSession(false))
        assertNull(result.response.getHeader("Set-Cookie"))
    }

    @Test
    fun `인증된 사용자도 없는 경로는 404 공통 오류이다`() {
        assertProblem(
            mockMvc.get("/nope") { with(user("member")) }.andReturn().response,
            jsonMapper,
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

    @Test
    fun `공개 경로에서 메서드 보안이 거절해도 인증이 없으면 401이고 있으면 403이다`() {
        unauthorized(get("/examples/admin"), "/examples/admin")
        forbidden(
            mockMvc.get("/examples/admin") { with(user("member")) }.andReturn().response,
            "/examples/admin",
        )
    }
}
