package com.samsik.global.security

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.samsik.IntegrationTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.bind.BindException
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpHeaders
import org.springframework.mock.env.MockEnvironment
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import java.net.Socket
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val APP = "https://app.example.com"

@IntegrationTest
class CorsTest(
    @Autowired private val mockMvc: MockMvc,
    @LocalServerPort private val port: Int,
) {
    private fun preflight(
        origin: String,
        method: String = "POST",
        headers: String = "content-type",
    ): MockHttpServletResponse =
        mockMvc
            .options("/secured/member") {
                header(HttpHeaders.ORIGIN, origin)
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, headers)
            }.andReturn()
            .response

    private fun assertRejected(
        response: MockHttpServletResponse,
        context: String,
    ) {
        assertEquals(403, response.status, context)
        assertEquals("Invalid CORS request", response.contentAsString, context)
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN), context)
    }

    @ParameterizedTest(name = "origin {0}, 요청 헤더 {1}")
    @CsvSource(
        "https://app.example.com,content-type",
        "https://app.example.com,authorization",
        "https://admin.example.com:8443,content-type",
    )
    fun `허용한 origin과 헤더의 preflight는 인증 없이 통과하고 정확한 값을 돌려준다`(
        origin: String,
        headers: String,
    ) {
        val response = preflight(origin, headers = headers)
        assertEquals(200, response.status)
        assertEquals(origin, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        assertEquals(headers, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
        assertEquals(
            "GET,POST,OPTIONS",
            response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS),
        )
        assertEquals("3600", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE))
        assertTrue(response.getHeaders(HttpHeaders.VARY).contains("Origin"))
    }

    @ParameterizedTest(name = "origin {0}")
    @ValueSource(
        strings = [
            "https://evil.example.com",
            "http://app.example.com",
            "https://app.example.com:444",
            "null",
        ],
    )
    fun `허용하지 않은 origin은 preflight와 실제 요청 모두 거절하고 CORS 헤더를 주지 않는다`(origin: String) {
        assertRejected(preflight(origin), "preflight $origin")
        val actual =
            mockMvc
                .get(
                    "/secured/member",
                ) { header(HttpHeaders.ORIGIN, origin) }
                .andReturn()
                .response
        assertRejected(actual, "actual $origin")
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource("PUT,content-type", "POST,x-custom")
    fun `허용하지 않은 메서드와 헤더의 preflight는 거절한다`(
        method: String,
        headers: String,
    ) {
        assertRejected(preflight(APP, method, headers), "$method $headers")
    }

    @Test
    fun `허용한 origin의 인증 실패 응답에도 CORS 헤더가 붙어 FE가 본문을 읽을 수 있다`() {
        val response =
            mockMvc.get("/secured/member") { header(HttpHeaders.ORIGIN, APP) }.andReturn().response
        assertEquals(401, response.status)
        assertEquals(APP, response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
    }

    private fun statusOf(origin: String): Int =
        Socket("localhost", port).use { socket ->
            val request =
                listOf(
                    "POST /secured/member HTTP/1.1",
                    "Host: api.example.com",
                    "Connection: close",
                    "Content-Length: 0",
                    "X-Forwarded-Proto: https",
                    "Origin: $origin",
                ).joinToString("\r\n", postfix = "\r\n\r\n")
            socket.getOutputStream().write(request.toByteArray())
            socket.getOutputStream().flush()
            socket
                .getInputStream()
                .bufferedReader()
                .readLine()
                .split(" ")[1]
                .toInt()
        }

    @Test
    fun `TLS를 종단하는 ALB 뒤에서 같은 출처 POST는 CORS로 거절되지 않고 인증 단계까지 간다`() {
        assertEquals(401, statusOf("https://api.example.com"))
    }

    private fun bind(value: String) =
        Binder(MapConfigurationPropertySource(mapOf("app.cors.allowed-origins" to value)))
            .bind("app.cors", CorsProperties::class.java)
            .get()

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "*",
            "https://*.example.com",
            "https://app.example.com/",
            "https://app.example.com/path",
            "https://user@app.example.com",
            "https://APP.example.com",
            "HTTPS://APP.EXAMPLE.COM",
            "app.example.com",
            "ftp://localhost",
            "https://app.example.com,*",
            "null",
            "https://app.example.com:443",
            "http://localhost:80",
            "https://app.example.com:",
            "https://app.example.com:0",
            "https://app.example.com:99999",
            "https://app.example.com.",
            "http://app.example.com",
            "http://192.168.0.10:3000",
        ],
    )
    fun `와일드카드와 잘못된 origin은 기동 단계에서 실패한다`(value: String) {
        val failure = assertFailsWith<BindException>(value) { bind(value) }
        val cause = generateSequence<Throwable>(failure) { it.cause }.last()
        assertTrue(cause is IllegalArgumentException, "$value -> $cause")
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "http://localhost:3000",
            "http://127.0.0.1:3000",
            "http://[::1]:3000",
            "https://a.example.com:8443",
            "https://a.example.com,https://b.example.com",
            "",
        ],
    )
    fun `브라우저가 보내는 형태의 origin과 빈 값은 기동한다`(value: String) {
        bind(value)
    }

    private val logger = LoggerFactory.getLogger(SecurityConfig::class.java) as Logger
    private val appender = ListAppender<ILoggingEvent>()

    @BeforeEach
    fun attach() {
        appender.start()
        logger.addAppender(appender)
    }

    @AfterEach
    fun detach() {
        logger.detachAppender(appender)
    }

    private fun configOf(
        profile: String?,
        vararg origins: String,
    ) = SecurityConfig()
        .corsConfigurationSource(
            CorsProperties(origins.toList()),
            MockEnvironment().apply { profile?.let { setActiveProfiles(it) } },
        ).getCorsConfiguration(MockHttpServletRequest("GET", "/anything"))

    @Test
    fun `허용 origin이 비어 있으면 CORS 설정이 없고 있으면 모든 경로에 있다`() {
        assertNull(configOf(null))
        assertNotNull(configOf(null, APP))
    }

    @ParameterizedTest(name = "프로파일 {0} -> WARN {1}건")
    @CsvSource("dev,1", "prod,1", "local,0")
    fun `dev와 prod에서 허용 origin이 비어 있으면 WARN을 한 번 남긴다`(
        profile: String,
        warnings: Int,
    ) {
        configOf(profile)
        val warns = appender.list.filter { it.level == Level.WARN }
        assertEquals(warnings, warns.size)
        warns.forEach {
            assertTrue(
                "CORS_ALLOWED_ORIGINS" in it.formattedMessage,
                it.formattedMessage,
            )
        }
    }
}
