package com.samsik

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import kotlin.test.assertEquals

/**
 * 프로파일 파일은 컨텍스트를 띄우지 않고 속성으로만 확인한다.
 * dev와 prod를 실제로 띄우면 구조화 로그가 JVM 전역 로깅 시스템을 바꿔 다른 테스트의 로그 검증이 깨질 수 있다.
 */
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

    @ParameterizedTest(name = "{0}: 명세와 UI {1}")
    @CsvSource("dev,true", "local,true", "prod,false", "'',false")
    fun `명세와 Swagger UI는 dev와 local에서만 켜지고 그 외 프로파일은 기본으로 꺼져 있다`(
        profile: String,
        enabled: String,
    ) {
        listOf("springdoc.api-docs.enabled", "springdoc.swagger-ui.enabled").forEach { key ->
            assertEquals(enabled, resolved(profile, key), key)
        }
    }

    @ParameterizedTest(name = "{0}: CORS 허용 origin {1}")
    @CsvSource("local,http://localhost:3000", "dev,", "prod,", "'',")
    fun `CORS 허용 origin 기본값은 local만 localhost 3000이고 나머지는 비어 있다`(
        profile: String,
        origin: String?,
    ) {
        assertEquals(origin ?: "", resolved(profile, "app.cors.allowed-origins"))
    }
}
