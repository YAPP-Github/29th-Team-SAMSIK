package com.samsik.global.security

import com.samsik.global.exception.BusinessException
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import javax.crypto.spec.SecretKeySpec

/** 우리 서비스의 Access JWT(HS256)를 발급하고 검증한다. */
@Component
class JwtProvider(
    properties: AuthProperties,
    private val clock: Clock,
) {
    private val accessTtl = properties.jwt.accessTtl
    private val key = SecretKeySpec(properties.jwt.secret.toByteArray(), "HmacSHA256")
    private val encoder = NimbusJwtEncoder.withSecretKey(key).build()

    // 만료와 typ은 직접 검사해 에러 코드를 구분한다
    private val decoder =
        NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build().apply {
            setJwtValidator { OAuth2TokenValidatorResult.success() }
        }

    val accessTtlSeconds: Long get() = accessTtl.seconds

    fun issueAccess(user: AuthUser): String {
        val now = clock.instant()
        val claims =
            JwtClaimsSet
                .builder()
                .subject(user.id)
                .issuedAt(now)
                .expiresAt(now.plus(accessTtl))
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .claim(CLAIM_PROVIDER, user.provider.name)
                .apply {
                    user.nickname?.let { claim(CLAIM_NICKNAME, it) }
                    user.profileImageUrl?.let { claim(CLAIM_PROFILE_IMAGE_URL, it) }
                }.build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        return encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }

    /** @throws BusinessException AUTH_TOKEN_EXPIRED, AUTH_TOKEN_INVALID */
    fun parseAccess(token: String): AuthUser {
        val jwt =
            try {
                decoder.decode(token)
            } catch (_: JwtException) {
                throw BusinessException(SecurityErrorCode.AUTH_TOKEN_INVALID)
            }
        val subject = jwt.subject
        val provider = AuthProvider.entries.find { it.name == jwt.getClaimAsString(CLAIM_PROVIDER) }
        if (jwt.getClaimAsString(CLAIM_TYPE) != TYPE_ACCESS || subject.isNullOrBlank() ||
            provider == null
        ) {
            throw BusinessException(SecurityErrorCode.AUTH_TOKEN_INVALID)
        }
        val expiresAt =
            jwt.expiresAt ?: throw BusinessException(SecurityErrorCode.AUTH_TOKEN_INVALID)
        if (!clock.instant().minus(CLOCK_SKEW).isBefore(expiresAt)) {
            throw BusinessException(SecurityErrorCode.AUTH_TOKEN_EXPIRED)
        }
        return AuthUser(
            provider = provider,
            id = subject,
            nickname = jwt.getClaimAsString(CLAIM_NICKNAME),
            profileImageUrl = jwt.getClaimAsString(CLAIM_PROFILE_IMAGE_URL),
        )
    }

    private companion object {
        const val CLAIM_TYPE = "typ"
        const val CLAIM_PROVIDER = "provider"
        const val CLAIM_NICKNAME = "nickname"
        const val CLAIM_PROFILE_IMAGE_URL = "profileImageUrl"
        const val TYPE_ACCESS = "access"
        val CLOCK_SKEW: Duration = Duration.ofSeconds(30)
    }
}
