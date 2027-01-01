package com.samsik.domain.member.entity

import com.samsik.global.security.AuthProvider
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

/** 회원과 연결된 소셜 계정. 공급자 계정 하나는 회원 하나에만 연결된다. */
@Entity
class MemberSocialAccount protected constructor(
    member: Member,
    provider: AuthProvider,
    providerUserId: String,
    createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_social_account_id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    var member: Member = member
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var provider: AuthProvider = provider
        protected set

    /** 공급자의 회원번호 */
    @Column(nullable = false)
    var providerUserId: String = providerUserId
        protected set

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = createdAt
        protected set

    override fun equals(other: Any?): Boolean =
        this === other || (other is MemberSocialAccount && id != null && id == other.id)

    override fun hashCode(): Int = MemberSocialAccount::class.java.hashCode()

    companion object {
        fun link(
            member: Member,
            provider: AuthProvider,
            providerUserId: String,
            now: Instant,
        ) = MemberSocialAccount(member, provider, providerUserId, now)
    }
}
