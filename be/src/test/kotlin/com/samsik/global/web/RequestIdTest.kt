package com.samsik.global.web

import com.samsik.IntegrationTest
import com.samsik.fixture.LOG_MARKER
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val HEADER = "X-Request-Id"

@IntegrationTest
@ExtendWith(OutputCaptureExtension::class)
class RequestIdTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private fun idOf(
        path: String,
        incoming: String? = null,
    ): String? =
        mockMvc
            .get(path) { incoming?.let { header(HEADER, it) } }
            .andReturn()
            .response
            .getHeader(HEADER)

    private fun isGenerated(id: String?) =
        id != null && runCatching { UUID.fromString(id) }.isSuccess

    @Test
    fun `헤더가 없으면 UUID를 만들어 응답 헤더에 넣는다`() {
        val first = idOf("/examples")
        assertTrue(isGenerated(first), "$first")
        assertNotEquals(first, idOf("/examples"))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "abcd1234",
            "Req.ID_with-chars.123",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        ],
    )
    fun `안전한 형식의 요청 헤더는 그대로 돌려준다`(id: String) {
        assertEquals(id, idOf("/examples", id))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "1234567",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            "abcd 1234",
            "abcd1234\r\nSet-Cookie: pwn=1",
            "한글한글한글한글한글",
        ],
    )
    fun `형식에 맞지 않는 요청 헤더는 버리고 새로 만든다`(incoming: String) {
        val response = mockMvc.get("/examples") { header(HEADER, incoming) }.andReturn().response
        assertTrue(isGenerated(response.getHeader(HEADER)), "incoming=$incoming")
        assertNull(response.getHeader("Set-Cookie"))
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource("/secured/member", "/examples/fail?kind=boom")
    fun `401과 500 응답에도 요청 ID가 붙는다`(path: String) {
        assertEquals("trace-0001", idOf(path, "trace-0001"))
    }

    @Test
    fun `요청 ID는 로그에 찍히고 요청이 정상이든 예외든 끝나면 MDC에서 사라진다`(output: CapturedOutput) {
        assertEquals("log-corr-0001", idOf("/examples/log", "log-corr-0001"))
        assertNull(MDC.get("requestId"))
        idOf("/examples/fail?kind=boom", "log-corr-0002")
        assertNull(MDC.get("requestId"))
        assertTrue("[log-corr-0001]" in output.all.lines().first { LOG_MARKER in it })
    }

    @Test
    fun `요청 ID가 없는 로그는 빈 대괄호다`(output: CapturedOutput) {
        LoggerFactory.getLogger("com.samsik.test").info("outside-request-marker")
        assertTrue("[] " in output.all.lines().first { "outside-request-marker" in it })
    }
}
