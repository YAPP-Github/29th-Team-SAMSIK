package com.samsik.domain.auth.controller

import com.samsik.global.security.AuthProperties
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import java.time.Duration

/** Refresh 토큰 HttpOnly 쿠키. /auth 경로에만 실린다. */
@Component
class RefreshTokenCookie(
    properties: AuthProperties,
) {
    private val secure = properties.refresh.cookieSecure
    private val sameSite = properties.refresh.cookieSameSite

    fun write(
        response: HttpServletResponse,
        token: String,
        maxAge: Duration,
    ) = response.addHeader(HttpHeaders.SET_COOKIE, build(token, maxAge).toString())

    fun clear(response: HttpServletResponse) =
        response.addHeader(HttpHeaders.SET_COOKIE, build("", Duration.ZERO).toString())

    private fun build(
        value: String,
        maxAge: Duration,
    ) = ResponseCookie
        .from(NAME, value)
        .httpOnly(true)
        .secure(secure)
        .sameSite(sameSite)
        .path(PATH)
        .maxAge(maxAge)
        .build()

    companion object {
        const val NAME = "refresh_token"
        private const val PATH = "/auth"
    }
}
