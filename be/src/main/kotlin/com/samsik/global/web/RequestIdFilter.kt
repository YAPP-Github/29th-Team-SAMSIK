package com.samsik.global.web

import jakarta.servlet.DispatcherType
import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import java.util.EnumSet
import java.util.UUID

const val REQUEST_ID_HEADER = "X-Request-Id"
const val REQUEST_ID_MDC_KEY = "requestId"

private const val REQUEST_ID_ATTRIBUTE = REQUEST_ID_MDC_KEY
private val SAFE_REQUEST_ID = Regex("[A-Za-z0-9._-]{8,64}")

class RequestIdFilter : Filter {
    override fun doFilter(
        request: ServletRequest,
        response: ServletResponse,
        chain: FilterChain,
    ) {
        val http = request as HttpServletRequest
        val requestId =
            http.getAttribute(REQUEST_ID_ATTRIBUTE) as? String
                ?: resolve(http.getHeader(REQUEST_ID_HEADER)).also {
                    http.setAttribute(REQUEST_ID_ATTRIBUTE, it)
                }
        (response as HttpServletResponse).setHeader(REQUEST_ID_HEADER, requestId)
        MDC.put(REQUEST_ID_MDC_KEY, requestId)
        try {
            chain.doFilter(request, response)
        } finally {
            MDC.remove(REQUEST_ID_MDC_KEY)
        }
    }

    private fun resolve(incoming: String?): String =
        incoming?.takeIf { SAFE_REQUEST_ID.matches(it) } ?: UUID.randomUUID().toString()
}

@Configuration
class RequestIdConfig {
    @Bean
    fun requestIdFilterRegistration(): FilterRegistrationBean<RequestIdFilter> =
        FilterRegistrationBean(RequestIdFilter()).apply {
            order = Ordered.HIGHEST_PRECEDENCE
            setDispatcherTypes(
                EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR, DispatcherType.ASYNC),
            )
        }
}
