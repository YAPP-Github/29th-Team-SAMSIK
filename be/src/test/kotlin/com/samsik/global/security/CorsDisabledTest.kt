package com.samsik.global.security

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import org.springframework.web.cors.CorsConfigurationSource
import kotlin.test.assertEquals
import kotlin.test.assertNull

@SpringBootTest(properties = ["spring.profiles.active=prod", "app.cors.allowed-origins="])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class CorsDisabledTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val corsConfigurationSource: CorsConfigurationSource,
) {
    @Test
    fun `허용 origin이 비어 있으면 CORS 설정이 없다`() {
        assertNull(
            corsConfigurationSource.getCorsConfiguration(MockHttpServletRequest("GET", "/x")),
        )
    }

    @Test
    fun `허용 origin이 비어 있으면 어떤 origin에도 CORS 헤더를 주지 않는다`() {
        val preflight =
            mockMvc
                .options("/secured/member") {
                    header(HttpHeaders.ORIGIN, "http://localhost:3000")
                    header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                }.andReturn()
                .response
        val actual =
            mockMvc
                .get("/secured/member") { header(HttpHeaders.ORIGIN, "http://localhost:3000") }
                .andReturn()
                .response
        assertEquals(401, actual.status)
        listOf(preflight, actual).forEach { response ->
            assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
            assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
        }
    }
}
