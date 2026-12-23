package com.samsik.domain.auth.service

import com.samsik.domain.auth.dto.AuthDto
import com.samsik.global.security.AuthProvider
import java.time.Duration

interface AuthService {
    /** 공급자에게 사용자를 확인받고 Access와 Refresh를 발급한다. */
    fun login(
        provider: AuthProvider,
        request: AuthDto.SocialLoginRequest,
    ): AuthResult

    /** Refresh를 새 토큰으로 바꾸고 새 Access를 발급한다. */
    fun refresh(refreshToken: String?): AuthResult

    /** Refresh를 폐기한다. */
    fun logout(refreshToken: String?)

    /** 응답 본문과, Controller가 쿠키로 내려줄 Refresh */
    class AuthResult(
        val body: AuthDto.AuthResponse,
        val refreshToken: String,
        val refreshMaxAge: Duration,
    )
}
