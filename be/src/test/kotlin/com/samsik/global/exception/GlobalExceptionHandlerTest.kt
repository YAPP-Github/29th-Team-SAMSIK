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

@WebMvcTest(ExampleController::class)
@Import(FixtureSecurityConfig::class)
class GlobalExceptionHandlerTest(
    @Autowired private val mockMvc: MockMvc,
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
}
