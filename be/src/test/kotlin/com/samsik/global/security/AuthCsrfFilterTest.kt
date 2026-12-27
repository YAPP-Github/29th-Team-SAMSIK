package com.samsik.global.security

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthCsrfFilterTest {
    private val jsonMapper = JsonMapper.builder().build()

    private fun request(
        scheme: String,
        host: String,
        port: Int,
        origin: String?,
    ): MockHttpServletRequest =
        MockHttpServletRequest("POST", "/auth/refresh").apply {
            this.scheme = scheme
            serverName = host
            serverPort = port
            if (origin != null) addHeader("Origin", origin)
        }

    private fun invoke(
        request: MockHttpServletRequest,
    ): Pair<MockHttpServletResponse, MockFilterChain> {
        val response = MockHttpServletResponse()
        val chain = MockFilterChain()
        AuthCsrfFilter(
            setOf("https://app.example.com"),
            jsonMapper,
        ).doFilter(request, response, chain)
        return response to chain
    }

    @ParameterizedTest(name = "{0}://{1}:{2} Origin={3}")
    @CsvSource(
        "https,api.example.com,443,http://api.example.com",
        "https,api.example.com,443,https://evil.example.com",
        "https,api.example.com,443,https://sub.api.example.com",
        "http,localhost,8080,http://localhost:8081",
        "http,localhost,8080,http://localhost",
        "http,localhost,8080,",
    )
    fun `같은 출처 판정은 스킴과 호스트와 포트를 모두 비교한다`(
        scheme: String,
        host: String,
        port: Int,
        origin: String?,
    ) {
        val (response, chain) = invoke(request(scheme, host, port, origin))
        val body = response.contentAsString
        assertEquals(403, response.status, body)
        assertEquals("application/problem+json", response.contentType, body)
        assertTrue(body.contains("AUTH_CSRF_REJECTED"), body)
        assertNull(chain.request)
    }

    @ParameterizedTest(name = "{0}://{1}:{2} Origin={3}")
    @CsvSource(
        "http,localhost,80,http://localhost",
        "https,api.example.com,443,https://api.example.com",
        "https,API.EXAMPLE.COM,443,https://api.example.com",
        "http,localhost,8080,http://localhost:8080",
    )
    fun `스킴과 호스트와 포트가 모두 같으면 헤더 없이 통과한다`(
        scheme: String,
        host: String,
        port: Int,
        origin: String,
    ) {
        val (response, chain) = invoke(request(scheme, host, port, origin))
        assertEquals(200, response.status)
        assertNotNull(chain.request)
    }
}
