package com.samsik.domain.member.entity

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import kotlin.test.assertEquals

class MemberTest {
    private val now = Instant.parse("2027-01-04T00:00:00Z")

    @Test
    fun `한 번 정한 공개 ID는 프로필을 다시 만들어 바꿀 수 없다`() {
        val member = Member.signUp().apply { completeProfile("strong_minsoo") }

        assertThrows<IllegalStateException> { member.completeProfile("other_id") }

        assertEquals("strong_minsoo", member.memberLinkId)
    }

    @Test
    fun `탈퇴한 회원은 프로필을 만들 수 없다`() {
        val member = Member.signUp().apply { withdraw(now) }

        assertThrows<IllegalStateException> { member.completeProfile("strong_minsoo") }
    }

    @Test
    fun `다시 탈퇴해도 처음 탈퇴한 시각이 유지된다`() {
        val member = Member.signUp().apply { withdraw(now) }

        assertThrows<IllegalStateException> { member.withdraw(now.plusSeconds(60)) }

        assertEquals(now, member.withdrawnAt)
    }

    private fun Member.completeProfile(memberLinkId: String) =
        completeProfile(memberLinkId, "너겟", null, null, null, now)
}
