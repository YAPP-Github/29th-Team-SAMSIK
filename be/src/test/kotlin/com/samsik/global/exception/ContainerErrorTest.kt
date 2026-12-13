package com.samsik.global.exception

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.samsik.IntegrationTest
import com.samsik.RawHttp
import com.samsik.assertNoLeak
import com.samsik.assertProblem
import com.samsik.fixture.FixtureFilters
import com.samsik.httpRequest
import jakarta.servlet.RequestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val UNAVAILABLE = "서비스를 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."

/**
 * 서버는 server.tomcat.connection-timeout=1s로 뜬다(IntegrationTest).
 * 시간 초과 테스트는 서버가 1초 뒤에 반응하길 기다리고 클라이언트 읽기 제한은 8초라 1초보다 짧은 가정이 없다.
 */
@IntegrationTest
class ContainerErrorTest(
    @LocalServerPort port: Int,
    @Autowired private val controller: ContainerErrorController,
) {
    private val http = RawHttp(port)

    private class MdcCapturingAppender : ListAppender<ILoggingEvent>() {
        override fun append(event: ILoggingEvent) {
            event.prepareForDeferredProcessing()
            super.append(event)
        }
    }

    private val appender = MdcCapturingAppender()
    private val loggers =
        listOf(FixtureFilters::class.java, ContainerErrorController::class.java)
            .map { LoggerFactory.getLogger(it) as Logger }

    @BeforeEach
    fun attach() {
        appender.start()
        loggers.forEach { it.addAppender(appender) }
    }

    @AfterEach
    fun detach() {
        loggers.forEach { it.detachAppender(appender) }
    }

    private fun direct(
        status: Int?,
        uri: String? = "/original",
        committed: Boolean = false,
    ): MockHttpServletResponse {
        val request = MockHttpServletRequest("GET", "/error")
        status?.let { request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, it) }
        uri?.let { request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, it) }
        val response = MockHttpServletResponse().apply { isCommitted = committed }
        controller.error(request, response)
        return response
    }

    @ParameterizedTest(name = "status 속성 {0}")
    @ValueSource(ints = [399, 600])
    fun `ERROR 디스패치의 상태가 4xx와 5xx 범위 밖이면 500이다`(attribute: Int) {
        assertProblem(
            direct(attribute),
            HttpStatus.INTERNAL_SERVER_ERROR,
            "INTERNAL_SERVER_ERROR",
            "서버 오류가 발생했습니다.",
            "/original",
        )
    }

    @Test
    fun `status 속성도 원래 요청 경로도 모르면 루트 경로의 404이다`() {
        assertProblem(
            direct(null, uri = null),
            HttpStatus.NOT_FOUND,
            "NOT_FOUND",
            "요청한 경로를 찾을 수 없습니다.",
            "/",
        )
    }

    @Test
    fun `이미 커밋된 응답은 건드리지 않는다`() {
        val response = direct(503, committed = true)
        assertEquals("", response.contentAsString)
        assertTrue(appender.list.isEmpty())
    }

    @ParameterizedTest(name = "Accept={0}")
    @ValueSource(strings = ["", "text/html"])
    fun `sendError로 시작한 ERROR 디스패치는 Accept와 무관하게 원래 상태를 유지한 problem json이다`(accept: String) {
        val headers =
            listOfNotNull(
                "X-Request-Id: err-dispatch-1",
                "Accept: $accept".takeIf {
                    accept !=
                        ""
                },
            )
        val response =
            http.exchange(
                httpRequest("GET", "/fixtures/filter/send-error", *headers.toTypedArray()),
            )
        assertProblem(
            response,
            503,
            "SERVICE_UNAVAILABLE",
            UNAVAILABLE,
            "/fixtures/filter/send-error",
        )
        assertEquals("err-dispatch-1", response.headers["x-request-id"])
    }

    @Test
    fun `요청 처리 중 로그와 ERROR 디스패치 로그와 응답 헤더는 같은 요청 ID를 쓴다`() {
        val response = http.exchange(httpRequest("GET", "/fixtures/filter/send-error"))
        val id = assertNotNull(response.headers["x-request-id"])
        assertEquals(listOf(id, id), appender.list.map { it.mdcPropertyMap["requestId"] })
        assertEquals(listOf(Level.INFO, Level.ERROR), appender.list.map { it.level })
    }

    @Test
    fun `필터에서 던진 예외는 500 problem json이고 원인을 노출하지 않는다`() {
        val response = http.exchange(httpRequest("GET", "/fixtures/filter/throw"))
        assertProblem(
            response,
            500,
            "INTERNAL_SERVER_ERROR",
            "서버 오류가 발생했습니다.",
            "/fixtures/filter/throw",
        )
        assertNoLeak(response.body, "filter-secret-detail", "IllegalStateException")
        assertNotNull(response.headers["x-request-id"])
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource("FOO,/examples", "GET,/examples;x=1")
    fun `보안 방화벽이 거절한 요청은 ERROR 디스패치로 400 problem json이고 ERROR 로그는 없다`(
        method: String,
        path: String,
    ) {
        assertProblem(
            http.exchange(httpRequest(method, path)),
            400,
            "BAD_REQUEST",
            "요청을 확인해 주세요.",
            path,
        )
        assertTrue(appender.list.none { it.level == Level.ERROR })
    }

    @Test
    fun `error 경로를 직접 호출하면 인증이 필요하다`() {
        assertProblem(
            http.exchange(httpRequest("GET", "/error")),
            401,
            "AUTHENTICATION_REQUIRED",
            "로그인이 필요합니다.",
            "/error",
        )
    }

    @ParameterizedTest(name = "{0} {1} {2} {3} -> {4}")
    @CsvSource(
        delimiter = '|',
        value = [
            "GET|/%zz||HTTP/1.1|400",
            "GET|/BIG||HTTP/1.1|400",
            "GET|/examples|X-Big: BIG|HTTP/1.1|400",
            "POST|/examples|Content-Length: abc|HTTP/1.1|400",
            "GET|/examples||HTTP/9.9|505",
            "POST|/examples|Transfer-Encoding: foo|HTTP/1.1|501",
        ],
    )
    fun `서블릿에 닿기 전 Tomcat이 거절하는 요청은 JSON이 아닌 HTML이다`(
        method: String,
        path: String,
        header: String?,
        version: String,
        status: Int,
    ) {
        val big = "a".repeat(20_000)
        val raw =
            httpRequest(
                method,
                path.replace("BIG", big),
                *listOfNotNull(header?.replace("BIG", big)).toTypedArray(),
            ).replace("HTTP/1.1", version)
        val response = http.exchange(raw)
        assertEquals(status, response.status)
        assertTrue(response.contentType.orEmpty().startsWith("text/html"), response.contentType)
    }

    @Test
    fun `깨진 멀티파트는 400 VALIDATION_FAILED이고 fieldErrors가 비어 있다`() {
        val raw =
            "POST /examples/upload HTTP/1.1\r\nHost: x\r\nConnection: close\r\n" +
                "Content-Type: multipart/form-data\r\nContent-Length: 2\r\n\r\nab"
        val response = http.exchange(raw)
        assertProblem(
            response,
            400,
            "VALIDATION_FAILED",
            "입력값을 확인해 주세요.",
            "/examples/upload",
            withFieldErrors = true,
        )
        assertTrue(
            Regex("\"fieldErrors\"\\s*:\\s*\\[\\s*]").containsMatchIn(response.body),
            response.body,
        )
    }

    @Test
    fun `본문 수신 중 시간 초과는 408 problem json이다`() {
        val partial =
            "POST /examples HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\n" +
                "Content-Length: 50\r\n\r\n{"
        assertProblem(
            http.exchange(partial),
            408,
            "REQUEST_TIMEOUT",
            "요청 시간이 초과되었습니다.",
            "/examples",
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["GET /exa", "GET /examples HTTP/1.1\r\nHost: x\r\n"])
    fun `요청 줄이나 헤더 수신 중 시간 초과는 Tomcat이 응답 없이 연결을 닫는다`(raw: String) {
        assertEquals(0, http.send(raw).size)
    }
}
