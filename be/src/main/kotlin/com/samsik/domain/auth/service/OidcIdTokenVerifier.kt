package com.samsik.domain.auth.service

import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import com.samsik.domain.auth.AuthErrorCode
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import org.slf4j.LoggerFactory
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtClaimNames
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder

/**
 * OIDC id_token 검증: RS256 서명(JWKS, 캐시), iss, aud, exp, nonce.
 * 공급자마다 설정이 다른 인스턴스를 하나씩 만든다(`OAuthClientConfig`). 네이버처럼 OIDC가 아닌 공급자는 쓰지 않는다.
 * 키 캐시와 모르는 kid일 때 다시 조회하는 일은 JWKSource가 맡는다.
 */
class OidcIdTokenVerifier(
    private val provider: AuthProvider,
    issuer: String,
    clientId: String,
    /** 공급자 공개키 출처. 운영은 JWKS 주소를 캐시와 타임아웃을 두고 조회하는 소스(`OAuthClientConfig`) */
    jwkSource: JWKSource<SecurityContext>,
    /** 닉네임 claim 이름. 카카오 `nickname`, 구글 `name` */
    private val nicknameClaim: String,
    /** 프로필 이미지 claim 이름. 카카오·구글 모두 `picture` */
    private val pictureClaim: String = "picture",
) {
    private val decoder =
        NimbusJwtDecoder
            .withJwkSource(jwkSource)
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .build()
            .apply {
                setJwtValidator(
                    DelegatingOAuth2TokenValidator(
                        JwtValidators.createDefaultWithIssuer(issuer),
                        JwtClaimValidator<List<String>>(JwtClaimNames.AUD) { aud ->
                            clientId in aud
                        },
                    ),
                )
            }

    fun verify(
        idToken: String,
        expectedNonce: String,
    ): AuthUser {
        val jwt =
            try {
                decoder.decode(idToken)
            } catch (ex: BadJwtException) {
                log.info("{} id_token 검증 실패: {}", provider, ex.message)
                throw BusinessException(AuthErrorCode.AUTH_OAUTH_ID_TOKEN_INVALID)
            } catch (ex: JwtException) {
                // JWKS 조회 실패 등
                log.warn("{} id_token 검증 불가: {}", provider, ex.message)
                throw BusinessException(AuthErrorCode.AUTH_OAUTH_UNAVAILABLE)
            }
        val subject = jwt.subject
        if (jwt.getClaimAsString(CLAIM_NONCE) != expectedNonce || subject.isNullOrBlank()) {
            throw BusinessException(AuthErrorCode.AUTH_OAUTH_ID_TOKEN_INVALID)
        }
        return AuthUser(
            provider = provider,
            id = subject,
            nickname = jwt.getClaimAsString(nicknameClaim),
            profileImageUrl = jwt.getClaimAsString(pictureClaim),
            email = jwt.getClaimAsString(CLAIM_EMAIL),
        )
    }

    private companion object {
        const val CLAIM_NONCE = "nonce"

        /** OIDC 표준 claim. 카카오·구글이 같은 이름을 쓴다 */
        const val CLAIM_EMAIL = "email"
        val log = LoggerFactory.getLogger(OidcIdTokenVerifier::class.java)
    }
}
