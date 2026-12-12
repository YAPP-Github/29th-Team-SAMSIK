package com.samsik.global.web

import com.samsik.IntegrationTest
import com.samsik.RawHttp
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val HEADER = "X-Request-Id"

@IntegrationTest
@ExtendWith(OutputCaptureExtension::class)
class RequestIdTest(
    @LocalServerPort private val port: Int,
    @Autowired private val mockMvc: MockMvc,
) {
    private val http = RawHttp(port)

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
        val second = idOf("/examples")
        assertTrue(isGenerated(first), "$first")
        assertNotEquals(first, second)
    }

    @Test
    fun `안전한 형식의 요청 헤더는 그대로 돌려준다`() {
        listOf("abcd1234", "Req.ID_with-chars.123", "a".repeat(64), "0123-4567-89ab").forEach {
            assertEquals(it, idOf("/examples", it))
        }
    }

    @Test
    fun `형식에 맞지 않는 요청 헤더는 버리고 새로 만든다`() {
        listOf(
            "short",
            "1234567",
            "a".repeat(65),
            "a".repeat(5000),
            "abcd 1234",
            "abcd1234\r\nSet-Cookie: pwn=1",
            "abcd1234\nSet-Cookie: pwn=1",
            "abcd1234<script>",
            "abcd1234;x=y",
            "한글한글한글한글한글",
            "abcd１２３４",
            "../../etc/passwd",
            "%0d%0aSet-Cookie:pwn",
            "",
        ).forEach { incoming ->
            val response =
                mockMvc.get("/examples") { header(HEADER, incoming) }.andReturn().response
            val id = response.getHeader(HEADER)
            assertTrue(isGenerated(id), "incoming=$incoming id=$id")
            assertNull(response.getHeader("Set-Cookie"), incoming)
        }
    }

    @Test
    fun `401과 403과 404 응답에도 요청 ID가 붙는다`() {
        assertTrue(isGenerated(idOf("/secured/member")))
        assertEquals("trace-0001", idOf("/secured/member", "trace-0001"))
        assertEquals("trace-0002", idOf("/examples/missing", "trace-0002"))
        assertEquals("trace-0003", idOf("/examples/nope", "trace-0003"))
        assertEquals("trace-0004", idOf("/examples/boom", "trace-0004"))
    }

    @Test
    fun `CORS preflight 응답에도 요청 ID가 붙는다`() {
        val response =
            mockMvc
                .options("/secured/member") {
                    header(HttpHeaders.ORIGIN, "https://app.example.com")
                    header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                    header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
                }.andReturn()
                .response
        assertEquals(200, response.status)
        assertTrue(isGenerated(response.getHeader(HEADER)))
    }

    @Test
    fun `허용한 origin의 응답은 요청 ID 헤더를 노출한다`() {
        val response =
            mockMvc
                .get("/secured/member") { header(HttpHeaders.ORIGIN, "https://app.example.com") }
                .andReturn()
                .response
        assertEquals(401, response.status)
        assertEquals(HEADER, response.getHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS))
        assertNotNull(response.getHeader(HEADER))
    }

    @Test
    fun `요청 처리 중에는 MDC에 요청 ID가 있고 정상이든 예외든 끝나면 비워진다`() {
        val body =
            mockMvc
                .get("/examples/request-id") { header(HEADER, "mdc-test-0001") }
                .andReturn()
                .response
                .contentAsString
        assertTrue(body.contains("mdc-test-0001"), body)
        assertNull(MDC.get("requestId"))
        mockMvc.get("/examples/boom") { header(HEADER, "mdc-test-0002") }.andReturn()
        assertNull(MDC.get("requestId"))
    }

    @Test
    fun `콘솔 로그에 요청 ID가 찍힌다`(output: CapturedOutput) {
        mockMvc.get("/examples/boom") { header(HEADER, "log-corr-0001") }.andReturn()
        val line = output.all.lines().firstOrNull { "예상하지 못한 오류" in it }
        assertNotNull(line, output.all)
        assertTrue("[log-corr-0001]" in line, line)
    }

    @Test
    fun `요청 ID가 없는 로그는 빈 대괄호다`(output: CapturedOutput) {
        LoggerFactory.getLogger("com.samsik.test").info("outside-request-marker")
        val line = output.all.lines().first { "outside-request-marker" in it }
        assertTrue("[] " in line, line)
    }

    @Test
    fun `실제 서버에서 헤더 주입 시도는 응답에 반영되지 않는다`() {
        val injections =
            listOf(
                "X-Request-Id: abcd1234\rSet-Cookie: pwn=1",
                "X-Request-Id: abcd1234%0d%0aSet-Cookie: pwn=1",
                "X-Request-Id: ${"한글".repeat(8)}",
            )
        injections.forEach { header ->
            val bytes = http.send(http.request("GET", "/examples", header))
            val text = bytes.toString(Charsets.ISO_8859_1)
            assertFalse("pwn" in text.substringBefore("\r\n\r\n"), text)
            val line = text.lines().firstOrNull { it.startsWith("X-Request-Id:") }
            if (line != null) {
                assertTrue(isGenerated(line.substringAfter(':').trim()), line)
            }
        }
    }

    @Test
    fun `실제 서버에서 중복 헤더는 첫 값만 보고 불량이면 새로 만든다`() {
        val good =
            http.exchange(
                http.request("GET", "/examples", "X-Request-Id: goodgood1", "X-Request-Id: x"),
            )
        assertEquals("goodgood1", good.headers["x-request-id"])
        val bad =
            http.exchange(
                http.request("GET", "/examples", "X-Request-Id: x", "X-Request-Id: goodgood1"),
            )
        assertTrue(isGenerated(bad.headers["x-request-id"]))
    }
}
