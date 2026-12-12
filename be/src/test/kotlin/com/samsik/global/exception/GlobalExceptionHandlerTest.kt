package com.samsik.global.exception

import com.samsik.fixture.ExampleController
import com.samsik.fixture.ExampleErrorCode
import com.samsik.fixture.FixtureSecurityConfig
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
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

@WebMvcTest(ExampleController::class)
@Import(FixtureSecurityConfig::class)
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
            "code" to "\"[a-z]+\"와 일치해야 합니다",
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
}
