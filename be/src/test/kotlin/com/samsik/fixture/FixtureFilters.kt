package com.samsik.fixture

import jakarta.servlet.DispatcherType
import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import java.util.EnumSet

@Configuration
class FixtureFilters {
    @Bean
    fun containerErrorFixtureFilter(): FilterRegistrationBean<Filter> =
        FilterRegistrationBean<Filter>(
            Filter { request: ServletRequest, response: ServletResponse, chain: FilterChain ->
                val path = (request as HttpServletRequest).requestURI
                when (path) {
                    "/fixtures/filter/send-error" -> {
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
