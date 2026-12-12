package com.samsik.global.security

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration
import org.springframework.mock.env.MockEnvironment
import org.springframework.mock.web.MockHttpServletRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CorsConfigTest {
    @Configuration
    @EnableConfigurationProperties(CorsProperties::class)
    class PropertiesConfig

    private val runner =
        ApplicationContextRunner().withUserConfiguration(
            PropertiesConfig::class.java,
        )

    private fun startupFailureOf(value: String): Throwable? {
        var failure: Throwable? = null
        runner.withPropertyValues("app.cors.allowed-origins=$value").run {
            failure =
                it.startupFailure
        }
        return failure
    }

    @Test
    fun `와일드카드와 잘못된 origin은 기동 단계에서 실패한다`() {
        listOf(
            "*",
            "https://*.example.com",
            "https://app.example.com/",
            "https://app.example.com/path",
            "https://app.example.com?x=1",
            "https://user@app.example.com",
            "app.example.com",
            "ftp://app.example.com",
            "https://",
            "HTTPS://APP.EXAMPLE.COM",
            "https://app.example.com,",
            "https://app.example.com,*",
            "null",
            "https://app.example.com:443",
            "http://localhost:80",
            "https://app.example.com:",
            "https://app.example.com:0",
            "https://app.example.com:99999",
            "https://app.example.com.",
            "http://app.example.com",
            "http://192.168.0.10:3000",
        ).forEach { value ->
            val failure = assertNotNull(startupFailureOf(value), value)
            val cause = generateSequence(failure) { it.cause }.last()
            assertTrue(cause is IllegalArgumentException, "$value -> $cause")
        }
    }

    @Test
    fun `정확한 origin 목록은 그대로 바인딩된다`() {
        runner
            .withPropertyValues(
                "app.cors.allowed-origins=http://localhost:3000,https://app.example.com,https://a.example.com:8443,http://127.0.0.1:3000,http://[::1]:3000",
            ).run {
                assertNull(it.startupFailure)
                assertEquals(
                    listOf(
                        "http://localhost:3000",
                        "https://app.example.com",
                        "https://a.example.com:8443",
                        "http://127.0.0.1:3000",
                        "http://[::1]:3000",
                    ),
                    it.getBean(CorsProperties::class.java).allowedOrigins,
                )
            }
    }

    @Test
    fun `비어 있거나 설정이 없으면 빈 목록이다`() {
        listOf(emptyArray<String>(), arrayOf("app.cors.allowed-origins=")).forEach { values ->
            runner.withPropertyValues(*values).run {
                assertNull(it.startupFailure)
                assertEquals(emptyList(), it.getBean(CorsProperties::class.java).allowedOrigins)
            }
        }
    }

    private fun configOf(vararg origins: String) =
        SecurityConfig()
            .corsConfigurationSource(CorsProperties(origins.toList()), MockEnvironment())
            .getCorsConfiguration(MockHttpServletRequest("GET", "/anything"))

    @Test
    fun `허용 origin이 비어 있으면 어떤 경로에도 CORS 설정이 없다`() {
        assertNull(configOf())
    }

    @Test
    fun `CORS 설정은 정확한 origin과 최소 메서드와 헤더만 허용하고 와일드카드가 없다`() {
        val config =
            assertNotNull(configOf("https://app.example.com", "https://a.example.com:8443"))
        assertEquals(
            listOf("https://app.example.com", "https://a.example.com:8443"),
            config.allowedOrigins,
        )
        assertNull(config.allowedOriginPatterns)
        assertEquals(listOf("GET", "POST", "OPTIONS"), config.allowedMethods)
        assertEquals(listOf("Content-Type", "Authorization"), config.allowedHeaders)
        assertEquals(listOf("X-Request-Id"), config.exposedHeaders)
        assertEquals(false, config.allowCredentials)
        val all =
            config.allowedOrigins.orEmpty() + config.allowedMethods.orEmpty() +
                config.allowedHeaders.orEmpty() + config.exposedHeaders.orEmpty()
        assertTrue(all.none { '*' in it })
    }
}
