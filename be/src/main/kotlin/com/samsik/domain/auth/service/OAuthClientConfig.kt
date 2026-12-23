package com.samsik.domain.auth.service

import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.jwk.source.JWKSourceBuilder
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jose.util.DefaultResourceRetriever
import com.samsik.global.security.AuthProperties
import com.samsik.global.security.AuthProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.URI
import java.time.Duration

/**
 * 소셜 로그인 공급자와 통신하는 HTTP 클라이언트와 공급자별 OIDC id_token 검증기.
 * 토큰 교환과 JWKS 조회 모두 연결·읽기 3초 타임아웃을 건다. 구글을 붙이면 `googleIdTokenVerifier` 빈을 추가한다.
 */
@Configuration
class OAuthClientConfig {
    private fun requestFactory() =
        SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(TIMEOUT)
            setReadTimeout(TIMEOUT)
        }

    @Bean
    fun oauthRestClient(): RestClient =
        RestClient.builder().requestFactory(requestFactory()).build()

    @Bean
    fun kakaoIdTokenVerifier(properties: AuthProperties) =
        OidcIdTokenVerifier(
            provider = AuthProvider.KAKAO,
            issuer = properties.kakao.issuer,
            clientId = properties.kakao.clientId,
            jwkSource = remoteJwkSource(properties.kakao.jwksUri),
            nicknameClaim = "nickname",
        )

    /** JWKS 주소에서 공개키를 가져온다. 캐시, 모르는 kid일 때 재조회, 재조회 횟수 제한은 Nimbus 기본값을 쓴다 */
    private fun remoteJwkSource(jwksUri: String): JWKSource<SecurityContext> =
        JWKSourceBuilder
            .create<SecurityContext>(
                URI(jwksUri).toURL(),
                DefaultResourceRetriever(TIMEOUT.toMillis().toInt(), TIMEOUT.toMillis().toInt()),
            ).build()

    private companion object {
        val TIMEOUT: Duration = Duration.ofSeconds(3)
    }
}
