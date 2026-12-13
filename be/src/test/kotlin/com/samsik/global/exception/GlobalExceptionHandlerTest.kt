package com.samsik.global.exception

import com.samsik.fixture.ExampleController
import com.samsik.fixture.ExampleErrorCode
import com.samsik.fixture.FixtureSecurityConfig
import com.samsik.global.web.JacksonConfig
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import tools.jackson.databind.json.JsonMapper
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
@WebMvcTest(ExampleController::class)
@Import(FixtureSecurityConfig::class, JacksonConfig::class)
class GlobalExceptionHandlerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    @Test
    fun `정상 응답은 DTO를 그대로 반환한다`() {
        mockMvc.get("/examples").andExpect {
            status { isOk() }
            jsonPath("$.name") { value("example") }
            jsonPath("$.code") { doesNotExist() }
        }
    }

    @Test
    fun `본문 검증 실패는 400과 fieldErrors를 반환한다`() {
        mockMvc
            .post("/examples") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"name": " "}"""
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(400) }
                jsonPath("$.code") { value("VALIDATION_FAILED") }
                jsonPath("$.instance") { value("/examples") }
                jsonPath("$.fieldErrors.length()") { value(1) }
                jsonPath("$.fieldErrors[0].field") { value("name") }
                jsonPath("$.fieldErrors[0].code") { value("NotBlank") }
                jsonPath("$.fieldErrors[0].message") { value("이름을 입력해 주세요.") }
                jsonPath("$.fieldErrors[0].rejectedValue") { doesNotExist() }
            }
    }

    @Test
    fun `파라미터 검증 실패는 400과 fieldErrors를 반환한다`() {
        mockMvc.get("/examples/page") { param("page", "0") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors[0].field") { value("page") }
            jsonPath("$.fieldErrors[0].code") { value("Min") }
        }
    }

    @Test
    fun `JSON 형식 오류도 VALIDATION_FAILED이고 fieldErrors는 비어 있다`() {
        mockMvc
            .post("/examples") {
                contentType = MediaType.APPLICATION_JSON
                content = "{"
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.status") { value(400) }
                jsonPath("$.code") { value("VALIDATION_FAILED") }
                jsonPath("$.fieldErrors") { isEmpty() }
            }
    }

    @Test
    fun `1MB를 넘는 JSON 문서는 400이고 그 이하는 처리한다`() {
        listOf(900_000 to 200, 1_100_000 to 400).forEach { (size, expected) ->
            mockMvc
                .post("/examples") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"name":"${"a".repeat(size)}"}"""
                }.andExpect { status { isEqualTo(expected) } }
        }
    }

    @Test
    fun `없는 경로는 404를 반환한다`() {
        mockMvc.get("/unknown").andExpect {
            status { isNotFound() }
            jsonPath("$.status") { value(404) }
            jsonPath("$.code") { value("NOT_FOUND") }
        }
    }

    @Test
    fun `업무 예외는 ErrorCode의 상태와 코드를 반환한다`() {
        mockMvc.get("/examples/missing").andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("EXAMPLE_NOT_FOUND") }
            jsonPath("$.detail") { value("예시를 찾을 수 없습니다.") }
        }
        mockMvc.post("/examples/conflict").andExpect {
            status { isConflict() }
            jsonPath("$.status") { value(409) }
            jsonPath("$.code") { value("EXAMPLE_ALREADY_EXISTS") }
        }
    }

    @Test
    fun `예상하지 못한 오류는 500과 일반화된 메시지만 반환한다`() {
        val body =
            mockMvc
                .get("/examples/boom")
                .andExpect {
                    status { isInternalServerError() }
                    jsonPath("$.code") { value("INTERNAL_SERVER_ERROR") }
                    jsonPath("$.detail") { value("서버 오류가 발생했습니다.") }
                }.andReturn()
                .response
                .contentAsString
        check(
            !body.contains("select") && !body.contains("secret") &&
                !body.contains("IllegalStateException"),
        )
    }

    @Test
    fun `타입이 맞지 않는 파라미터는 400이고 입력한 값을 응답에 담지 않는다`() {
        val body =
            mockMvc
                .get("/examples/page") { param("page", "abc-secret") }
                .andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("VALIDATION_FAILED") }
                    jsonPath("$.fieldErrors[0].field") { value("page") }
                    jsonPath("$.fieldErrors[0].code") { value("TypeMismatch") }
                }.andReturn()
                .response
                .contentAsString
        check(!body.contains("abc-secret")) { body }
    }

    @Test
    fun `Accept가 application json이어도 오류 본문을 반환한다`() {
        mockMvc
            .get("/examples/missing") { accept = MediaType.APPLICATION_JSON }
            .andExpect {
                status { isNotFound() }
                jsonPath("$.code") { value("EXAMPLE_NOT_FOUND") }
            }
    }

    @Test
    fun `필수 필드 누락은 필드 이름과 함께 400을 반환한다`() {
        mockMvc
            .post("/examples/strict") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":"a"}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("VALIDATION_FAILED") }
                jsonPath("$.fieldErrors[0].field") { value("age") }
                jsonPath("$.fieldErrors[0].code") { value("Required") }
            }
    }

    @Test
    fun `null을 보낸 필수 필드도 누락과 같이 처리한다`() {
        mockMvc
            .post("/examples/strict") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"name":null,"age":1}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.fieldErrors[0].field") { value("name") }
                jsonPath("$.fieldErrors[0].code") { value("Required") }
            }
    }

    @Test
    fun `타입이 틀린 필드는 입력한 값을 담지 않고 필드 이름만 반환한다`() {
        val body =
            mockMvc
                .post("/examples/strict") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"name":"a","age":"secret-x"}"""
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.fieldErrors[0].field") { value("age") }
                    jsonPath("$.fieldErrors[0].code") { value("InvalidFormat") }
                }.andReturn()
                .response
                .contentAsString
        check(!body.contains("secret-x")) { body }
    }

    @Test
    fun `유니크 제약 위반은 409를 반환하고 제약 이름을 담지 않는다`() {
        val body =
            mockMvc
                .post("/examples/race")
                .andExpect {
                    status { isConflict() }
                    jsonPath("$.code") { value("DATA_CONFLICT") }
                }.andReturn()
                .response
                .contentAsString
        check(!body.contains("uk_secret_index")) { body }
    }

    @Test
    fun `유니크 외 제약 위반은 500을 반환한다`() {
        mockMvc.post("/examples/not-null").andExpect {
            status { isInternalServerError() }
            jsonPath("$.code") { value("INTERNAL_SERVER_ERROR") }
        }
    }

    @Test
    fun `필수 파라미터 누락은 400을 반환한다`() {
        mockMvc.get("/examples/page").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors[0].field") { value("page") }
            jsonPath("$.fieldErrors[0].code") { value("Required") }
            jsonPath("$.instance") { value("/examples/page") }
        }
    }

    @Test
    fun `허용하지 않는 메서드는 405를 반환한다`() {
        mockMvc.post("/examples/page").andExpect {
            status { isMethodNotAllowed() }
            jsonPath("$.code") { value("METHOD_NOT_ALLOWED") }
            jsonPath("$.detail") { value("허용하지 않는 요청 방식입니다.") }
        }
    }

    @Test
    fun `중첩 객체와 배열의 필드 경로는 점 표기로 반환한다`() {
        mockMvc
            .post("/examples/orders") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"items":[{"name":"a"},{"name":""}],"address":{"city":""}}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.fieldErrors[?(@.field=='items.1.name')]") { exists() }
                jsonPath("$.fieldErrors[?(@.field=='address.city')]") { exists() }
            }
    }

    @Test
    fun `깨진 JSON의 배열 필드 경로도 점 표기로 반환한다`() {
        mockMvc
            .post("/examples/orders") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"items":[{"name":"a"},{}],"address":{"city":"서울"}}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.fieldErrors[0].field") { value("items.1.name") }
                jsonPath("$.fieldErrors[0].code") { value("Required") }
            }
    }

    private fun postCounts(json: String) =
        mockMvc.post("/examples/counts") {
            contentType = MediaType.APPLICATION_JSON
            content = json
        }

    private val validCounts = """"nested":{"count":1},"items":[{"count":1}],"byKey":{"a":1}"""

    @Test
    fun `비null 필드의 null과 누락은 경로와 함께 Required다`() {
        val cases =
            mapOf(
                """{"count":null,$validCounts}""" to "count",
                """{$validCounts}""" to "count",
                """{"count":1,"nested":{"count":null},"items":[{"count":1}],"byKey":{"a":1}}"""
                    to "nested.count",
                """{"count":1,"nested":null,"items":[{"count":1}],"byKey":{"a":1}}""" to "nested",
                """{"count":1,"nested":{"count":1},"items":[{"count":1},null],"byKey":{"a":1}}"""
                    to "items.1",
                """{"count":1,"nested":{"count":1},"items":[{"count":null}],"byKey":{"a":1}}"""
                    to "items.0.count",
                """{"count":1,"nested":{"count":1},"items":[{"count":1}],"byKey":{"a":null}}"""
                    to "byKey.a",
            )
        cases.forEach { (json, field) ->
            postCounts(json).andExpect {
                status { isBadRequest() }
                jsonPath("$.fieldErrors.length()") { value(1) }
                jsonPath("$.fieldErrors[0].field") { value(field) }
                jsonPath("$.fieldErrors[0].code") { value("Required") }
                jsonPath("$.fieldErrors[0].message") { value("필수 값입니다.") }
            }
        }
    }

    @Test
    fun `숫자 범위 초과와 소수와 문자열은 경로와 함께 InvalidFormat이고 입력값을 담지 않는다`() {
        val overflow = "99999999999"
        val cases =
            mapOf(
                """{"count":$overflow,$validCounts}""" to "count",
                """{"count":1.5,$validCounts}""" to "count",
                """{"count":"x",$validCounts}""" to "count",
                """{"count":1e400,$validCounts}""" to "count",
                """{"count":true,$validCounts}""" to "count",
                """{"count":1,"nested":{"count":$overflow},"items":[{"count":1}],"byKey":{"a":1}}"""
                    to "nested.count",
                """{"count":1,"nested":{"count":1},"items":[{"count":1},{"count":$overflow}],"byKey":{"a":1}}"""
                    to "items.1.count",
                """{"count":1,"nested":{"count":1},"items":[{"count":1}],"byKey":{"a":1,"b":$overflow}}"""
                    to "byKey.b",
            )
        cases.forEach { (json, field) ->
            val body =
                postCounts(json)
                    .andExpect {
                        status { isBadRequest() }
                        jsonPath("$.code") { value("VALIDATION_FAILED") }
                        jsonPath("$.fieldErrors.length()") { value(1) }
                        jsonPath("$.fieldErrors[0].field") { value(field) }
                        jsonPath("$.fieldErrors[0].code") { value("InvalidFormat") }
                        jsonPath("$.fieldErrors[0].message") { value("형식이 올바르지 않습니다.") }
                    }.andReturn()
                    .response
                    .contentAsString
            check(!body.contains(overflow)) { body }
        }
    }

    @Test
    fun `JSON 구문 오류는 배열 안에서 나도 fieldErrors가 비어 있다`() {
        listOf(
            """{"count":1,"nested":{"count":1},"items":[{"count":1,},],"byKey":{"a":1}}""",
            """{"count":1,"nested":{"count":1},"items":[{"count":1}],"byKey":{"a":1}""",
            """{"count":1,"nested":{"count":""" + "9".repeat(1200) + "}}",
        ).forEach { json ->
            postCounts(json).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("VALIDATION_FAILED") }
                jsonPath("$.fieldErrors") { isEmpty() }
            }
        }
    }

    @Test
    fun `쿼리 객체의 형식 오류는 TypeMismatch이고 입력값과 영어 원문을 담지 않는다`() {
        val body =
            mockMvc
                .get("/examples/search") {
                    param("page", "abc-secret")
                    param("size", "1")
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("VALIDATION_FAILED") }
                    jsonPath("$.fieldErrors.length()") { value(1) }
                    jsonPath("$.fieldErrors[0].field") { value("page") }
                    jsonPath("$.fieldErrors[0].code") { value("TypeMismatch") }
                    jsonPath("$.fieldErrors[0].message") { value("형식이 올바르지 않습니다.") }
                }.andReturn()
                .response
                .contentAsString
        check(!body.contains("abc-secret") && !body.contains("Failed to convert")) { body }
    }

    @Test
    fun `쿼리 객체의 누락된 비null 필드는 Required다`() {
        mockMvc.get("/examples/search") { param("page", "1") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors[0].field") { value("size") }
            jsonPath("$.fieldErrors[0].code") { value("Required") }
            jsonPath("$.fieldErrors[0].message") { value("필수 값입니다.") }
        }
    }

    @Test
    fun `쿼리 객체의 제약 위반은 제약 이름과 한국어 기본 메시지다`() {
        mockMvc
            .get("/examples/search") {
                param("page", "0")
                param("size", "1")
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.fieldErrors[0].field") { value("page") }
                jsonPath("$.fieldErrors[0].code") { value("Min") }
                jsonPath("$.fieldErrors[0].message") { value("1 이상이어야 합니다") }
            }
    }

    @Test
    fun `누락된 헤더와 쿠키와 파트는 이름과 함께 VALIDATION_FAILED다`() {
        mockMvc.get("/examples/header").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors[0].field") { value("X-Tenant") }
            jsonPath("$.fieldErrors[0].code") { value("Required") }
        }
        mockMvc.get("/examples/cookie").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors[0].field") { value("sid") }
            jsonPath("$.fieldErrors[0].code") { value("Required") }
        }
        val part =
            mockMvc
                .perform(multipart("/examples/upload").file("other", byteArrayOf(1)))
                .andReturn()
                .response
        assertEquals(400, part.status)
        val body = jsonMapper.readTree(part.contentAsByteArray)
        assertEquals("VALIDATION_FAILED", body.path("code").asString())
        assertEquals(
            "file",
            body
                .path("fieldErrors")
                .path(0)
                .path("field")
                .asString(),
        )
        assertEquals(
            "Required",
            body
                .path("fieldErrors")
                .path(0)
                .path("code")
                .asString(),
        )
    }

    private fun postDefaults(acceptLanguage: String? = null) =
        mockMvc.post("/examples/defaults") {
            contentType = MediaType.APPLICATION_JSON
            acceptLanguage?.let { header("Accept-Language", it) }
            content =
                """{"name":" ","age":0,"nick":"a","email":"x","code":"AB","amount":0,"custom":" "}"""
        }

    private val expectedMessages =
        mapOf(
            "name" to "공백일 수 없습니다",
            "age" to "1 이상이어야 합니다",
            "nick" to "크기가 2에서 5 사이여야 합니다",
            "email" to "올바른 형식의 이메일 주소여야 합니다",
            "code" to "소문자만 입력해 주세요.",
            "amount" to "0보다 커야 합니다",
            "custom" to "직접 쓴 문구",
        )

    private fun messagesOf(acceptLanguage: String?): Map<String, String> {
        val body =
            postDefaults(acceptLanguage)
                .andExpect { status { isBadRequest() } }
                .andReturn()
                .response
                .contentAsByteArray
        return jsonMapper
            .readTree(body)
            .path("fieldErrors")
            .associate { it.path("field").asString() to it.path("message").asString() }
    }

    @Test
    fun `검증 어노테이션 기본 메시지는 한국어이고 명시한 message가 우선한다`() {
        assertEquals(expectedMessages, messagesOf(null))
    }

    @Test
    fun `Accept-Language와 JVM 기본 로케일이 달라도 메시지는 한국어로 고정된다`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals(expectedMessages, messagesOf("en-US"))
            Locale.setDefault(Locale.JAPAN)
            assertEquals(expectedMessages, messagesOf("ja,en;q=0.8"))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `지원하지 않는 응답 형식과 요청 형식은 상태 이름을 code로 반환한다`() {
        mockMvc.get("/examples") { accept = MediaType.APPLICATION_XML }.andExpect {
            status { isNotAcceptable() }
            jsonPath("$.code") { value("NOT_ACCEPTABLE") }
            jsonPath("$.detail") { value("지원하지 않는 요청 형식입니다.") }
        }
        mockMvc
            .post("/examples") {
                contentType = MediaType.TEXT_PLAIN
                content = "x"
            }.andExpect {
                status { isUnsupportedMediaType() }
                jsonPath("$.code") { value("UNSUPPORTED_MEDIA_TYPE") }
            }
    }

    private fun postJson(
        path: String,
        json: String,
    ) = mockMvc.post(path) {
        contentType = MediaType.APPLICATION_JSON
        content = json
    }

    @Test
    fun `목록과 맵 본문의 필드 경로는 인덱스와 키를 앞에 붙인다`() {
        postJson("/examples/list-body", """[{"name":"a"},{"name":" "},{"name":""}]""").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors.length()") { value(2) }
            jsonPath("$.fieldErrors[0].field") { value("1.name") }
            jsonPath("$.fieldErrors[1].field") { value("2.name") }
        }
        postJson("/examples/map-body", """{"ok":{"name":"a"},"k":{"name":" "}}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors.length()") { value(1) }
            jsonPath("$.fieldErrors[0].field") { value("k.name") }
            jsonPath("$.fieldErrors[0].code") { value("NotBlank") }
        }
    }

    @Test
    fun `클래스 수준 제약 위반은 field가 빈 문자열인 fieldErrors로 반환한다`() {
        postJson("/examples/range", """{"from":5,"to":1}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors.length()") { value(1) }
            jsonPath("$.fieldErrors[0].field") { value("") }
            jsonPath("$.fieldErrors[0].code") { value("ValidRange") }
            jsonPath("$.fieldErrors[0].message") { value("범위가 올바르지 않습니다.") }
        }
    }

    @Test
    fun `데이터 접근 예외는 동시성 충돌 409와 일시 장애 503으로 나누고 원인을 담지 않는다`() {
        val cases =
            mapOf(
                "optimistic" to (409 to "DATA_CONFLICT"),
                "pessimistic" to (409 to "DATA_CONFLICT"),
                "resource" to (503 to "SERVICE_UNAVAILABLE"),
                "timeout" to (503 to "SERVICE_UNAVAILABLE"),
                "transient" to (503 to "SERVICE_UNAVAILABLE"),
                "tx-create" to (503 to "SERVICE_UNAVAILABLE"),
                "tx-timeout" to (503 to "SERVICE_UNAVAILABLE"),
            )
        cases.forEach { (kind, expected) ->
            val body =
                mockMvc
                    .get("/examples/fail") { param("kind", kind) }
                    .andExpect {
                        status { isEqualTo(expected.first) }
                        jsonPath("$.code") { value(expected.second) }
                    }.andReturn()
                    .response
                    .contentAsString
            check(!body.contains("secret")) { body }
        }
    }

    @Test
    fun `일시 장애 WARN 로그에 가장 구체적인 원인 메시지가 담기고 스택은 없다`(output: CapturedOutput) {
        mockMvc
            .get("/examples/fail") {
                param("kind", "tx-create")
            }.andExpect { status { isServiceUnavailable() } }
        val line = output.all.lines().first { "데이터 접근 일시 장애" in it }
        assertTrue(
            "CannotCreateTransactionException" in line && "pool exhausted detail" in line,
            line,
        )
        assertFalse(output.all.contains("\tat "), output.all)
    }

    @Test
    fun `프레임워크가 만든 5xx는 스택과 함께 ERROR로 한 번만 기록하고 응답은 일반 문구다`(output: CapturedOutput) {
        mockMvc.get("/examples/fail") { param("kind", "not-writable") }.andExpect {
            status { isInternalServerError() }
            jsonPath("$.code") { value("INTERNAL_SERVER_ERROR") }
        }
        mockMvc.get("/examples/no-path-variable").andExpect { status { isInternalServerError() } }
        val errors = output.all.lines().filter { "ERROR" in it && "프레임워크 오류 500" in it }
        assertEquals(2, errors.size, output.all)
        assertTrue("HttpMessageNotWritableException" in output.all)
        assertTrue("MissingPathVariableException" in output.all)
        assertFalse("예상하지 못한 오류" in output.all, output.all)
    }

    @Test
    fun `프레임워크 예외가 담은 detail과 code와 속성은 버리고 상태에서 정한 값만 반환한다`() {
        val cases =
            mapOf(
                "error-response" to Triple(418, "HTTP_418", "요청을 처리할 수 없습니다."),
                "status" to Triple(409, "CONFLICT", "요청을 처리할 수 없는 상태입니다."),
            )
        cases.forEach { (kind, expected) ->
            val (status, code, detail) = expected
            val body =
                mockMvc
                    .get("/examples/fail") { param("kind", kind) }
                    .andExpect {
                        status { isEqualTo(status) }
                        content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                        jsonPath("$.code") { value(code) }
                        jsonPath("$.detail") { value(detail) }
                    }.andReturn()
                    .response
                    .contentAsString
            check(!body.contains("secret") && !body.contains("CUSTOM")) { body }
        }
    }

    @Test
    fun `프레임워크 오류 code는 Boot 업그레이드와 무관하게 고정된 값이다`() {
        val expected =
            mapOf(
                400 to "BAD_REQUEST",
                401 to "AUTHENTICATION_REQUIRED",
                403 to "ACCESS_DENIED",
                404 to "NOT_FOUND",
                405 to "METHOD_NOT_ALLOWED",
                406 to "NOT_ACCEPTABLE",
                408 to "REQUEST_TIMEOUT",
                409 to "CONFLICT",
                413 to "PAYLOAD_TOO_LARGE",
                415 to "UNSUPPORTED_MEDIA_TYPE",
                429 to "TOO_MANY_REQUESTS",
                500 to "INTERNAL_SERVER_ERROR",
                503 to "SERVICE_UNAVAILABLE",
                418 to "HTTP_418",
                501 to "HTTP_501",
                505 to "HTTP_505",
            )
        assertEquals(expected, expected.keys.associateWith(::frameworkCode))
    }

    @Test
    fun `잘못된 Accept 헤더에도 404와 400과 500은 problem json 본문을 반환한다`() {
        val cases = mapOf("/unknown" to 404, "/examples/page" to 400, "/examples/boom" to 500)
        cases.forEach { (path, status) ->
            mockMvc.get(path) { header("Accept", "garbage") }.andExpect {
                status { isEqualTo(status) }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(status) }
            }
        }
    }

    @Test
    fun `fieldErrors는 field와 code 순으로 정렬된다`() {
        val body = postDefaults().andReturn().response.contentAsByteArray
        val fields =
            jsonMapper
                .readTree(
                    body,
                ).path("fieldErrors")
                .values()
                .map { it.path("field").asString() }
        assertEquals(listOf("age", "amount", "code", "custom", "email", "name", "nick"), fields)
    }

    @Test
    fun `문자열 필드에 숫자를 보내면 형식 오류로 처리한다`() {
        postJson("/examples/strict", """{"name":1,"age":1}""").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors[0].field") { value("name") }
            jsonPath("$.fieldErrors[0].code") { value("InvalidFormat") }
        }
    }
}
