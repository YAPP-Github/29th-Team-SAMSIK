package com.samsik

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import

/**
 * 전체 컨텍스트와 실서버를 한 번만 띄워 모든 통합 테스트가 공유한다.
 * 컨텍스트 캐시 키가 바뀌지 않도록 값을 클래스별로 바꾸지 않고, 속성 하나가 다른 검증은 단위 테스트로 내린다.
 * connection-timeout 1s는 Tomcat 수신 시간 초과 테스트용이다. Sentry는 가짜 DSN으로 켜고 전송만 메모리에 모은다.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.profiles.active=",
        "app.auth.jwt.secret=test-jwt-secret-0123456789abcdef0123456789",
        "app.cors.allowed-origins=https://app.example.com,https://admin.example.com:8443",
        "server.tomcat.connection-timeout=1s",
        "sentry.dsn=https://public@sentry.invalid/1",
        "sentry.environment=test",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class, SentryTestConfiguration::class)
annotation class IntegrationTest
