package com.samsik.domain.auth.service

import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import com.samsik.TEST_CLIENT_ID
import com.samsik.TEST_ISSUER
import com.samsik.TestIdTokens
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OidcIdTokenVerifierTest {
    private fun verifier(jwkSource: JWKSource<SecurityContext> = TestIdTokens.jwkSource) =
        OidcIdTokenVerifier(
            provider = AuthProvider.KAKAO,
            issuer = TEST_ISSUER,
            clientId = TEST_CLIENT_ID,
            jwkSource = jwkSource,
            nicknameClaim = "nickname",
        )

    private fun errorCodeOf(idToken: String) =
        assertFailsWith<BusinessException> { verifier().verify(idToken, "nonce-1") }.errorCode.code

    @Test
    fun `서명과 iss, aud, nonce가 맞으면 공급자와 sub, 프로필을 돌려준다`() {
        assertEquals(
            AuthUser(AuthProvider.KAKAO, "12345", "테스터", "https://img.example.com/p.jpg"),
            verifier().verify(TestIdTokens.create(), "nonce-1"),
        )
    }

    @Test
    fun `동의하지 않아 프로필 claim이 없으면 null로 둔다`() {
        assertEquals(
            AuthUser(AuthProvider.KAKAO, "12345", null, null),
            verifier().verify(TestIdTokens.create(nickname = null, picture = null), "nonce-1"),
        )
    }

    @Test
    fun `이메일에 동의했으면 email claim을 담는다`() {
        val idToken = TestIdTokens.create(email = "user@example.com")
        assertEquals("user@example.com", verifier().verify(idToken, "nonce-1").email)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    fun `검증에 실패하면 AUTH_OAUTH_ID_TOKEN_INVALID다`(
        case: String,
        idToken: String,
    ) {
        assertEquals("AUTH_OAUTH_ID_TOKEN_INVALID", errorCodeOf(idToken), case)
    }

    @Test
    fun `공개키를 가져올 수 없으면 AUTH_OAUTH_UNAVAILABLE이다`() {
        val code =
            assertFailsWith<BusinessException> {
                verifier(TestIdTokens.unavailableJwkSource).verify(TestIdTokens.create(), "nonce-1")
            }.errorCode.code
        assertEquals("AUTH_OAUTH_UNAVAILABLE", code)
    }

    companion object {
        @JvmStatic
        fun invalidTokens(): List<Arguments> {
            val otherKey = RSAKeyGenerator(2048).keyID("kid-1").generate()
            return listOf(
                Arguments.of("nonce 불일치", TestIdTokens.create(nonce = "other-nonce")),
                Arguments.of("nonce 없음", TestIdTokens.create(nonce = null)),
                Arguments.of("다른 발급자", TestIdTokens.create(issuer = "https://evil.example.com")),
                Arguments.of("다른 앱의 토큰", TestIdTokens.create(audience = "other-client")),
                Arguments.of("aud 없음", TestIdTokens.create(audience = null)),
                Arguments.of(
                    "만료",
                    TestIdTokens.create(expiresAt = Instant.now().minusSeconds(600)),
                ),
                Arguments.of("같은 kid, 다른 키로 서명", TestIdTokens.create(key = otherKey)),
                Arguments.of("sub 없음", TestIdTokens.create(subject = null)),
                Arguments.of("JWT 아님", "not-a-jwt"),
            )
        }
    }
}
