package com.samsik.global.security

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocsAccessConfigTest {
    @Configuration
    @EnableWebSecurity
    @Import(SecurityConfig::class, SecurityProblemHandler::class)
    class ChainConfig {
        @Bean
        fun jsonMapper(): JsonMapper = JsonMapper.builder().build()
    }

    private val runner =
        WebApplicationContextRunner().withUserConfiguration(
            ChainConfig::class.java,
        )

    private fun rootCauseOf(vararg properties: String): String? {
        var message: String? = null
        runner.withPropertyValues(*properties).run { context ->
            message = generateSequence(context.startupFailure) { it.cause }.lastOrNull()?.message
        }
        return message
    }

    @ParameterizedTest(name = "prod에서 api-docs={0} swagger-ui={1}이면 기동 실패")
    @CsvSource("true,false", "false,true", "true,true")
    fun `prod에서 명세나 UI를 켜면 보안 체인 생성이 막힌다`(
        apiDocs: Boolean,
        swaggerUi: Boolean,
    ) {
        val message =
            rootCauseOf(
                "spring.profiles.active=prod",
                "springdoc.api-docs.enabled=$apiDocs",
                "springdoc.swagger-ui.enabled=$swaggerUi",
            )
        assertTrue(message.orEmpty().startsWith("prod 프로파일에서는"), "$message")
    }

    @Test
    fun `prod에서 둘 다 꺼져 있거나 다른 프로파일이면 기동한다`() {
        listOf(
            arrayOf("spring.profiles.active=prod"),
            arrayOf("spring.profiles.active=dev", "springdoc.api-docs.enabled=true"),
            arrayOf("springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"),
        ).forEach { properties ->
            assertEquals(null, rootCauseOf(*properties), "${properties.toList()}")
        }
    }

    // 허용된 경로는 보안을 통과해 핸들러가 없어 404, 막힌 경로는 401
    @ParameterizedTest(name = "api-docs={0} swagger-ui={1} {2} -> {3}")
    @CsvSource(
        "true,false,/v3/api-docs,404",
        "true,false,/swagger-ui/index.html,401",
        "true,false,/swagger-ui.html,401",
        "true,true,/swagger-ui/index.html,404",
        "false,false,/v3/api-docs,401",
    )
    fun `명세와 Swagger UI 경로는 각자의 속성이 켜졌을 때만 열린다`(
        apiDocs: Boolean,
        swaggerUi: Boolean,
        path: String,
        expected: Int,
    ) {
        runner
            .withPropertyValues(
                "springdoc.api-docs.enabled=$apiDocs",
                "springdoc.swagger-ui.enabled=$swaggerUi",
            ).run { context ->
                val mockMvc =
                    MockMvcBuilders
                        .webAppContextSetup(
                            context.sourceApplicationContext as WebApplicationContext,
                        ).apply<DefaultMockMvcBuilder>(springSecurity())
                        .build()
                assertEquals(
                    expected,
                    mockMvc
                        .perform(get(path))
                        .andReturn()
                        .response.status,
                )
            }
    }
}
