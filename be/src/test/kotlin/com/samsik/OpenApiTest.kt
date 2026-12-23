package com.samsik

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import

/**
 * 명세와 Swagger UI를 켠 컨텍스트를 공유한다.
 * dev와 prod 프로파일은 구조화 로그가 JVM 전역 로깅을 바꿔 다른 테스트를 깨므로 속성만 켠다(값은 ProfileConfigTest가 고정).
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(
    properties = [
        "spring.profiles.active=",
        "app.auth.jwt.secret=test-jwt-secret-0123456789abcdef0123456789",
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
annotation class OpenApiTest
