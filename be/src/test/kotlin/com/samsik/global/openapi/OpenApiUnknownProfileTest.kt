package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

@SpringBootTest(properties = ["spring.profiles.active=staging"])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiUnknownProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `프로파일 목록에 없는 새 프로파일은 문서 경로가 기본으로 닫혀 있다`() {
        listOf(
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/swagger-ui/index.html",
            "/swagger-ui.html",
        ).forEach {
            mockMvc.get(it).andExpect { status { isUnauthorized() } }
        }
    }
}
