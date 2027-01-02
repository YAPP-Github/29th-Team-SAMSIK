package com.samsik.global.monitoring

import com.samsik.IntegrationTest
import com.samsik.RawHttp
import com.samsik.SentryOutbox
import com.samsik.assertNoLeak
import com.samsik.httpRequest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@IntegrationTest
class SentryReportingTest(
    @LocalServerPort port: Int,
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val outbox: SentryOutbox,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private val http = RawHttp(port)

    @BeforeEach
    fun clear() = outbox.clear()

    private fun fail(kind: String) = mockMvc.get("/examples/fail") { param("kind", kind) }

    private fun singleEvent(): JsonNode {
        assertEquals(1, outbox.events.size, outbox.events.toString())
        return jsonMapper.readTree(outbox.events.single())
    }

    private fun exceptionTypes(event: JsonNode) =
        event
            .path("exception")
            .path("values")
            .values()
            .map { it.path("type").asString() }

    @ParameterizedTest(name = "{0} -> {1} {2}")
    @CsvSource(
        "boom,IllegalStateException,INTERNAL_SERVER_ERROR",
        "not-null,DataIntegrityViolationException,INTERNAL_SERVER_ERROR",
        "not-writable,HttpMessageNotWritableException,INTERNAL_SERVER_ERROR",
        "resource,DataAccessResourceFailureException,SERVICE_UNAVAILABLE",
        "tx-create,CannotCreateTransactionException,SERVICE_UNAVAILABLE",
        "upstream,BusinessException,EXAMPLE_UPSTREAM_FAILED",
    )
    fun `5xx는 예외 타입과 code와 경로 템플릿으로 한 번만 전송한다`(
        kind: String,
        type: String,
        code: String,
    ) {
        fail(kind)
        val event = singleEvent()
        assertTrue(type in exceptionTypes(event), event.toString())
        assertEquals(code, event.path("tags").path("error.code").asString())
        assertEquals("/examples/fail", event.path("transaction").asString())
        assertEquals("test", event.path("environment").asString())
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource("missing", "conflict", "unique", "optimistic", "status", "error-response")
    fun `4xx는 전송하지 않는다`(kind: String) {
        fail(kind)
        assertEquals(emptyList(), outbox.events)
    }

    @Test
    fun `컨트롤러가 던진 인증 예외 401은 전송하지 않는다`() {
        fail("unauthenticated").andExpect { status { isUnauthorized() } }
        assertEquals(emptyList(), outbox.events)
    }

    @Test
    fun `메서드 권한 부족 403은 전송하지 않는다`() {
        mockMvc
            .get("/secured/admin") { with(user("member")) }
            .andExpect { status { isForbidden() } }
        assertEquals(emptyList(), outbox.events)
    }

    @Test
    fun `스택이 없는 업무 예외는 code로 묶는다`() {
        fail("upstream")
        val fingerprint = singleEvent().path("fingerprint").values().map { it.asString() }
        assertTrue("EXAMPLE_UPSTREAM_FAILED" in fingerprint, fingerprint.toString())
    }

    @Test
    fun `컨트롤러 이전 필터에서 난 예외도 전송하고 메시지는 지운다`() {
        http.exchange(httpRequest("GET", "/fixtures/filter/throw"))
        val event = singleEvent()
        assertTrue("IllegalStateException" in exceptionTypes(event))
        assertTrue(event.path("transaction").isMissingNode, event.toString())
        assertNoLeak(outbox.events.single(), "filter-secret-detail")
    }

    @Test
    fun `예외 없이 sendError로 만든 5xx도 code로 전송한다`() {
        http.exchange(httpRequest("GET", "/fixtures/filter/send-error"))
        val event = singleEvent()
        assertEquals("SERVICE_UNAVAILABLE", event.path("tags").path("error.code").asString())
        assertEquals("SERVICE_UNAVAILABLE", event.path("message").path("formatted").asString())
        assertEquals("error", event.path("level").asString())
    }

    @Test
    fun `이벤트에 예외 메시지와 헤더와 쿠키와 쿼리와 사용자 정보가 없고 요청 ID는 있다`() {
        http.exchange(
            httpRequest(
                "GET",
                "/examples/fail?kind=tx-create&phone=01012345678",
                "X-Request-Id: sentry-corr-01",
                "Authorization: Bearer token-secret-value",
                "Cookie: refresh_token=cookie-secret-value",
                "User-Agent: agent-secret-value",
                "X-Forwarded-For: 203.0.113.77",
            ),
        )
        assertEquals("sentry-corr-01", singleEvent().path("tags").path("requestId").asString())
        assertNoLeak(
            outbox.events.single(),
            "pool exhausted detail",
            "01012345678",
            "token-secret-value",
            "cookie-secret-value",
            "agent-secret-value",
            "203.0.113.77",
        )
    }

    @Test
    fun `로그인 사용자의 5xx에도 사용자 정보가 없다`() {
        mockMvc.get("/examples/fail") {
            param("kind", "boom")
            with(user("member-secret-name"))
        }
        singleEvent()
        assertNoLeak(outbox.events.single(), "member-secret-name")
    }
}
