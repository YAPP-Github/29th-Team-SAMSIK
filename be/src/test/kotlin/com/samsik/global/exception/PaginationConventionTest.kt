package com.samsik.global.exception

import com.samsik.fixture.ExampleController
import com.samsik.fixture.FixtureSecurityConfig
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

@WebMvcTest(ExampleController::class)
@Import(FixtureSecurityConfig::class)
class PaginationConventionTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
) {
    private fun list(vararg params: Pair<String, String>) =
        mockMvc.get("/examples/list") { params.forEach { (name, value) -> param(name, value) } }

    @Test
    fun `기본값은 page 0, size 20이고 응답 필드는 고정이다`() {
        val body =
            jsonMapper.readTree(list().andReturn().response.contentAsByteArray)
        assertEquals(
            setOf("items", "page", "size", "totalElements", "hasNext"),
            body.propertyNames().asSequence().toSet(),
        )
        assertEquals(0, body.path("page").asInt())
        assertEquals(20, body.path("size").asInt())
        assertEquals(20, body.path("items").size())
        assertEquals(true, body.path("hasNext").asBoolean())
    }

    @Test
    fun `마지막 페이지는 hasNext가 false다`() {
        list("page" to "2", "size" to "20").andExpect {
            jsonPath("$.items.length()") { value(5) }
            jsonPath("$.hasNext") { value(false) }
            jsonPath("$.totalElements") { value(45) }
        }
    }

    @Test
    fun `size 상한 100은 허용하고 초과는 줄이지 않고 400이다`() {
        list("size" to "100").andExpect { status { isOk() } }
        list("size" to "101").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("VALIDATION_FAILED") }
            jsonPath("$.fieldErrors[0].field") { value("size") }
            jsonPath("$.fieldErrors[0].code") { value("Max") }
            jsonPath("$.fieldErrors[0].message") { value("100 이하여야 합니다") }
        }
    }

    @Test
    fun `size 0과 page 음수는 400이다`() {
        list("size" to "0").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors[0].field") { value("size") }
            jsonPath("$.fieldErrors[0].code") { value("Min") }
        }
        list("page" to "-1").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors[0].field") { value("page") }
            jsonPath("$.fieldErrors[0].code") { value("Min") }
        }
    }

    @Test
    fun `숫자가 아닌 size는 TypeMismatch다`() {
        list("size" to "many").andExpect {
            status { isBadRequest() }
            jsonPath("$.fieldErrors[0].field") { value("size") }
            jsonPath("$.fieldErrors[0].code") { value("TypeMismatch") }
        }
    }

    @Test
    fun `허용한 정렬 필드만 받고 모르는 필드와 방향은 400이다`() {
        list("sort" to "createdAt,desc").andExpect { status { isOk() } }
        list("sort" to "name,asc").andExpect { status { isOk() } }
        listOf("password,asc", "name", "name,sideways", "name,asc,extra").forEach { sort ->
            list("sort" to sort).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("VALIDATION_FAILED") }
                jsonPath("$.fieldErrors[0].field") { value("sort") }
                jsonPath("$.fieldErrors[0].code") { value("Pattern") }
            }
        }
    }
}
