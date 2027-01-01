package com.samsik.domain.auth.dto

import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

/** 인증 API의 요청과 응답. 안쪽 클래스 이름이 그대로 OpenAPI 스키마 이름이 된다. */
class AuthDto private constructor() {
    data class SocialLoginRequest(
        @field:NotBlank
        val code: String,
        @field:NotBlank
        val redirectUri: String,
        @field:NotBlank
        val nonce: String,
        /** PKCE code_verifier (RFC 7636): 인가 요청의 code_challenge(S256)를 만든 원본 값 */
        @field:NotBlank
        @field:Pattern(regexp = CODE_VERIFIER_PATTERN, message = "code_verifier 형식이 올바르지 않습니다.")
        val codeVerifier: String,
    )

    /** 로그인과 refresh 응답. 새로고침 후에도 refresh 응답으로 사용자 정보를 복원한다. */
    data class AuthResponse(
        val accessToken: String,
        /** Access Token 남은 시간(초) */
        val expiresIn: Long,
        val member: AuthMemberResponse,
    ) {
        companion object {
            fun of(
                accessToken: String,
                expiresIn: Long,
                user: AuthUser,
            ) = AuthResponse(accessToken, expiresIn, AuthMemberResponse.from(user))
        }
    }

    data class AuthMemberResponse(
        /** 1단계는 공급자의 회원번호. 회원 DB가 생기면 내부 회원 id로 바뀐다 */
        val id: String,
        val provider: AuthProvider,
        val nickname: String?,
        val profileImageUrl: String?,
    ) {
        companion object {
            fun from(user: AuthUser) =
                AuthMemberResponse(user.id, user.provider, user.nickname, user.profileImageUrl)
        }
    }

    private companion object {
        const val CODE_VERIFIER_PATTERN = "^[A-Za-z0-9\\-._~]{43,128}$"
    }
}
