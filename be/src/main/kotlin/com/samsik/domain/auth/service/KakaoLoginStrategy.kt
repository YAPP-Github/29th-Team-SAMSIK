package com.samsik.domain.auth.service

import com.samsik.domain.auth.dto.AuthDto
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import org.springframework.stereotype.Component

/** 카카오 OIDC: 인가 코드를 id_token으로 바꾸고 검증한다. */
@Component
class KakaoLoginStrategy(
    private val kakaoOAuthClient: KakaoOAuthClient,
    private val kakaoIdTokenVerifier: OidcIdTokenVerifier,
) : SocialLoginStrategy {
    override val provider = AuthProvider.KAKAO

    override fun authenticate(request: AuthDto.SocialLoginRequest): AuthUser {
        val idToken =
            kakaoOAuthClient.exchangeCodeForIdToken(
                request.code,
                request.redirectUri,
                request.codeVerifier,
            )
        return kakaoIdTokenVerifier.verify(idToken, request.nonce)
    }
}
