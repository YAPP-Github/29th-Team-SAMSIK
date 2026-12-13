package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@SpringBootTest(properties = ["spring.profiles.active=dev"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiDevProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `개발 프로파일에서는 명세와 Swagger UI가 열려 있다`() {
        mockMvc.get("/v3/api-docs").andExpect { status { isOk() } }
        mockMvc.get("/swagger-ui/index.html").andExpect { status { isOk() } }
    }
}
