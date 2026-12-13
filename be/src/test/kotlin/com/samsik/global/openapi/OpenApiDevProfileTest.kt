package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.head
import org.springframework.test.web.servlet.post

// 로깅 시스템은 JVM 전역이라 구조화 로그가 켜지면 로그 줄을 검증하는 다른 테스트가 깨진다
@SpringBootTest(properties = ["spring.profiles.active=dev", "logging.structured.format.console="])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiDevProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `개발 프로파일에서는 명세와 Swagger UI가 인증 없이 열려 있다`() {
        listOf(
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/v3/api-docs/swagger-config",
            "/swagger-ui/index.html",
            "/swagger-ui/swagger-initializer.js",
            "/swagger-ui/swagger-ui-bundle.js",
            "/swagger-ui/swagger-ui.css",
        ).forEach { mockMvc.get(it).andExpect { status { isOk() } } }
        mockMvc.get("/swagger-ui.html").andExpect {
            status { isFound() }
            header { string("Location", "/swagger-ui/index.html") }
        }
    }

    @Test
    fun `Swagger UI 응답의 CSP는 프레임 삽입만 막고 스크립트와 스타일은 제한하지 않는다`() {
        mockMvc.get("/swagger-ui/index.html").andExpect {
            header { string("Content-Security-Policy", "frame-ancestors 'none'") }
        }
    }

    @Test
    fun `개발 프로파일에서도 문서 경로 밖과 쓰기 요청은 닫혀 있다`() {
        listOf(
            "/actuator/env",
            "/webjars/swagger-ui/index.html",
            "/secured/member",
        ).forEach { path -> mockMvc.get(path).andExpect { status { isUnauthorized() } } }
        mockMvc.post("/v3/api-docs").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `개발 프로파일에서 문서 경로의 HEAD도 열려 있다`() {
        listOf("/v3/api-docs", "/swagger-ui/index.html").forEach { path ->
            mockMvc.head(path).andExpect { status { isOk() } }
        }
        mockMvc.head("/swagger-ui.html").andExpect { status { isFound() } }
    }
}
