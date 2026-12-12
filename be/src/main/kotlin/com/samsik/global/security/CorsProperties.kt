package com.samsik.global.security

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

@ConfigurationProperties("app.cors")
class CorsProperties(
    val allowedOrigins: List<String> = emptyList(),
) {
    init {
        allowedOrigins.forEach { origin ->
            require(isExactOrigin(origin)) {
                "app.cors.allowed-origins는 소문자 scheme://host[:port] 형식의 정확한 origin만 허용합니다: '$origin'"
            }
        }
    }

    private fun isExactOrigin(origin: String): Boolean {
        val uri = runCatching { URI(origin) }.getOrNull() ?: return false
        return origin == origin.lowercase() &&
            '*' !in origin &&
            uri.scheme in setOf("http", "https") &&
            !uri.host.isNullOrEmpty() &&
            uri.rawUserInfo == null &&
            uri.rawPath.isNullOrEmpty() &&
            uri.rawQuery == null &&
            uri.rawFragment == null
    }
}
