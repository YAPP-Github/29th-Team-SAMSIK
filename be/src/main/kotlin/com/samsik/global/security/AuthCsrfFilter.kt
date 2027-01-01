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
 * 브라우저는 교차 출처 POST에 Origin을 실어 보내므로 요청 출처와 같은 Origin(Swagger UI, 같은 출처 도구)은 통과시킨다.
 * 그 밖의 출처는 허용 목록에 있고 X-Requested-With 사용자 지정 헤더(preflight 강제)가 있을 때만 통과한다.
 * 허용 목록이 비어 있어도 같은 출처는 통과한다.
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
        val sameOrigin = origin != null && origin.equals(requestOrigin(request), ignoreCase = true)
        val allowedCrossOrigin =
            origin != null && origin in allowedOrigins &&
                request.getHeader(CSRF_HEADER) == CSRF_HEADER_VALUE
        if (!sameOrigin && !allowedCrossOrigin) {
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

        private fun requestOrigin(request: HttpServletRequest): String {
            val scheme = request.scheme.lowercase()
            val host =
                request.serverName.let {
                    if (":" in it &&
                        !it.startsWith("[")
                    ) {
                        "[$it]"
                    } else {
                        it
                    }
                }
            val port = request.serverPort
            val defaultPort = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
            return if (defaultPort || port <= 0) "$scheme://$host" else "$scheme://$host:$port"
        }
    }
}
