package com.samsik.domain.auth.service

import com.samsik.domain.auth.AuthErrorCode
import com.samsik.domain.auth.dto.AuthMemberResponse
import com.samsik.domain.auth.dto.AuthResponse
import com.samsik.domain.auth.dto.SocialLoginRequest
import com.samsik.domain.auth.service.AuthService.AuthResult
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import com.samsik.global.security.JwtProvider
import org.springframework.stereotype.Service
import java.time.Duration

@Service
class AuthServiceImpl(
    strategies: List<SocialLoginStrategy>,
    private val refreshTokenStore: RefreshTokenStore,
    private val jwtProvider: JwtProvider,
) : AuthService {
    private val strategies = strategies.associateBy { it.provider }

    override fun login(
        provider: AuthProvider,
        request: SocialLoginRequest,
    ): AuthResult {
        val user = strategies.getValue(provider).authenticate(request)
        // TODO(2단계): 회원 DB가 생기면 여기서 회원을 조회하거나 만들고 sub를 내부 id로 바꾼다
        val issued = refreshTokenStore.issue(user)
        return resultOf(user, issued.token, issued.maxAge)
    }

    override fun refresh(refreshToken: String?): AuthResult {
        if (refreshToken.isNullOrBlank()) {
            throw BusinessException(AuthErrorCode.AUTH_REFRESH_INVALID)
        }
        return when (val result = refreshTokenStore.rotate(refreshToken)) {
            is RefreshTokenStore.RotateResult.Rotated -> {
                resultOf(result.user, result.token, result.maxAge)
            }

            RefreshTokenStore.RotateResult.Reused -> {
                throw BusinessException(AuthErrorCode.AUTH_REFRESH_REUSED)
            }

            RefreshTokenStore.RotateResult.NotFound -> {
                throw BusinessException(AuthErrorCode.AUTH_REFRESH_INVALID)
            }
        }
    }

    override fun logout(refreshToken: String?) {
        if (!refreshToken.isNullOrBlank()) refreshTokenStore.revoke(refreshToken)
    }

    private fun resultOf(
        user: AuthUser,
        refreshToken: String,
        refreshMaxAge: Duration,
    ) = AuthResult(
        body =
            AuthResponse(
                accessToken = jwtProvider.issueAccess(user),
                expiresIn = jwtProvider.accessTtlSeconds,
                member = AuthMemberResponse.from(user),
            ),
        refreshToken = refreshToken,
        refreshMaxAge = refreshMaxAge,
    )
}
