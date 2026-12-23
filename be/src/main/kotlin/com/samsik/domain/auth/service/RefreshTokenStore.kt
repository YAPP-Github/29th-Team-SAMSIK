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
 * Refresh 토큰을 Redis에 저장한다. 원문은 저장하지 않고 SHA-256 해시만 쓴다.
 *
 * - auth:rt:{hash}          유효한 토큰, 값은 RefreshSession JSON, TTL = family 남은 시간
 * - auth:rt-used:{hash}     이미 쓴 토큰 표시(재사용 탐지), 값은 familyId
 * - auth:rt-grace:{hash}    이 토큰을 바꿔 준 새 토큰의 해시, 30초만 보관(응답이 끊긴 재요청을 한 번 허용)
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

    /**
     * 재발급: 쓴 토큰을 원자적으로 꺼내고 같은 family로 새 토큰을 발급한다.
     * 응답이 끊겨 새 토큰을 받지 못한 클라이언트를 위해, 유예 시간 안에 같은 토큰이 다시 오고
     * 먼저 준 새 토큰이 아직 쓰이지 않았으면 한 번만 다시 발급한다.
     * 이때 먼저 준 토큰은 쓴 것으로 표시해, 유효한 토큰을 하나로 유지하고 누군가 쓰면 재사용으로 탐지한다.
     */
    fun rotate(token: String): RotateResult {
        val hash = hash(token)
        val newToken = newToken()
        val result =
            redis.execute(
                ROTATE_SCRIPT,
                listOf(tokenKey(hash), usedKey(hash), graceKey(hash)),
                hash(newToken),
                clock.instant().epochSecond.toString(),
                GRACE.seconds.toString(),
                tokenKey(""),
                usedKey(""),
                familyKey(""),
            )
        return when (result.firstOrNull()) {
            "OK" -> {
                val session = jsonMapper.readValue<RefreshSession>(result[1])
                val remaining =
                    Duration.between(
                        clock.instant(),
                        Instant.ofEpochSecond(session.familyExpiresAt),
                    )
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

    private fun graceKey(hash: String) = "auth:rt-grace:$hash"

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

        /** 응답을 받지 못한 재요청을 재사용으로 보지 않는 시간 */
        val GRACE: Duration = Duration.ofSeconds(30)

        // 확인과 교체를 한 번에 처리해, 동시에 온 요청이 중간 상태를 보지 못하게 한다
        @Suppress("UNCHECKED_CAST")
        val ROTATE_SCRIPT: RedisScript<List<String>> =
            RedisScript.of(
                """
                local newHash, now, grace, tokenPrefix, usedPrefix, familyPrefix = unpack(ARGV)
                local v = redis.call('GETDEL', KEYS[1])
                local discarded = nil
                if not v then
                  local familyId = redis.call('GET', KEYS[2])
                  if not familyId then return {'NONE'} end
                  discarded = redis.call('GETDEL', KEYS[3])
                  v = discarded and redis.call('GETDEL', tokenPrefix .. discarded)
                  if not v then return {'REUSED', familyId} end
                end
                local session = cjson.decode(v)
                local ttl = session.familyExpiresAt - tonumber(now)
                if ttl <= 0 then return {'NONE'} end
                if discarded then
                  redis.call('SET', usedPrefix .. discarded, session.familyId, 'EX', ttl)
                else
                  redis.call('SET', KEYS[2], session.familyId, 'EX', ttl)
                  redis.call('SET', KEYS[3], newHash, 'EX', math.min(tonumber(grace), ttl))
                end
                redis.call('SET', tokenPrefix .. newHash, v, 'EX', ttl)
                redis.call('SADD', familyPrefix .. session.familyId, newHash)
                redis.call('EXPIRE', familyPrefix .. session.familyId, ttl)
                return {'OK', v}
                """.trimIndent(),
                List::class.java,
            ) as RedisScript<List<String>>
    }
}
