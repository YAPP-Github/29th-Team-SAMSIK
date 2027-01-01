package com.samsik.domain.member.repository

import com.samsik.IntegrationTest
import com.samsik.domain.member.entity.Member
import com.samsik.domain.member.entity.MemberLoginHistory
import com.samsik.domain.member.entity.MemberSocialAccount
import com.samsik.domain.member.entity.MemberTermsAgreement
import com.samsik.domain.member.entity.TermsType
import com.samsik.global.security.AuthProvider
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@IntegrationTest
@Transactional
class MemberRepositoryTest(
    @Autowired private val memberRepository: MemberRepository,
    @Autowired private val socialAccountRepository: MemberSocialAccountRepository,
    @Autowired private val termsAgreementRepository: MemberTermsAgreementRepository,
    @Autowired private val loginHistoryRepository: MemberLoginHistoryRepository,
    @Autowired private val entityManager: EntityManager,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private val now = Instant.parse("2027-01-04T00:00:00Z")

    @Test
    fun `카카오 회원번호로 가입한 회원을 찾는다`() {
        val kakaoId = unique()
        val member = signUp(kakaoId)
        entityManager.clear()

        val found =
            socialAccountRepository.findByProviderAndProviderUserId(AuthProvider.KAKAO, kakaoId)

        assertEquals(member.id, assertNotNull(found).member.id)
        assertNull(
            socialAccountRepository.findByProviderAndProviderUserId(AuthProvider.KAKAO, unique()),
        )
    }

    @Test
    fun `카카오 계정 하나로 회원을 두 번 만들 수 없다`() {
        val kakaoId = unique()
        signUp(kakaoId)

        assertViolates("uq_member_social_account_provider_user") { signUp(kakaoId) }
    }

    @Test
    fun `닉네임은 겹쳐도 되고 공개 ID는 겹칠 수 없다`() {
        val publicId = unique()
        signUp().completeProfile(publicId)
        signUp().completeProfile(unique())
        memberRepository.flush()
        assertTrue(memberRepository.existsByPublicId(publicId))
        assertFalse(memberRepository.existsByPublicId(unique()))

        signUp().completeProfile(publicId)

        assertViolates("uq_member_public_id") { memberRepository.flush() }
    }

    @ParameterizedTest
    @ValueSource(strings = ["a_1z", "abcdefghij_123456789"])
    fun `공개 ID는 4자와 20자도 저장된다`(publicId: String) {
        signUp().completeProfile(publicId)

        memberRepository.flush()
    }

    @ParameterizedTest
    @CsvSource("Strong", "strong-minsoo", "너겟너겟", "strong minsoo", "abc", "abcdefghij_1234567890")
    fun `형식이나 길이가 맞지 않는 공개 ID는 DB가 막는다`(publicId: String) {
        signUp().completeProfile(publicId)

        assertViolates("ck_member_public_id_format") { memberRepository.flush() }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "ck_member_anonymized | withdrawn_at = now(), anonymized_at = now()",
            "ck_member_profile_required | nickname = NULL",
            "ck_member_nickname_not_blank | nickname = repeat(chr(32), 2)",
        ],
    )
    fun `개인정보가 남은 익명화와 빈 프로필은 DB가 막는다`(
        constraint: String,
        change: String,
    ) {
        val member = signUp().apply { completeProfile(unique()) }
        memberRepository.flush()

        assertViolates(constraint) {
            jdbcTemplate.update("UPDATE member SET $change WHERE member_id = ?", member.id)
        }
    }

    @Test
    fun `같은 약관의 새 버전에는 다시 동의할 수 있고 같은 버전은 한 번만 저장된다`() {
        val member = signUp()
        agree(member, "1.0")
        agree(member, "2.0")

        assertViolates("uq_member_terms_agreement") { agree(member, "1.0") }
    }

    @Test
    fun `User-Agent가 길어도 로그인 이력이 저장된다`() {
        val history =
            loginHistoryRepository.saveAndFlush(
                MemberLoginHistory.record(
                    signUp(),
                    AuthProvider.KAKAO,
                    "::1",
                    "a".repeat(2000),
                    now,
                ),
            )

        assertEquals(512, history.userAgent?.length)
    }

    @Test
    fun `회원을 수정하면 수정 시각만 바뀐다`() {
        val member = signUp()
        memberRepository.flush()
        val createdAt = member.createdAt
        val updatedAt = member.updatedAt

        member.completeProfile(unique())
        memberRepository.flush()

        assertEquals(createdAt, member.createdAt)
        assertTrue(member.updatedAt > updatedAt)
    }

    @Test
    fun `프로필을 만드는 사이에 탈퇴하면 탈퇴를 덮어쓰지 않는다`() {
        val stale = signUp()
        memberRepository.flush()
        entityManager.clear()
        memberRepository.findById(assertNotNull(stale.id)).get().withdraw(now)
        memberRepository.flush()
        entityManager.clear()

        stale.completeProfile(unique())

        assertThrows<OptimisticLockingFailureException> { memberRepository.saveAndFlush(stale) }
    }

    private fun signUp(kakaoId: String = unique()): Member {
        val member = memberRepository.save(Member.signUp())
        socialAccountRepository.save(
            MemberSocialAccount.link(member, AuthProvider.KAKAO, kakaoId, now),
        )
        return member
    }

    private fun agree(
        member: Member,
        version: String,
    ) = termsAgreementRepository.save(
        MemberTermsAgreement.agree(member, TermsType.SERVICE, version, now),
    )

    private fun Member.completeProfile(publicId: String) =
        completeProfile(publicId, "너겟", null, null, null, now)

    private fun assertViolates(
        constraint: String,
        block: () -> Unit,
    ) {
        val exception = assertThrows<DataIntegrityViolationException> { block() }
        assertContains(exception.mostSpecificCause.message.orEmpty(), constraint)
    }

    private fun unique() =
        UUID
            .randomUUID()
            .toString()
            .replace("-", "")
            .take(20)
}
