package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.request

@SpringBootTest(properties = ["spring.profiles.active=dev"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiDevProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource(
        "GET,/v3/api-docs,200",
        "GET,/v3/api-docs.yaml,200",
        "GET,/v3/api-docs/swagger-config,200",
        "GET,/swagger-ui/index.html,200",
        "GET,/swagger-ui/swagger-ui.css,200",
        "GET,/swagger-ui.html,302",
        "HEAD,/v3/api-docs,200",
        "HEAD,/swagger-ui/index.html,200",
        "HEAD,/swagger-ui.html,302",
        "GET,/webjars/swagger-ui/index.html,401",
        "POST,/v3/api-docs,401",
    )
    fun `개발 프로파일에서 명세와 Swagger UI는 읽기만 인증 없이 열리고 그 밖은 닫혀 있다`(
        method: String,
        path: String,
        status: Int,
    ) {
        mockMvc.request(HttpMethod.valueOf(method), path).andExpect { status { isEqualTo(status) } }
    }

    @Test
    fun `swagger-ui html은 UI 첫 화면으로 이동시킨다`() {
        mockMvc.get("/swagger-ui.html").andExpect {
            header { string("Location", "/swagger-ui/index.html") }
        }
    }
}
