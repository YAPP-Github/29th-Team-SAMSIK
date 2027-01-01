package com.samsik.global.security

import com.samsik.global.exception.BusinessException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Authorization: Bearer 헤더의 Access JWT를 검증해 SecurityContext에 AuthUser를 넣는다.
 * 헤더가 없거나 토큰이 잘못돼도 요청을 막지 않고, 인가 단계의 401 응답이 에러 코드를 쓰도록 request attribute에 남긴다.
 * SecurityConfig에서 직접 생성한다(@Component로 두면 서블릿 필터로도 중복 등록된다).
 */
class JwtAuthenticationFilter(
    private val jwtProvider: JwtProvider,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION)
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                val user = jwtProvider.parseAccess(header.removePrefix(BEARER_PREFIX).trim())
                SecurityContextHolder.getContext().authentication =
                    UsernamePasswordAuthenticationToken(user, null, emptyList())
            } catch (ex: BusinessException) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, ex.errorCode)
            }
        }
        filterChain.doFilter(request, response)
    }

    companion object {
        const val AUTH_ERROR_ATTRIBUTE = "com.samsik.auth.error"
        private const val BEARER_PREFIX = "Bearer "
    }
}
