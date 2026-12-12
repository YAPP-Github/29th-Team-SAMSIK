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
                "app.cors.allowed-origins는 소문자 scheme://host[:port] 형식의 정확한 origin만 허용합니다(기본 포트 생략, http는 localhost 전용): '$origin'"
            }
        }
    }

    private fun isExactOrigin(origin: String): Boolean {
        val uri = runCatching { URI(origin) }.getOrNull() ?: return false
        val host = uri.host ?: return false
        val canonical = "${uri.scheme}://$host" + if (uri.port == -1) "" else ":${uri.port}"
        return origin == canonical &&
            origin == origin.lowercase() &&
            uri.scheme in setOf("http", "https") &&
            !host.endsWith('.') &&
            (uri.port == -1 || uri.port in 1..MAX_PORT) &&
            !isDefaultPort(uri.scheme, uri.port) &&
            (uri.scheme == "https" || host in LOOPBACK_HOSTS)
    }

    private fun isDefaultPort(
        scheme: String,
        port: Int,
    ): Boolean =
        (scheme == "http" && port == HTTP_PORT) || (scheme == "https" && port == HTTPS_PORT)

    private companion object {
        const val MAX_PORT = 65535
        const val HTTP_PORT = 80
        const val HTTPS_PORT = 443
        val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "[::1]")
    }
}
