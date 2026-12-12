package com.samsik

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import kotlin.test.assertEquals

class ProfileConfigTest {
    private fun resolved(
        profile: String,
        key: String,
    ): String? {
        var value: String? = null
        ApplicationContextRunner()
            .withInitializer(ConfigDataApplicationContextInitializer())
            .withPropertyValues("spring.profiles.active=$profile")
            .run { value = it.environment.getProperty(key) }
        return value
    }

    @Test
    fun `명세와 Swagger UI는 dev와 local에서만 켜지고 그 외 프로파일은 기본으로 꺼져 있다`() {
        val expected =
            mapOf(
                "dev" to "true",
                "local" to "true",
                "prod" to "false",
                "staging" to "false",
                "" to "false",
            )
        expected.forEach { (profile, enabled) ->
            listOf("springdoc.api-docs.enabled", "springdoc.swagger-ui.enabled").forEach { key ->
                assertEquals(enabled, resolved(profile, key), "$profile $key")
            }
        }
    }

    @Test
    fun `CORS 허용 origin 기본값은 local만 localhost 3000이고 나머지는 비어 있다`() {
        assertEquals("http://localhost:3000", resolved("local", "app.cors.allowed-origins"))
        listOf("dev", "prod", "staging", "").forEach { profile ->
            assertEquals("", resolved(profile, "app.cors.allowed-origins"), profile)
        }
    }
}
