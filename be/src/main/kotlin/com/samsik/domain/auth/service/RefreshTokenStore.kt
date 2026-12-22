package com.samsik.domain.auth.service

import com.samsik.global.security.AuthProperties
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.RedisScript
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID

/**
 * Refresh 토큰을 Redis에 저장한다. 원문이 아닌 SHA-256 해시를 키로 쓴다.
 *
 * - auth:rt:{hash}          유효한 토큰, 값은 RefreshSession JSON, TTL = family 남은 시간
 * - auth:rt-used:{hash}     이미 쓴 토큰 표시(재사용 탐지), 값은 familyId
 * - auth:family:{familyId}  family에 속한 토큰 해시 집합(전체 폐기용)
 *
 * family 만료는 로그인 시점 기준 절대 만료이며 rotation으로 연장하지 않는다.
 */
@Component
class RefreshTokenStore(
    private val redis: StringRedisTemplate,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
    properties: AuthProperties,
) {
    private val ttl = properties.refresh.ttl
    private val random = SecureRandom()

    sealed interface RotateResult {
        data class Rotated(
            val token: String,
            val user: AuthUser,
            val maxAge: Duration,
        ) : RotateResult

        data object Reused : RotateResult

        data object NotFound : RotateResult
    }

    data class Issued(
        val token: String,
        val maxAge: Duration,
    )

    /** 로그인: 새 family를 만들고 첫 Refresh를 발급한다. */
    fun issue(user: AuthUser): Issued {
        val session =
            RefreshSession(
                provider = user.provider,
                id = user.id,
                nickname = user.nickname,
                profileImageUrl = user.profileImageUrl,
                familyId = UUID.randomUUID().toString(),
                familyExpiresAt = clock.instant().plus(ttl).epochSecond,
            )
        val token = newToken()
        save(token, session, ttl)
        return Issued(token, ttl)
    }

    /** 재발급: 쓴 토큰을 원자적으로 꺼내고 같은 family로 새 토큰을 발급한다. */
    fun rotate(token: String): RotateResult {
        val hash = hash(token)
        val result =
            redis.execute(ROTATE_SCRIPT, listOf(tokenKey(hash), usedKey(hash)))
                ?: return RotateResult.NotFound
        return when (result.firstOrNull()) {
            "OK" -> {
                val session = jsonMapper.readValue<RefreshSession>(result[1])
                val remaining =
                    Duration.between(
                        clock.instant(),
                        Instant.ofEpochSecond(session.familyExpiresAt),
                    )
                if (remaining.isNegative || remaining.isZero) return RotateResult.NotFound
                redis.opsForValue().set(usedKey(hash), session.familyId, remaining)
                val newToken = newToken()
                save(newToken, session, remaining)
                RotateResult.Rotated(newToken, session.toAuthUser(), remaining)
            }

            "REUSED" -> {
                revokeFamily(result[1])
                RotateResult.Reused
            }

            else -> {
                RotateResult.NotFound
            }
        }
    }

    /** 로그아웃: 토큰이 속한 family 전체를 폐기한다. 없는 토큰이면 아무것도 하지 않는다. */
    fun revoke(token: String) {
        val hash = hash(token)
        val familyId =
            redis
                .opsForValue()
                .get(
                    tokenKey(hash),
                )?.let { jsonMapper.readValue<RefreshSession>(it).familyId }
                ?: redis.opsForValue().get(usedKey(hash))
                ?: return
        revokeFamily(familyId)
    }

    private fun revokeFamily(familyId: String) {
        val familyKey = familyKey(familyId)
        val hashes = redis.opsForSet().members(familyKey).orEmpty()
        redis.delete(hashes.map { tokenKey(it) } + familyKey)
    }

    private fun save(
        token: String,
        session: RefreshSession,
        ttl: Duration,
    ) {
        val hash = hash(token)
        redis.opsForValue().set(tokenKey(hash), jsonMapper.writeValueAsString(session), ttl)
        val familyKey = familyKey(session.familyId)
        redis.opsForSet().add(familyKey, hash)
        redis.expire(familyKey, ttl)
    }

    private fun newToken(): String {
        val bytes = ByteArray(TOKEN_BYTES).also { random.nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun hash(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun tokenKey(hash: String) = "auth:rt:$hash"

    private fun usedKey(hash: String) = "auth:rt-used:$hash"

    private fun familyKey(familyId: String) = "auth:family:$familyId"

    data class RefreshSession(
        val provider: AuthProvider,
        val id: String,
        val nickname: String?,
        val profileImageUrl: String?,
        val familyId: String,
        val familyExpiresAt: Long,
    ) {
        fun toAuthUser() = AuthUser(provider, id, nickname, profileImageUrl)
    }

    private companion object {
        const val TOKEN_BYTES = 32

        // GETDEL로 꺼내 두 요청이 같은 토큰으로 동시에 rotation하지 못하게 한다 (Redis 6.2+)
        @Suppress("UNCHECKED_CAST")
        val ROTATE_SCRIPT: RedisScript<List<String>> =
            RedisScript.of(
                """
                local v = redis.call('GETDEL', KEYS[1])
                if v then return {'OK', v} end
                local f = redis.call('GET', KEYS[2])
                if f then return {'REUSED', f} end
                return {'NONE'}
                """.trimIndent(),
                List::class.java,
            ) as RedisScript<List<String>>
    }
}
