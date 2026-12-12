package com.samsik.global.exception

import com.samsik.IntegrationTest
import com.samsik.RawHttp
import com.samsik.RawResponse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.boot.test.web.server.LocalServerPort
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@IntegrationTest
@ExtendWith(OutputCaptureExtension::class)
class ContainerErrorTest(
    @LocalServerPort private val port: Int,
) {
    private val jsonMapper = JsonMapper.builder().build()

    private val http = RawHttp(port)

    private fun send(request: String) = http.send(request)

    private fun request(
        method: String,
        path: String,
        vararg headers: String,
    ) = http.request(method, path, *headers)

    private fun problem(
        raw: String,
        status: Int,
        code: String,
    ): Pair<RawResponse, JsonNode> {
        val response = http.exchange(raw)
        assertEquals(status, response.status, response.body)
        assertTrue(
            response.contentType.orEmpty().startsWith("application/problem+json"),
            "content-type=${response.contentType} body=${response.body}",
        )
        val body = jsonMapper.readTree(response.body)
        assertEquals(status, body.path("status").asInt())
        assertEquals(code, body.path("code").asString())
        assertEquals(frameworkDetail(status), body.path("detail").asString())
        assertTrue(body.path("title").asString().isNotBlank())
        val allowed = setOf("status", "title", "detail", "instance", "code")
        assertEquals(allowed, body.propertyNames().asSequence().toSet(), response.body)
        return response to body
    }

    @Test
    fun `sendError로 시작한 ERROR 디스패치는 Accept와 무관하게 원래 상태를 유지한 problem json이고 요청 ID를 이어받는다`() {
        listOf(null, "text/html").forEach { accept ->
            val headers =
                listOfNotNull("X-Request-Id: err-dispatch-1", accept?.let { "Accept: $it" })
            val (response, body) =
                problem(
                    request("GET", "/fixtures/filter/send-error", *headers.toTypedArray()),
                    503,
                    "SERVICE_UNAVAILABLE",
                )
            assertEquals("/fixtures/filter/send-error", body.path("instance").asString())
            assertEquals("err-dispatch-1", response.headers["x-request-id"], "accept=$accept")
        }
    }

    @Test
    fun `필터에서 던진 예외는 500 problem json이고 원인을 노출하지 않는다`() {
        val (response, _) =
            problem(request("GET", "/fixtures/filter/throw"), 500, "INTERNAL_SERVER_ERROR")
        assertFalse(response.body.contains("filter-secret-detail"))
        assertNotNull(response.headers["x-request-id"])
    }

    @Test
    fun `ERROR 디스패치에서 남기는 오류 로그에도 요청 ID가 찍힌다`(output: CapturedOutput) {
        problem(
            request("GET", "/fixtures/filter/throw", "X-Request-Id: err-log-0001"),
            500,
            "INTERNAL_SERVER_ERROR",
        )
        val line = output.all.lines().firstOrNull { "컨테이너 수준 오류" in it }
        assertNotNull(line, output.all)
        assertTrue("[err-log-0001]" in line, line)
    }

    @Test
    fun `보안 방화벽이 거절한 요청은 ERROR 디스패치로 400 problem json이다`() {
        problem(request("FOO", "/examples"), 400, "BAD_REQUEST")
        problem(request("GET", "/examples;x=1"), 400, "BAD_REQUEST")
        problem(request("GET", "/examples/../examples"), 400, "BAD_REQUEST")
    }

    @Test
    fun `error 경로를 직접 호출하면 인증이 필요하다`() {
        problem(request("GET", "/error"), 401, "AUTHENTICATION_REQUIRED")
        problem(request("POST", "/error"), 401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `디스패치 전에 Tomcat이 거절하는 잘못된 URL도 problem json이다`() {
        val (response, pct) = problem(request("GET", "/%zz"), 400, "BAD_REQUEST")
        assertEquals("/%25zz", pct.path("instance").asString())
        assertNull(response.headers["x-request-id"])
        problem(request("GET", "/examples/%ff"), 400, "BAD_REQUEST")
        problem(request("GET", "/exam\u0001ples"), 400, "BAD_REQUEST")
        problem(request("GET", "/examples%2Fx"), 400, "BAD_REQUEST")
        problem(request("GET", "/examples%00"), 400, "BAD_REQUEST")
    }

    @Test
    fun `디스패치 전에 Tomcat이 거절하는 과도하게 긴 URI와 헤더도 problem json이다`() {
        val big = "a".repeat(20_000)
        val (_, uri) = problem(request("GET", "/$big"), 400, "BAD_REQUEST")
        assertEquals("/", uri.path("instance").asString())
        problem(request("GET", "/examples", "X-Big: $big"), 400, "BAD_REQUEST")
    }

    @Test
    fun `디스패치 전에 Tomcat이 거절하는 잘못된 Content-Length도 problem json이다`() {
        problem(request("POST", "/examples", "Content-Length: abc"), 400, "BAD_REQUEST")
        problem(request("POST", "/examples", "Content-Length: -1"), 400, "BAD_REQUEST")
        problem(
            request("POST", "/examples", "Content-Length: 2", "Content-Length: 3") + "ab",
            400,
            "BAD_REQUEST",
        )
    }

    @Test
    fun `디스패치 전에 Tomcat이 거절하는 프로토콜 오류도 problem json이다`() {
        problem("GARBAGE\r\n\r\n", 400, "BAD_REQUEST")
        problem("GET /examples HTTP/1.1\r\nConnection: close\r\n\r\n", 400, "BAD_REQUEST")
        problem(
            "GET /examples HTTP/9.9\r\nHost: x\r\nConnection: close\r\n\r\n",
            505,
            "HTTP_VERSION_NOT_SUPPORTED",
        )
        problem(request("POST", "/examples", "Transfer-Encoding: foo"), 501, "NOT_IMPLEMENTED")
    }

    @Test
    fun `본문 수신 중 시간 초과는 408 problem json이다`() {
        val partial =
            "POST /examples HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\n" +
                "Content-Length: 50\r\n\r\n{"
        problem(partial, 408, "REQUEST_TIMEOUT")
    }

    @Test
    fun `요청 줄이나 헤더 수신 중 시간 초과는 Tomcat이 응답 없이 연결을 닫는다`() {
        val sizes =
            listOf("GET /exa", "GET /examples HTTP/1.1\r\nHost: x\r\n", "")
                .parallelStream()
                .map { send(it).size }
                .toList()
        assertEquals(listOf(0, 0, 0), sizes)
    }
}
