package com.samsik.global.security

import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.savedrequest.NullRequestCache
import org.springframework.security.web.util.matcher.DispatcherTypeRequestMatcher
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
@EnableConfigurationProperties(CorsProperties::class)
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        problemHandler: SecurityProblemHandler,
        corsConfigurationSource: CorsConfigurationSource,
        @Value("\${springdoc.api-docs.enabled:false}") apiDocsEnabled: Boolean,
        @Value("\${springdoc.swagger-ui.enabled:false}") swaggerUiEnabled: Boolean,
    ): SecurityFilterChain {
        http {
            cors { configurationSource = corsConfigurationSource }
            csrf { disable() }
            logout { disable() }
            requestCache { requestCache = NullRequestCache() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            exceptionHandling {
                authenticationEntryPoint = problemHandler
                accessDeniedHandler = problemHandler
            }
            authorizeHttpRequests {
                authorize(DispatcherTypeRequestMatcher(DispatcherType.ERROR), permitAll)
                authorize("/actuator/health", permitAll)
                if (apiDocsEnabled) {
                    authorize(HttpMethod.GET, "/v3/api-docs", permitAll)
                    authorize(HttpMethod.GET, "/v3/api-docs.yaml", permitAll)
                    authorize(HttpMethod.GET, "/v3/api-docs/**", permitAll)
                    if (swaggerUiEnabled) {
                        authorize(HttpMethod.GET, "/swagger-ui.html", permitAll)
                        authorize(HttpMethod.GET, "/swagger-ui/**", permitAll)
                    }
                }
                authorize(anyRequest, authenticated)
            }
        }
        return http.build()
    }

    @Bean
    fun corsConfigurationSource(properties: CorsProperties): CorsConfigurationSource =
        UrlBasedCorsConfigurationSource().apply {
            if (properties.allowedOrigins.isNotEmpty()) {
                registerCorsConfiguration(
                    "/**",
                    CorsConfiguration().apply {
                        allowedOrigins = properties.allowedOrigins
                        allowedMethods = listOf("GET", "POST", "OPTIONS")
                        allowedHeaders = listOf("Content-Type", "Authorization")
                        allowCredentials = true
                        setMaxAge(CORS_MAX_AGE_SECONDS)
                    },
                )
            }
        }
}

private const val CORS_MAX_AGE_SECONDS = 3600L
