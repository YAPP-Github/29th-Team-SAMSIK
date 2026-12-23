package com.samsik.global.security

import com.samsik.global.exception.problemInstance
import com.samsik.global.exception.toProblemDetail
import com.samsik.global.exception.writeProblem
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.web.filter.OncePerRequestFilter
import tools.jackson.databind.json.JsonMapper

/**
 * Refresh 쿠키를 읽는 /auth/ 하위 POST의 CSRF 방어.
 * CORS 설정과 독립적으로 Origin 허용 목록과 사용자 지정 헤더(preflight 강제)를 모두 요구한다.
 * 허용 목록이 비어 있으면 모두 거절한다.
 */
class AuthCsrfFilter(
    private val allowedOrigins: Set<String>,
    private val jsonMapper: JsonMapper,
) : OncePerRequestFilter() {
    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        request.method != HttpMethod.POST.name() || !request.requestURI.startsWith(AUTH_PATH_PREFIX)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val origin = request.getHeader(HttpHeaders.ORIGIN)
        val marker = request.getHeader(CSRF_HEADER)
        if (origin == null || origin !in allowedOrigins || marker != CSRF_HEADER_VALUE) {
            val body = SecurityErrorCode.AUTH_CSRF_REJECTED.toProblemDetail()
            body.instance = problemInstance(request.requestURI)
            response.writeProblem(jsonMapper, body)
            return
        }
        filterChain.doFilter(request, response)
    }

    companion object {
        const val CSRF_HEADER = "X-Requested-With"
        const val CSRF_HEADER_VALUE = "nugett"
        private const val AUTH_PATH_PREFIX = "/auth/"
    }
}
