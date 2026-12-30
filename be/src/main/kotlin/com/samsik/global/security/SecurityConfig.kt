package com.samsik.global.security

import com.samsik.global.web.REQUEST_ID_HEADER
import jakarta.servlet.DispatcherType
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.AndRequestMatcher
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.filter.CorsFilter
import tools.jackson.databind.json.JsonMapper

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(CorsProperties::class)
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        problemHandler: SecurityProblemHandler,
        corsConfigurationSource: CorsConfigurationSource,
        corsProperties: CorsProperties,
        jwtProvider: JwtProvider,
        jsonMapper: JsonMapper,
        environment: Environment,
        @Value("\${springdoc.api-docs.enabled:false}") apiDocsEnabled: Boolean,
        @Value("\${springdoc.swagger-ui.enabled:false}") swaggerUiEnabled: Boolean,
        @Value("\${management.endpoints.web.base-path:/actuator}") actuatorBasePath: String,
    ): SecurityFilterChain {
        requireDocsClosedInProd(environment, apiDocsEnabled, swaggerUiEnabled)
        val errorDispatch =
            AndRequestMatcher(
                DispatcherTypeRequestMatcher(DispatcherType.ERROR),
                PathPatternRequestMatcher.withDefaults().matcher("/error"),
            )
        val readMethods = listOf(HttpMethod.GET, HttpMethod.HEAD)
        http {
            cors { configurationSource = corsConfigurationSource }
            // 쿠키를 읽는 /auth/** POST는 AuthCsrfFilter가 같은 출처 또는 허용 origin + 사용자 지정 헤더로 방어한다
            csrf { disable() }
            logout { disable() }
            headers {
                referrerPolicy { policy = ReferrerPolicy.NO_REFERRER }
                contentSecurityPolicy { policyDirectives = "frame-ancestors 'none'" }
            }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            exceptionHandling {
                authenticationEntryPoint = problemHandler
                accessDeniedHandler = problemHandler
            }
            addFilterAfter<CorsFilter>(
                AuthCsrfFilter(corsProperties.allowedOrigins.toSet(), jsonMapper),
            )
            addFilterBefore<UsernamePasswordAuthenticationFilter>(
                JwtAuthenticationFilter(jwtProvider),
            )
            authorizeHttpRequests {
                authorize(errorDispatch, permitAll)
                // 로그인 전이거나 Access가 만료된 상태에서 호출하는 인증 API (Refresh 쿠키로 처리)
                authorize(HttpMethod.POST, "/auth/kakao/login", permitAll)
                authorize(HttpMethod.POST, "/auth/refresh", permitAll)
                authorize(HttpMethod.POST, "/auth/logout", permitAll)
                authorize("$actuatorBasePath/health", permitAll)
                authorize(HttpMethod.GET, "$actuatorBasePath/health/liveness", permitAll)
                authorize("$actuatorBasePath/**", denyAll)
                if (apiDocsEnabled) {
                    readMethods.forEach { method ->
                        authorize(method, "/v3/api-docs", permitAll)
                        authorize(method, "/v3/api-docs.yaml", permitAll)
                        authorize(method, "/v3/api-docs/**", permitAll)
                        if (swaggerUiEnabled) {
                            authorize(method, "/swagger-ui.html", permitAll)
                            authorize(method, "/swagger-ui/**", permitAll)
                        }
                    }
                }
                authorize(anyRequest, authenticated)
            }
        }
        return http.build()
    }

    @Bean
    fun corsConfigurationSource(
        properties: CorsProperties,
        environment: Environment,
    ): CorsConfigurationSource =
        UrlBasedCorsConfigurationSource().apply {
            if (properties.allowedOrigins.isEmpty()) {
                if (environment.acceptsProfiles(Profiles.of("dev", "prod"))) {
                    log.warn(
                        "app.cors.allowed-origins(CORS_ALLOWED_ORIGINS)가 비어 있어 CORS가 비활성입니다. " +
                            "브라우저의 FE 호출이 모두 차단됩니다. 활성 프로파일: {}",
                        environment.activeProfiles.joinToString(),
                    )
                }
            } else {
                registerCorsConfiguration(
                    "/**",
                    CorsConfiguration().apply {
                        allowedOrigins = properties.allowedOrigins
                        allowedMethods = listOf("GET", "POST", "OPTIONS")
                        allowedHeaders =
                            listOf("Content-Type", "Authorization", AuthCsrfFilter.CSRF_HEADER)
                        exposedHeaders = listOf(REQUEST_ID_HEADER)
                        // Refresh를 HttpOnly 쿠키로 주고받기 위해 필요하다. origin은 정확 일치만 허용한다
                        allowCredentials = true
                        setMaxAge(CORS_MAX_AGE_SECONDS)
                    },
                )
            }
        }
}

private fun requireDocsClosedInProd(
    environment: Environment,
    apiDocsEnabled: Boolean,
    swaggerUiEnabled: Boolean,
) {
    check(
        !environment.acceptsProfiles(Profiles.of("prod")) || !(apiDocsEnabled || swaggerUiEnabled),
    ) {
        "prod 프로파일에서는 springdoc.api-docs.enabled와 springdoc.swagger-ui.enabled를 켤 수 없습니다."
    }
}

private const val CORS_MAX_AGE_SECONDS = 3600L
private val log = LoggerFactory.getLogger(SecurityConfig::class.java)
