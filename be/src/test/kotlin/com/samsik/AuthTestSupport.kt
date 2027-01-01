package com.samsik

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.jwk.source.JWKSetUnavailableException
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.samsik.global.security.AuthProperties
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date

internal const val TEST_JWT_SECRET = "test-jwt-secret-0123456789abcdef0123456789"
internal const val TEST_CLIENT_ID = "test-client-id"
internal const val TEST_ISSUER = "https://kauth.kakao.com"
internal const val TEST_TOKEN_URI = "https://kauth.kakao.com/oauth/token"
internal const val TEST_REDIRECT_URI = "http://localhost:3000/oauth/kakao/callback"
internal const val TEST_CODE_VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"

internal fun testAuthProperties(
    clientId: String = TEST_CLIENT_ID,
    jwtSecret: String = TEST_JWT_SECRET,
) = AuthProperties(
    jwt = AuthProperties.Jwt(jwtSecret, Duration.ofMinutes(30)),
    refresh =
        AuthProperties.Refresh(
            Duration.ofDays(14),
            cookieSecure = true,
            cookieSameSite = "Lax",
        ),
    kakao =
        AuthProperties.Kakao(
            clientId = clientId,
            clientSecret = "test-client-secret",
            allowedRedirectUris = listOf(TEST_REDIRECT_URI),
            tokenUri = TEST_TOKEN_URI,
            issuer = TEST_ISSUER,
            jwksUri = "https://kauth.kakao.com/.well-known/jwks.json",
        ),
)

/** 시간을 앞으로 돌릴 수 있는 시계 */
internal class MutableClock(
    var now: Instant = Instant.parse("2026-01-01T00:00:00Z"),
) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this
}

/** 테스트용 RSA 키로 카카오 id_token과 JWKS 응답을 만든다. 네트워크는 쓰지 않는다. */
internal object TestIdTokens {
    val signingKey: RSAKey = RSAKeyGenerator(2048).keyID("kid-1").generate()

    /** 공개키를 메모리에서 주는 JWKS 소스 */
    val jwkSource: JWKSource<SecurityContext> = ImmutableJWKSet(JWKSet(signingKey.toPublicJWK()))

    /** 공급자 JWKS를 가져올 수 없는 상황 (JWKSourceBuilder가 조회 실패 때 던지는 예외) */
    val unavailableJwkSource: JWKSource<SecurityContext> =
        JWKSource { _, _ -> throw JWKSetUnavailableException("JWKS 조회 실패", IOException("timeout")) }

    fun create(
        subject: String? = "12345",
        audience: String? = TEST_CLIENT_ID,
        issuer: String = TEST_ISSUER,
        nonce: String? = "nonce-1",
        expiresAt: Instant = Instant.now().plusSeconds(600),
        key: RSAKey = signingKey,
        nickname: String? = "테스터",
        picture: String? = "https://img.example.com/p.jpg",
        email: String? = null,
    ): String {
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(issuer)
                .apply { audience?.let { audience(it) } }
                .subject(subject)
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(expiresAt))
                .apply {
                    nonce?.let { claim("nonce", it) }
                    nickname?.let { claim("nickname", it) }
                    picture?.let { claim("picture", it) }
                    email?.let { claim("email", it) }
                }.build()
        val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        jwt.sign(RSASSASigner(key))
        return jwt.serialize()
    }
}
