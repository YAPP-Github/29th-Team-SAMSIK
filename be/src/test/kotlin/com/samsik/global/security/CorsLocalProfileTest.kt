package com.samsik.global.security

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.options
import kotlin.test.assertEquals
import kotlin.test.assertNull

@SpringBootTest(properties = ["spring.profiles.active=local"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class CorsLocalProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private fun preflightFrom(origin: String) =
        mockMvc
            .options("/secured/member") {
                header(HttpHeaders.ORIGIN, origin)
                header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
            }.andReturn()
            .response

    @Test
    fun `local 프로파일은 localhost 3000만 허용한다`() {
        val allowed = preflightFrom("http://localhost:3000")
        assertEquals(200, allowed.status)
        assertEquals(
            "http://localhost:3000",
            allowed.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN),
        )
        val other = preflightFrom("http://localhost:3001")
        assertEquals(403, other.status)
        assertNull(other.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
    }
}
