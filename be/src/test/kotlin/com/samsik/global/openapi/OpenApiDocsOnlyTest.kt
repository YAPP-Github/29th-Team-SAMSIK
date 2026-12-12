package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@SpringBootTest(properties = ["spring.profiles.active=", "springdoc.api-docs.enabled=true"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiDocsOnlyTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `명세 속성만 켜면 명세만 열리고 Swagger UI는 닫혀 있다`() {
        mockMvc.get("/v3/api-docs").andExpect { status { isOk() } }
        mockMvc.get("/swagger-ui/index.html").andExpect { status { isUnauthorized() } }
        mockMvc.get("/swagger-ui.html").andExpect { status { isUnauthorized() } }
    }
}
