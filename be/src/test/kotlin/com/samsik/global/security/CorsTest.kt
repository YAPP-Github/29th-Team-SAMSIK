package com.samsik.global.security

import com.samsik.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val APP = "https://app.example.com"
private const val ADMIN = "https://admin.example.com:8443"

@IntegrationTest
class CorsTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private fun preflight(
        origin: String,
        method: String = "POST",
        headers: String = "content-type",
        path: String = "/secured/member",
    ): MockHttpServletResponse =
        mockMvc
            .options(path) {
                header(HttpHeaders.ORIGIN, origin)
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, headers)
            }.andReturn()
            .response

    @Test
    fun `허용한 origin의 preflight는 인증 없이 통과하고 정확한 값을 돌려준다`() {
        val response = preflight(APP)
        assertEquals(200, response.status)
        assertEquals(APP, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
        assertEquals(
            "GET,POST,OPTIONS",
            response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS),
        )
        assertEquals("content-type", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
        assertEquals("3600", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE))
        assertTrue(response.getHeaders(HttpHeaders.VARY).contains("Origin"))
    }

    @Test
    fun `포트까지 정확히 일치하는 두 번째 origin과 Authorization 헤더 요청도 preflight를 통과한다`() {
        assertEquals(ADMIN, preflight(ADMIN).getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        assertEquals(200, preflight(APP, headers = "authorization, content-type").status)
    }

    @Test
    fun `허용하지 않은 origin은 preflight와 실제 요청 모두 거절하고 CORS 헤더를 주지 않는다`() {
        listOf(
            "https://evil.example.com",
            "http://app.example.com",
            "https://app.example.com:444",
            "https://app.example.com.evil.com",
            "https://evilapp.example.com",
            "null",
        ).forEach { origin ->
            val pre = preflight(origin)
            assertEquals(403, pre.status, origin)
            assertNull(pre.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN), origin)
            val actual =
                mockMvc
                    .get("/secured/member") { header(HttpHeaders.ORIGIN, origin) }
                    .andReturn()
                    .response
            assertEquals(403, actual.status, origin)
            assertNull(actual.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN), origin)
        }
    }

    @Test
    fun `허용하지 않은 메서드와 헤더의 preflight는 거절한다`() {
        assertEquals(403, preflight(APP, method = "PUT").status)
        assertEquals(403, preflight(APP, method = "DELETE").status)
        assertEquals(403, preflight(APP, headers = "x-custom").status)
    }

    @Test
    fun `허용한 origin의 인증 실패 응답에도 CORS 헤더가 붙어 FE가 본문을 읽을 수 있다`() {
        val response =
            mockMvc
                .get("/secured/member") { header(HttpHeaders.ORIGIN, APP) }
                .andReturn()
                .response
        assertEquals(401, response.status)
        assertEquals(APP, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
    }

    @Test
    fun `권한 부족 403과 없는 경로 404에도 CORS 헤더가 붙는다`() {
        val forbidden =
            mockMvc
                .get("/secured/admin") {
                    header(HttpHeaders.ORIGIN, APP)
                    with(user("member").roles("USER"))
                }.andReturn()
                .response
        assertEquals(403, forbidden.status)
        assertEquals(APP, forbidden.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))

        val notFound =
            mockMvc
                .get("/no-such-path") {
                    header(HttpHeaders.ORIGIN, APP)
                    with(user("member").roles("USER"))
                }.andReturn()
                .response
        assertEquals(404, notFound.status)
        assertEquals(APP, notFound.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
    }
}
