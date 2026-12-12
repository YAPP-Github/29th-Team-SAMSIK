package com.samsik.global.security

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.head
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private const val UNAUTHORIZED_DETAIL = "로그인이 필요합니다."
private const val FORBIDDEN_DETAIL = "접근 권한이 없습니다."

@SpringBootTest(properties = ["spring.profiles.active=", "app.cors.allowed-origins="])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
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

    @Test
    fun `health는 인증 없이 200이다`() {
        mockMvc.get("/actuator/health").andExpect { status { isOk() } }
        mockMvc.head("/actuator/health").andExpect { status { isOk() } }
    }

    @Test
    fun `health 이외의 actuator 경로는 인증 없이 닫혀 있다`() {
        listOf(
            "/actuator",
            "/actuator/env",
            "/actuator/info",
            "/actuator/beans",
            "/actuator/health/liveness",
            "/actuator/health/",
        ).forEach { path ->
            unauthorized(mockMvc.get(path).andReturn().response, path)
        }
    }

    @Test
    fun `인증 없이 보호 경로에 접근하면 공통 오류 형식의 401이다`() {
        unauthorized(mockMvc.get("/secured/member").andReturn().response, "/secured/member")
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
    fun `401은 Accept와 무관하게 problem json이고 인증 방식 힌트 헤더가 없다`() {
        listOf(MediaType.TEXT_HTML, MediaType.APPLICATION_XML, MediaType.ALL).forEach { accept ->
            val response =
                mockMvc.get("/secured/member") { this.accept = accept }.andReturn().response
            unauthorized(response, "/secured/member")
            assertNull(response.getHeader("WWW-Authenticate"))
        }
    }

    @Test
    fun `401 응답은 요청을 저장하거나 세션과 쿠키를 만들지 않는다`() {
        val result = mockMvc.get("/secured/member").andReturn()
        assertEquals(401, result.response.status)
        assertNull(result.request.getSession(false))
        assertNull(result.response.getHeader("Set-Cookie"))
    }

    @Test
    fun `경로가 없어도 인증 없이는 404가 아니라 401이다`() {
        unauthorized(mockMvc.get("/nope").andReturn().response, "/nope")
        unauthorized(mockMvc.get("/").andReturn().response, "/")
    }

    @Test
    fun `허용하지 않는 메서드도 인증 없이는 405가 아니라 401이다`() {
        listOf(HttpMethod.PUT, HttpMethod.DELETE, HttpMethod.PATCH).forEach { method ->
            val response = mockMvc.request(method, "/secured/member").andReturn().response
            unauthorized(response, "/secured/member")
        }
    }

    @Test
    fun `form login과 basic과 logout 기본 동작이 꺼져 있다`() {
        unauthorized(mockMvc.get("/login").andReturn().response, "/login")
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
    @WithMockUser
    fun `인증된 사용자는 보호 경로에 접근하고 세션과 쿠키가 만들어지지 않는다`() {
        val result = mockMvc.get("/secured/member").andReturn()
        assertEquals(200, result.response.status)
        assertNull(result.request.getSession(false))
        assertNull(result.response.getHeader("Set-Cookie"))
    }

    @Test
    @WithMockUser
    fun `인증된 사용자도 없는 경로는 404 공통 오류이다`() {
        assertProblem(
            mockMvc.get("/nope").andReturn().response,
            jsonMapper,
            HttpStatus.NOT_FOUND,
            "NOT_FOUND",
            "요청한 경로를 찾을 수 없습니다.",
            "/nope",
        )
    }

    @Test
    @WithMockUser
    fun `역할이 없는 인증 사용자는 공통 오류 형식의 403이다`() {
        assertProblem(
            mockMvc.get("/secured/admin").andReturn().response,
            jsonMapper,
            HttpStatus.FORBIDDEN,
            "ACCESS_DENIED",
            FORBIDDEN_DETAIL,
            "/secured/admin",
        )
    }

    @Test
    fun `역할이 필요한 경로에 인증이 없으면 403이 아니라 401이다`() {
        unauthorized(mockMvc.get("/secured/admin").andReturn().response, "/secured/admin")
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `필요한 역할이 있으면 통과한다`() {
        mockMvc.get("/secured/admin").andExpect { status { isOk() } }
    }

    @Test
    fun `공개 경로에서 메서드 보안이 거절해도 인증이 없으면 401이고 있으면 403이다`() {
        unauthorized(mockMvc.get("/examples/admin").andReturn().response, "/examples/admin")
        val denied =
            mockMvc.get("/examples/admin") { with(user("member")) }.andReturn().response
        assertProblem(
            denied,
            jsonMapper,
            HttpStatus.FORBIDDEN,
            "ACCESS_DENIED",
            FORBIDDEN_DETAIL,
            "/examples/admin",
        )
    }

    @Test
    fun `401 본문은 처리기가 만드는 404 본문과 같은 필드 구성이다`() {
        val denied =
            jsonMapper.readTree(
                mockMvc
                    .get("/secured/member")
                    .andReturn()
                    .response.contentAsByteArray,
            )
        val notFound =
            jsonMapper.readTree(
                mockMvc
                    .get("/examples/nope")
                    .andReturn()
                    .response.contentAsByteArray,
            )

        fun keys(node: JsonNode) = node.propertyNames().asSequence().toList()
        assertEquals(keys(notFound), keys(denied))
    }

    @Test
    fun `응답에 예외 메시지나 내부 정보가 담기지 않는다`() {
        val body =
            mockMvc
                .get("/secured/member")
                .andReturn()
                .response.contentAsString
        assertFalse(
            listOf("Exception", "AuthenticationCredentialsNotFound", "org.springframework").any {
                it in
                    body
            },
        )
    }

    @Test
    fun `인증된 사용자도 health 이외의 actuator 경로는 403이다`() {
        listOf("/actuator/env", "/actuator/health/liveness", "/actuator/beans").forEach { path ->
            mockMvc
                .get(path) { with(user("member").roles("ADMIN")) }
                .andExpect { status { isForbidden() } }
        }
    }
}
