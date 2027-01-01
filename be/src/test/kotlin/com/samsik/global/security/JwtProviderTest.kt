package com.samsik.global.security

import com.samsik.MutableClock
import com.samsik.TEST_JWT_SECRET
import com.samsik.global.exception.BusinessException
import com.samsik.testAuthProperties
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import java.time.Duration
import java.util.Base64
import javax.crypto.spec.SecretKeySpec
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class JwtProviderTest {
    private val clock = MutableClock()
    private val provider = JwtProvider(testAuthProperties(), clock)
    private val user = AuthUser(AuthProvider.KAKAO, "12345", "테스터", "https://img.example.com/p.jpg")

    private fun errorCodeOf(token: String) =
        assertFailsWith<BusinessException> { provider.parseAccess(token) }.errorCode.code

    @Test
    fun `이메일은 Access 토큰에 담지 않는다`() {
        val token = provider.issueAccess(user.copy(email = "user@example.com"))
        assertNull(provider.parseAccess(token).email)
        val payload = String(Base64.getUrlDecoder().decode(token.split(".")[1]))
        assertFalse(payload.contains("user@example.com"))
    }

    @Test
    fun `발급한 Access는 같은 사용자로 해석되고 유효기간은 30분이다`() {
        assertEquals(user, provider.parseAccess(provider.issueAccess(user)))
        assertEquals(1800, provider.accessTtlSeconds)
    }

    @Test
    fun `닉네임과 프로필이 없는 사용자도 발급하고 해석한다`() {
        val anonymous = AuthUser(AuthProvider.KAKAO, "12345", null, null)
        assertEquals(anonymous, provider.parseAccess(provider.issueAccess(anonymous)))
    }

    @Test
    fun `만료 후 30초까지는 시계 오차로 허용한다`() {
        val token = provider.issueAccess(user)
        clock.now = clock.now.plusSeconds(1829)
        assertEquals(user, provider.parseAccess(token))
    }

    @ParameterizedTest(name = "발급 {0}초 뒤")
    @ValueSource(longs = [1830, 86400])
    fun `만료 뒤 허용 오차를 넘으면 AUTH_TOKEN_EXPIRED다`(seconds: Long) {
        val token = provider.issueAccess(user)
        clock.now = clock.now.plusSeconds(seconds)
        assertEquals("AUTH_TOKEN_EXPIRED", errorCodeOf(token))
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["not-a-jwt", "a.b.c", ""])
    fun `JWT 형식이 아니면 AUTH_TOKEN_INVALID다`(token: String) {
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(token))
    }

    @Test
    fun `서명을 바꾸면 AUTH_TOKEN_INVALID다`() {
        val token = provider.issueAccess(user)
        val tampered = token.dropLast(4) + if (token.endsWith("AAAA")) "BBBB" else "AAAA"
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(tampered))
    }

    @Test
    fun `다른 키로 서명한 토큰은 AUTH_TOKEN_INVALID다`() {
        val other =
            JwtProvider(
                testAuthProperties(jwtSecret = "other-secret-0123456789abcdef0123456789"),
                clock,
            )
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(other.issueAccess(user)))
    }

    @ParameterizedTest(name = "typ={0}")
    @ValueSource(strings = ["refresh", "id", ""])
    fun `typ이 access가 아니면 같은 키로 서명했어도 AUTH_TOKEN_INVALID다`(type: String) {
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(sign(type = type)))
    }

    @ParameterizedTest(name = "provider={0}")
    @ValueSource(strings = ["", "kakao", "UNKNOWN"])
    fun `provider가 모르는 값이면 AUTH_TOKEN_INVALID다`(provider: String) {
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(sign(provider = provider)))
    }

    @Test
    fun `provider가 없으면 AUTH_TOKEN_INVALID다`() {
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(sign(provider = null)))
    }

    @Test
    fun `sub가 없으면 AUTH_TOKEN_INVALID다`() {
        assertEquals("AUTH_TOKEN_INVALID", errorCodeOf(sign(subject = null)))
    }

    @Test
    fun `서명 키가 32바이트보다 짧으면 설정 단계에서 막힌다`() {
        assertFailsWith<IllegalArgumentException> {
            AuthProperties.Jwt("short-secret", Duration.ofMinutes(30))
        }
    }

    private fun sign(
        subject: String? = "12345",
        type: String = "access",
        provider: String? = "KAKAO",
    ): String {
        val key = SecretKeySpec(TEST_JWT_SECRET.toByteArray(), "HmacSHA256")
        val claims =
            JwtClaimsSet
                .builder()
                .apply { subject?.let { subject(it) } }
                .issuedAt(clock.now)
                .expiresAt(clock.now.plusSeconds(600))
                .claim("typ", type)
                .apply { provider?.let { claim("provider", it) } }
                .build()
        return NimbusJwtEncoder
            .withSecretKey(key)
            .build()
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .tokenValue
    }
}
