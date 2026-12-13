package com.samsik.global.exception

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.samsik.IntegrationTest
import com.samsik.assertNoLeak
import com.samsik.assertProblem
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceAccessMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.api.parallel.Resources
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.RequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import tools.jackson.databind.json.JsonMapper
import java.util.Locale
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val VALIDATION_DETAIL = "입력값을 확인해 주세요."
private const val INTERNAL_DETAIL = "서버 오류가 발생했습니다."
private const val UNAVAILABLE_DETAIL = "서비스를 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."
private const val CONFLICT_DETAIL = "이미 처리되었거나 중복된 요청입니다."
private const val REQUIRED = "필수 값입니다."
private const val INVALID_FORMAT = "형식이 올바르지 않습니다."

@IntegrationTest
class GlobalExceptionHandlerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private val logger = LoggerFactory.getLogger(GlobalExceptionHandler::class.java) as Logger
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

    private fun call(request: RequestBuilder): MvcResult = mockMvc.perform(request).andReturn()

    private fun fail(kind: String) = call(get("/examples/fail").param("kind", kind)).response

    private fun fieldErrors(response: MockHttpServletResponse): List<String> =
        jsonMapper.readTree(response.contentAsByteArray).path("fieldErrors").values().map {
            listOf("field", "code", "message").joinToString("|") { key -> it.path(key).asString() }
        }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validationErrors")
    fun `입력 오류는 VALIDATION_FAILED와 경로와 code가 있는 fieldErrors이고 입력값을 담지 않는다`(
        request: RequestBuilder,
        expected: String,
    ) {
        val result = call(request)
        val response = result.response
        assertProblem(
            response,
            HttpStatus.BAD_REQUEST,
            "VALIDATION_FAILED",
            VALIDATION_DETAIL,
            result.request.requestURI.orEmpty(),
            withFieldErrors = true,
        )
        assertEquals(expected.split(';').filter { it.isNotEmpty() }, fieldErrors(response))
        assertNoLeak(
            response.contentAsString,
            "rejectedValue",
            "abc-secret",
            "99999999999",
            "secret-x",
            "Failed to convert",
        )
    }

    @ParameterizedTest(name = "{0}바이트 -> {1}")
    @CsvSource("900000,200", "1100000,400")
    fun `1MB를 넘는 JSON 문서는 400이고 그 이하는 처리한다`(
        size: Int,
        expected: Int,
    ) {
        assertEquals(
            expected,
            call(
                json("/examples", """{"name":"${"a".repeat(size)}","code":"ab"}"""),
            ).response.status,
        )
    }

    private fun defaultMessages(acceptLanguage: String?): List<String> {
        val request = json("/examples", """{"name":" ","code":"A"}""")
        acceptLanguage?.let { request.header("Accept-Language", it) }
        return fieldErrors(call(request).response)
    }

    private val expectedDefaults =
        listOf(
            "code|Pattern|소문자만 입력해 주세요.",
            "code|Size|두 글자 이상 입력해 주세요.",
            "name|NotBlank|공백일 수 없습니다",
        )

    @Test
    fun `검증 기본 메시지는 한국어이고 명시한 message가 우선하며 field와 code 순으로 정렬된다`() {
        assertEquals(expectedDefaults, defaultMessages(null))
    }

    @ParameterizedTest(name = "Accept-Language={0}")
    @CsvSource("en-US")
    @ResourceLock(Resources.LOCALE, mode = ResourceAccessMode.READ_WRITE)
    fun `Accept-Language와 JVM 기본 로케일이 달라도 메시지는 한국어로 고정된다`(acceptLanguage: String) {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag(acceptLanguage.substringBefore(',')))
            assertEquals(expectedDefaults, defaultMessages(acceptLanguage))
        } finally {
            Locale.setDefault(original)
        }
    }

    @ParameterizedTest(name = "{0} -> {1} {2}")
    @CsvSource(
        "missing,404,EXAMPLE_NOT_FOUND,예시를 찾을 수 없습니다.",
        "conflict,409,EXAMPLE_ALREADY_EXISTS,이미 존재하는 예시입니다.",
        "custom-message,404,EXAMPLE_NOT_FOUND,직접 지정한 문구",
        "unique,409,DATA_CONFLICT,'$CONFLICT_DETAIL'",
        "not-null,500,INTERNAL_SERVER_ERROR,$INTERNAL_DETAIL",
        "optimistic,409,DATA_CONFLICT,'$CONFLICT_DETAIL'",
        "pessimistic,409,DATA_CONFLICT,'$CONFLICT_DETAIL'",
        "resource,503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "timeout,503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "transient,503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "tx-create,503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "tx-timeout,503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "boom,500,INTERNAL_SERVER_ERROR,$INTERNAL_DETAIL",
        "not-writable,500,INTERNAL_SERVER_ERROR,$INTERNAL_DETAIL",
        "error-response,418,HTTP_418,요청을 처리할 수 없습니다.",
        "status,409,CONFLICT,요청을 처리할 수 없는 상태입니다.",
    )
    fun `예외는 상태에서 정한 공통 형식으로 응답하고 예외가 담은 원인과 속성을 버린다`(
        kind: String,
        status: Int,
        code: String,
        detail: String,
    ) {
        val response = fail(kind)
        assertProblem(response, HttpStatus.valueOf(status), code, detail, "/examples/fail")
        assertNoLeak(
            response.contentAsString,
            "secret",
            "pool exhausted detail",
            "CUSTOM",
            "leak",
            "Exception",
        )
    }

    @Test
    fun `일시 장애는 가장 구체적인 원인 메시지를 WARN으로 남기고 스택은 남기지 않는다`() {
        fail("tx-create")
        val event = appender.list.single { it.level == Level.WARN }
        assertEquals(
            true,
            "pool exhausted detail" in event.formattedMessage,
            event.formattedMessage,
        )
        assertNull(event.throwableProxy)
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource("boom,IllegalStateException", "not-writable,HttpMessageNotWritableException")
    fun `5xx는 스택과 함께 ERROR로 한 번만 기록한다`(
        kind: String,
        exception: String,
    ) {
        fail(kind)
        val error = appender.list.single { it.level == Level.ERROR }
        assertNotNull(error.throwableProxy)
        assertEquals(exception, error.throwableProxy.className.substringAfterLast('.'))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("frameworkErrors")
    fun `상태에 맞는 프레임워크 오류는 고정 code와 한국어 detail로 응답한다`(
        request: RequestBuilder,
        status: HttpStatus,
        code: String,
        detail: String,
    ) {
        val result = call(request)
        assertProblem(result.response, status, code, detail, result.request.requestURI.orEmpty())
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        "/examples/unknown,404,NOT_FOUND,요청한 경로를 찾을 수 없습니다.",
        "/examples/page,400,VALIDATION_FAILED,$VALIDATION_DETAIL",
        "/examples/fail?kind=boom,500,INTERNAL_SERVER_ERROR,$INTERNAL_DETAIL",
    )
    fun `잘못된 Accept 헤더에도 오류는 problem json 본문을 반환한다`(
        path: String,
        status: Int,
        code: String,
        detail: String,
    ) {
        val response = call(get(path).header("Accept", "garbage")).response
        val instance = path.substringBefore('?')
        assertProblem(response, HttpStatus.valueOf(status), code, detail, instance, status == 400)
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        "400,BAD_REQUEST,요청을 확인해 주세요.",
        "401,AUTHENTICATION_REQUIRED,로그인이 필요합니다.",
        "403,ACCESS_DENIED,접근 권한이 없습니다.",
        "404,NOT_FOUND,요청한 경로를 찾을 수 없습니다.",
        "405,METHOD_NOT_ALLOWED,허용하지 않는 요청 방식입니다.",
        "406,NOT_ACCEPTABLE,지원하지 않는 요청 형식입니다.",
        "408,REQUEST_TIMEOUT,요청 시간이 초과되었습니다.",
        "409,CONFLICT,요청을 처리할 수 없는 상태입니다.",
        "413,PAYLOAD_TOO_LARGE,요청 본문이 너무 큽니다.",
        "415,UNSUPPORTED_MEDIA_TYPE,지원하지 않는 요청 형식입니다.",
        "429,TOO_MANY_REQUESTS,'요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.'",
        "500,INTERNAL_SERVER_ERROR,$INTERNAL_DETAIL",
        "503,SERVICE_UNAVAILABLE,'$UNAVAILABLE_DETAIL'",
        "418,HTTP_418,요청을 처리할 수 없습니다.",
    )
    fun `프레임워크 오류의 code와 detail 표는 Boot 업그레이드와 무관하게 고정이다`(
        status: Int,
        code: String,
        detail: String,
    ) {
        assertEquals(code, frameworkCode(status))
        assertEquals(detail, frameworkDetail(status))
    }

    companion object {
        private fun json(
            path: String,
            body: String,
        ) = post(path).contentType(MediaType.APPLICATION_JSON).content(body)

        private fun counts(
            count: String? = "1",
            nested: String = """{"count":1}""",
            items: String = """[{"count":1}]""",
            byKey: String = """{"a":1}""",
            label: String? = null,
        ) = json(
            "/examples/counts",
            listOfNotNull(
                count?.let { """"count":$it""" },
                label?.let { """"label":$it""" },
                """"nested":$nested""",
                """"items":$items""",
                """"byKey":$byKey""",
            ).joinToString(",", "{", "}"),
        )

        private fun row(
            name: String,
            request: RequestBuilder,
            vararg expected: String,
        ) = arguments(named(name, request), expected.joinToString(";"))

        private fun required(field: String) = "$field|Required|$REQUIRED"

        private fun invalid(field: String) = "$field|InvalidFormat|$INVALID_FORMAT"

        @JvmStatic
        fun validationErrors(): Stream<Arguments> =
            Stream.of(
                row(
                    "본문 NotBlank",
                    json("/examples", """{"name":" ","code":"ab"}"""),
                    "name|NotBlank|공백일 수 없습니다",
                ),
                row("파라미터 Min", get("/examples/page?page=0"), "page|Min|1 이상이어야 합니다."),
                row(
                    "파라미터 타입 불일치",
                    get("/examples/page?page=abc-secret"),
                    "page|TypeMismatch|$INVALID_FORMAT",
                ),
                row("파라미터 누락", get("/examples/page"), required("page")),
                row(
                    "쿼리 객체 타입 불일치",
                    get("/examples/search?page=abc-secret&size=1"),
                    "page|TypeMismatch|$INVALID_FORMAT",
                ),
                row("쿼리 객체 누락", get("/examples/search?page=1"), required("size")),
                row("구문: 여는 괄호만", json("/examples/counts", "{")),
                row("구문: 후행 쉼표", counts(items = """[{"count":1,},],""")),
                row("구문: 1200자리 숫자", counts(count = "9".repeat(1200))),
                row("null", counts(count = "null"), required("count")),
                row("누락", counts(count = null), required("count")),
                row("중첩 null", counts(nested = """{"count":null}"""), required("nested.count")),
                row("객체 null", counts(nested = "null"), required("nested")),
                row("원소 null", counts(items = """[{"count":1},null]"""), required("items.1")),
                row("맵 값 null", counts(byKey = """{"a":null}"""), required("byKey.a")),
                row("범위 초과", counts(count = "99999999999"), invalid("count")),
                row("소수", counts(count = "1.5"), invalid("count")),
                row("문자열", counts(count = "\"secret-x\""), invalid("count")),
                row("1e400", counts(count = "1e400"), invalid("count")),
                row("문자열 필드에 숫자", counts(label = "1"), invalid("label")),
                row(
                    "원소 범위 초과",
                    counts(items = """[{"count":1},{"count":99999999999}]"""),
                    invalid("items.1.count"),
                ),
                row("맵 값 범위 초과", counts(byKey = """{"a":1,"b":99999999999}"""), invalid("byKey.b")),
                row(
                    "중첩 검증은 점 표기 경로와 field 순서",
                    json(
                        "/examples/orders",
                        """{"items":[{"name":"a"},{"name":""}],"address":{"city":""}}""",
                    ),
                    "address.city|NotBlank|도시를 입력해 주세요.",
                    "items.1.name|NotBlank|이름을 입력해 주세요.",
                ),
                row(
                    "목록 본문은 인덱스를 앞에 붙인다",
                    json("/examples/list-body", """[{"name":"a"},{"name":" "}]"""),
                    "1.name|NotBlank|이름을 입력해 주세요.",
                ),
                row(
                    "맵 본문은 키를 앞에 붙인다",
                    json("/examples/map-body", """{"ok":{"name":"a"},"k":{"name":" "}}"""),
                    "k.name|NotBlank|이름을 입력해 주세요.",
                ),
                row(
                    "클래스 수준 제약은 field가 빈 문자열",
                    json("/examples/range", """{"from":5,"to":1}"""),
                    "|ValidRange|범위가 올바르지 않습니다.",
                ),
                row("누락된 헤더", get("/examples/header"), required("X-Tenant")),
                row("누락된 쿠키", get("/examples/cookie"), required("sid")),
                row(
                    "누락된 파트",
                    multipart("/examples/upload").file("other", byteArrayOf(1)),
                    required("file"),
                ),
            )

        @JvmStatic
        fun frameworkErrors(): Stream<Arguments> =
            Stream.of(
                arguments(
                    named("404 없는 경로", get("/examples/unknown")),
                    HttpStatus.NOT_FOUND,
                    "NOT_FOUND",
                    "요청한 경로를 찾을 수 없습니다.",
                ),
                arguments(
                    named("406 지원하지 않는 응답 형식", get("/examples").accept(MediaType.APPLICATION_XML)),
                    HttpStatus.NOT_ACCEPTABLE,
                    "NOT_ACCEPTABLE",
                    "지원하지 않는 요청 형식입니다.",
                ),
                arguments(
                    named(
                        "415 지원하지 않는 요청 형식",
                        post("/examples").contentType(MediaType.TEXT_PLAIN).content("x"),
                    ),
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "UNSUPPORTED_MEDIA_TYPE",
                    "지원하지 않는 요청 형식입니다.",
                ),
            )
    }
}
