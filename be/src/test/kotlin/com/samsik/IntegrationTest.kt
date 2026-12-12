package com.samsik

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import

/**
 * 전체 컨텍스트와 실서버를 한 번만 띄워 여러 테스트 클래스가 공유한다.
 * 컨텍스트 캐시 키는 속성, 프로파일, 웹 환경으로 정해지므로 이 애너테이션의 값을 클래스별로 바꾸지 않는다.
 * 속성 하나가 다른 검증은 ApplicationContextRunner나 단위 테스트로 내린다.
 * server.tomcat.connection-timeout은 Tomcat 수신 시간 초과 테스트를 빠르게 하려고 줄였다.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.profiles.active=",
        "app.cors.allowed-origins=https://app.example.com,https://admin.example.com:8443",
        "server.tomcat.connection-timeout=1s",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
annotation class IntegrationTest
