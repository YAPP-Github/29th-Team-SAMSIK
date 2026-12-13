package com.samsik.fixture

import com.samsik.global.security.SecurityProblemHandler
import jakarta.servlet.DispatcherType
import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.slf4j.LoggerFactory
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.json.JsonMapper
import java.util.EnumSet

enum class FixtureStatus { ACTIVE, INACTIVE }

data class FixtureAddress(
    val city: String,
    val zip: String?,
)

data class FixtureResponse(
    val address: FixtureAddress,
    val nickname: String?,
    val status: FixtureStatus,
)

data class FixtureRequest(
    @field:NotBlank val name: String,
    val status: FixtureStatus,
)

data class FixtureQuery(
    val keyword: String?,
    val page: Int = 0,
)

@RestController
@RequestMapping("/fixtures")
class FixtureController {
    @GetMapping
    fun listFixtures(query: FixtureQuery): FixtureResponse = TODO()

    @PostMapping
    fun createFixture(
        @Valid @RequestBody request: FixtureRequest,
    ): FixtureResponse = TODO()
}

@RestController
@RequestMapping("/secured")
class SecuredFixtureController {
    @GetMapping("/member")
    fun getMember() = "member"

    @PostMapping("/member")
    fun postMember() = "member"

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    fun getAdmin() = "admin"
}

private val log = LoggerFactory.getLogger(FixtureFilters::class.java)

@Configuration
class FixtureFilters {
    @Bean
    fun containerErrorFixtureFilter(): FilterRegistrationBean<Filter> =
        FilterRegistrationBean<Filter>(
            Filter { request: ServletRequest, response: ServletResponse, chain: FilterChain ->
                val path = (request as HttpServletRequest).requestURI
                when (path) {
                    "/fixtures/filter/send-error" -> {
                        log.info("sendError 호출 전")
                        (response as HttpServletResponse).sendError(
                            HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        )
                    }

                    "/fixtures/filter/throw" -> {
                        error("filter-secret-detail")
                    }

                    else -> {
                        chain.doFilter(request, response)
                    }
                }
            },
        ).apply {
            order = Ordered.HIGHEST_PRECEDENCE + 10
            setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST))
        }
}

@Configuration
class FixtureSecurityConfig {
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    fun fixtureSecurityFilterChain(
        http: HttpSecurity,
        jsonMapper: JsonMapper,
    ): SecurityFilterChain {
        val problemHandler = SecurityProblemHandler(jsonMapper)
        http {
            securityMatcher("/examples/**", "/fixtures/**")
            csrf { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            exceptionHandling {
                authenticationEntryPoint = problemHandler
                accessDeniedHandler = problemHandler
            }
            authorizeHttpRequests { authorize(anyRequest, permitAll) }
        }
        return http.build()
    }
}
