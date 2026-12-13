package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

// 로깅 시스템은 JVM 전역이라 구조화 로그가 켜지면 로그 줄을 검증하는 다른 테스트가 깨진다
@SpringBootTest(properties = ["spring.profiles.active=prod", "logging.structured.format.console="])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiProdProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    private val closedPaths =
        listOf(
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/swagger-ui.html",
            "/swagger-ui/index.html",
            "/webjars/swagger-ui/index.html",
            "/actuator/env",
        )

    @Test
    fun `운영 프로파일에서는 명세와 Swagger UI 자산과 위험한 actuator가 닫혀 있다`() {
        closedPaths.forEach { path ->
            mockMvc.get(path).andExpect {
                status { isUnauthorized() }
                jsonPath("$.code") { value("AUTHENTICATION_REQUIRED") }
            }
        }
    }

    @Test
    fun `운영 프로파일에서도 health는 열려 있다`() {
        mockMvc.get("/actuator/health").andExpect { status { isOk() } }
    }
}
