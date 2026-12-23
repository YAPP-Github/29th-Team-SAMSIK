package com.samsik.global.security

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("app.auth")
class AuthProperties(
    val jwt: Jwt,
    val refresh: Refresh,
    val kakao: Kakao,
) {
    class Jwt(
        val secret: String,
        val accessTtl: Duration,
    ) {
        init {
            require(secret.toByteArray().size >= MIN_SECRET_BYTES) {
                "app.auth.jwt.secret(JWT_SECRET)은 ${MIN_SECRET_BYTES}바이트 이상이어야 합니다."
            }
        }
    }

    class Refresh(
        val ttl: Duration,
        val cookieSecure: Boolean,
        val cookieSameSite: String,
    ) {
        init {
            require(cookieSameSite in setOf("Strict", "Lax", "None")) {
                "app.auth.refresh.cookie-same-site는 Strict, Lax, None 중 하나여야 합니다: '$cookieSameSite'"
            }
            require(cookieSameSite != "None" || cookieSecure) {
                "SameSite=None 쿠키는 cookie-secure=true여야 합니다."
            }
        }
    }

    class Kakao(
        val clientId: String,
        val clientSecret: String,
        val allowedRedirectUris: List<String> = emptyList(),
        val tokenUri: String,
        val issuer: String,
        val jwksUri: String,
    )

    private companion object {
        const val MIN_SECRET_BYTES = 32
    }
}
