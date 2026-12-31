package com.samsik.domain.auth.service

import com.samsik.IntegrationTest
import com.samsik.domain.auth.service.RefreshTokenStore.RotateResult
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.redis.core.StringRedisTemplate
import java.security.MessageDigest
import java.time.Duration
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@IntegrationTest
class RefreshTokenStoreTest(
    @Autowired private val store: RefreshTokenStore,
    @Autowired private val redis: StringRedisTemplate,
) {
    private fun newUser() = AuthUser(AuthProvider.KAKAO, "user-${UUID.randomUUID()}", "테스터", null)

    private fun sha256(token: String) =
        Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(token.toByteArray()),
        )

    private fun graceKey(token: String) = "auth:rt-grace:${sha256(token)}"

    private fun isValid(token: String) = redis.hasKey("auth:rt:${sha256(token)}")

    /** 유예 시간이 지난 상태로 만든다 */
    private fun endGrace(token: String) = assertTrue(redis.delete(graceKey(token)))

    @Test
    fun `rotate는 같은 사용자로 새 토큰을 주고, 새 토큰으로 다시 rotate할 수 있다`() {
        val user = newUser()
        val issued = store.issue(user)

        val rotated = assertIs<RotateResult.Rotated>(store.rotate(issued.token))
        assertEquals(user, rotated.user)
        assertNotEquals(issued.token, rotated.token)
        assertIs<RotateResult.Rotated>(store.rotate(rotated.token))
    }

    @Test
    fun `이미 쓴 토큰이 다시 오면 Reused이고 같은 family의 최신 토큰도 폐기된다`() {
        val issued = store.issue(newUser())
        val rotated = assertIs<RotateResult.Rotated>(store.rotate(issued.token))
        endGrace(issued.token)

        assertEquals(RotateResult.Reused, store.rotate(issued.token))
        assertEquals(RotateResult.NotFound, store.rotate(rotated.token))
    }

    @Test
    fun `유예 시간 안에 같은 토큰이 다시 오면 새 토큰을 한 번 더 주고 먼저 준 토큰은 폐기한다`() {
        val user = newUser()
        val issued = store.issue(user)
        val first = assertIs<RotateResult.Rotated>(store.rotate(issued.token))

        val retry = assertIs<RotateResult.Rotated>(store.rotate(issued.token))

        assertNotEquals(first.token, retry.token)
        assertEquals(user, retry.user)
        assertFalse(isValid(first.token))
        assertIs<RotateResult.Rotated>(store.rotate(retry.token))
    }

    @Test
    fun `유예 시간 안이라도 새 토큰이 이미 쓰였으면 Reused이고 최신 토큰도 폐기된다`() {
        val issued = store.issue(newUser())
        val second = assertIs<RotateResult.Rotated>(store.rotate(issued.token))
        val third = assertIs<RotateResult.Rotated>(store.rotate(second.token))

        assertEquals(RotateResult.Reused, store.rotate(issued.token))
        assertEquals(RotateResult.NotFound, store.rotate(third.token))
    }

    @Test
    fun `유예 정보는 새 토큰의 해시만 30초 동안 보관한다`() {
        val issued = store.issue(newUser())
        val rotated = assertIs<RotateResult.Rotated>(store.rotate(issued.token))

        assertEquals(sha256(rotated.token), redis.opsForValue().get(graceKey(issued.token)))
        assertTrue(redis.getExpire(graceKey(issued.token)) in 1..30)
    }

    @Test
    fun `유예로 폐기한 토큰이 쓰이면 Reused이고 유예로 준 토큰도 폐기된다`() {
        val issued = store.issue(newUser())
        val first = assertIs<RotateResult.Rotated>(store.rotate(issued.token))
        val retry = assertIs<RotateResult.Rotated>(store.rotate(issued.token))

        assertEquals(RotateResult.Reused, store.rotate(first.token))
        assertEquals(RotateResult.NotFound, store.rotate(retry.token))
    }

    @Test
    fun `유예 재요청은 한 번만 받고, 또 오면 Reused이고 유예로 준 토큰도 폐기된다`() {
        val issued = store.issue(newUser())
        store.rotate(issued.token)
        val retry = assertIs<RotateResult.Rotated>(store.rotate(issued.token))

        assertEquals(RotateResult.Reused, store.rotate(issued.token))
        assertEquals(RotateResult.NotFound, store.rotate(retry.token))
    }

    @Test
    fun `재사용 탐지는 다른 로그인(family)의 토큰을 건드리지 않는다`() {
        val user = newUser()
        val first = store.issue(user)
        val second = store.issue(user)
        store.rotate(first.token)
        endGrace(first.token)

        assertEquals(RotateResult.Reused, store.rotate(first.token))
        assertIs<RotateResult.Rotated>(store.rotate(second.token))
    }

    @Test
    fun `모르는 토큰은 NotFound다`() {
        assertEquals(RotateResult.NotFound, store.rotate("unknown-${UUID.randomUUID()}"))
    }

    @Test
    fun `revoke하면 그 토큰은 더 쓸 수 없다`() {
        val issued = store.issue(newUser())
        store.revoke(issued.token)
        assertEquals(RotateResult.NotFound, store.rotate(issued.token))
    }

    @Test
    fun `같은 토큰으로 동시에 두 번 rotate해도 유효한 토큰은 하나만 남는다`() {
        val issued = store.issue(newUser())
        val pool = Executors.newFixedThreadPool(2)
        val results =
            try {
                pool.invokeAll(List(2) { Callable { store.rotate(issued.token) } }).map { it.get() }
            } finally {
                pool.shutdown()
            }
        val tokens = results.map { assertIs<RotateResult.Rotated>(it).token }
        assertEquals(1, tokens.count(::isValid))
    }

    @Test
    fun `Redis에는 원문이 아니라 해시를 키로 두고 14일 안의 TTL을 건다`() {
        val issued = store.issue(newUser())
        val key = "auth:rt:${sha256(issued.token)}"

        assertTrue(redis.hasKey(key), key)
        assertFalse(redis.hasKey("auth:rt:${issued.token}"))
        assertEquals(Duration.ofDays(14), issued.maxAge)
        val ttl = redis.getExpire(key)
        assertTrue(
            ttl in (Duration.ofDays(14).seconds - 60)..Duration.ofDays(14).seconds,
            "ttl=$ttl",
        )
    }
}
