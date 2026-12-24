package com.samsik.global.security

import com.samsik.OpenApiTest
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.request
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `@Configuration`을 붙이면 컴포넌트 스캔에 잡혀 다른 컨텍스트를 깨므로 붙이지 않는다. */
@EnableWebSecurity
@Import(SecurityConfig::class, SecurityProblemHandler::class)
private class ChainConfig {
    @Bean
    fun jsonMapper(): JsonMapper = JsonMapper.builder().build()

    @Bean
    fun jwtProvider(): JwtProvider =
        JwtProvider(
            AuthProperties(
                jwt =
                    AuthProperties.Jwt(
                        "test-jwt-secret-0123456789abcdef0123456789",
                        Duration.ofMinutes(30),
                    ),
                refresh =
                    AuthProperties.Refresh(
                        Duration.ofDays(14),
                        cookieSecure = true,
                        cookieSameSite = "Lax",
                    ),
                kakao = AuthProperties.Kakao("", "", emptyList(), "", "", ""),
            ),
            Clock.systemUTC(),
        )
}

@OpenApiTest
class DocsAccessTest(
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
    fun `명세와 Swagger UI는 읽기만 인증 없이 열리고 그 밖은 닫혀 있다`(
        method: String,
        path: String,
        status: Int,
    ) {
        mockMvc.request(HttpMethod.valueOf(method), path).andExpect { status { isEqualTo(status) } }
    }

    @Test
    fun `Swagger UI는 브라우저 새로고침 뒤에도 인증 토큰을 유지한다`() {
        mockMvc.get("/swagger-ui/swagger-initializer.js").andExpect {
            status { isOk() }
            content { string(containsString("persistAuthorization")) }
        }
    }

    @Test
    fun `swagger-ui html은 UI 첫 화면으로 이동시키고 Swagger UI의 CSP는 프레임 삽입만 막는다`() {
        mockMvc.get("/swagger-ui.html").andExpect {
            header { string("Location", "/swagger-ui/index.html") }
        }
        mockMvc.get("/swagger-ui/index.html").andExpect {
            header { string("Content-Security-Policy", "frame-ancestors 'none'") }
        }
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

    @ParameterizedTest(name = "{0}에서 api-docs={1}")
    @CsvSource("prod,false", "dev,true")
    fun `prod에서 둘 다 꺼져 있거나 다른 프로파일이면 기동한다`(
        profile: String,
        apiDocs: Boolean,
    ) {
        assertNull(
            rootCauseOf("spring.profiles.active=$profile", "springdoc.api-docs.enabled=$apiDocs"),
        )
    }

    // 허용된 경로는 보안을 통과해 핸들러가 없어 404, 막힌 경로는 401
    @ParameterizedTest(name = "api-docs={0} swagger-ui={1} {2} -> {3}")
    @CsvSource(
        "true,false,/v3/api-docs,404",
        "true,false,/swagger-ui/index.html,401",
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
                val chain =
                    MockMvcBuilders
                        .webAppContextSetup(
                            context.sourceApplicationContext as WebApplicationContext,
                        ).apply<DefaultMockMvcBuilder>(springSecurity())
                        .build()
                assertEquals(
                    expected,
                    chain
                        .perform(get(path))
                        .andReturn()
                        .response.status,
                )
            }
    }
}
