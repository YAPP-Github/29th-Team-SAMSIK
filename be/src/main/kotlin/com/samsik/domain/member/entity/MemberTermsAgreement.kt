package com.samsik.domain.member.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import java.time.Instant

/** 약관 동의 이력. 약관이 바뀌면 새 버전으로 한 줄을 더 쌓는다. */
@Entity
class MemberTermsAgreement protected constructor(
    member: Member,
    termsType: TermsType,
    termsVersion: String,
    agreedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_terms_agreement_id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    var member: Member = member
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var termsType: TermsType = termsType
        protected set

    @Column(nullable = false)
    var termsVersion: String = termsVersion
        protected set

    @Column(nullable = false, updatable = false)
    var agreedAt: Instant = agreedAt
        protected set

    override fun equals(other: Any?): Boolean =
        this === other || (other is MemberTermsAgreement && id != null && id == other.id)

    override fun hashCode(): Int = MemberTermsAgreement::class.java.hashCode()

    companion object {
        fun agree(
            member: Member,
            termsType: TermsType,
            termsVersion: String,
            now: Instant,
        ) = MemberTermsAgreement(member, termsType, termsVersion, now)
    }
}
