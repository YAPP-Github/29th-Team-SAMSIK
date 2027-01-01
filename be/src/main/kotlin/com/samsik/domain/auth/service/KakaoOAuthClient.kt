package com.samsik.domain.auth.service

import com.samsik.domain.auth.AuthErrorCode
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProperties
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/** 카카오 인가 코드를 PKCE code_verifier와 함께 토큰으로 교환한다. 응답의 id_token만 사용하고 카카오 토큰은 저장하지 않는다. */
@Component
class KakaoOAuthClient(
    private val properties: AuthProperties,
    /** 타임아웃을 건 클라이언트(`OAuthClientConfig.oauthRestClient`) */
    private val oauthRestClient: RestClient,
) {
    /** @return 카카오가 발급한 OIDC id_token */
    fun exchangeCodeForIdToken(
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): String {
        val kakao = properties.kakao
        if (redirectUri !in kakao.allowedRedirectUris) {
            throw BusinessException(AuthErrorCode.AUTH_REDIRECT_URI_NOT_ALLOWED)
        }
        if (kakao.clientId.isBlank()) {
            log.error("app.auth.kakao.client-id(KAKAO_CLIENT_ID)가 비어 있습니다.")
            throw BusinessException(AuthErrorCode.AUTH_OAUTH_UNAVAILABLE)
        }
        val form =
            LinkedMultiValueMap<String, String>().apply {
                add("grant_type", "authorization_code")
                add("client_id", kakao.clientId)
                if (kakao.clientSecret.isNotBlank()) add("client_secret", kakao.clientSecret)
                add("redirect_uri", redirectUri)
                add("code", code)
                add("code_verifier", codeVerifier)
            }
        val body =
            try {
                oauthRestClient
                    .post()
                    .uri(kakao.tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .onStatus({ it.is4xxClientError }) { _, response ->
                        // 응답 본문(KOE 코드)은 진단용으로만 남기고 토큰은 남기지 않는다
                        log.info("카카오 토큰 교환 거절: status={}", response.statusCode.value())
                        throw BusinessException(AuthErrorCode.AUTH_OAUTH_CODE_INVALID)
                    }.onStatus({ it.is5xxServerError }) { _, response ->
                        log.warn("카카오 토큰 교환 실패: status={}", response.statusCode.value())
                        throw BusinessException(AuthErrorCode.AUTH_OAUTH_UNAVAILABLE)
                    }.body<Map<String, Any?>>()
            } catch (ex: ResourceAccessException) {
                log.warn("카카오 토큰 교환 연결 실패: {}", ex.message)
                throw BusinessException(AuthErrorCode.AUTH_OAUTH_UNAVAILABLE)
            }
        val idToken = body?.get("id_token") as? String
        if (idToken.isNullOrBlank()) {
            log.error("카카오 토큰 응답에 id_token이 없습니다. 콘솔의 OpenID Connect 활성화와 openid scope를 확인하세요.")
            throw BusinessException(AuthErrorCode.AUTH_OAUTH_ID_TOKEN_INVALID)
        }
        return idToken
    }

    private companion object {
        val log = LoggerFactory.getLogger(KakaoOAuthClient::class.java)
    }
}
