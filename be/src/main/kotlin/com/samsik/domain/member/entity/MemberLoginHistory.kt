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

/** 로그인 성공 이력. 토큰 재발급은 쌓지 않는다. */
@Entity
class MemberLoginHistory protected constructor(
    member: Member,
    provider: AuthProvider,
    ipAddress: String?,
    userAgent: String?,
    loggedInAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_login_history_id")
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

    var ipAddress: String? = ipAddress
        protected set

    /** 클라이언트가 보내는 값이라 길이를 믿을 수 없다. 길어도 로그인이 실패하지 않게 잘라서 저장한다 */
    var userAgent: String? = userAgent?.take(USER_AGENT_MAX_LENGTH)
        protected set

    @Column(nullable = false, updatable = false)
    var loggedInAt: Instant = loggedInAt
        protected set

    override fun equals(other: Any?): Boolean =
        this === other || (other is MemberLoginHistory && id != null && id == other.id)

    override fun hashCode(): Int = MemberLoginHistory::class.java.hashCode()

    companion object {
        private const val USER_AGENT_MAX_LENGTH = 512

        fun record(
            member: Member,
            provider: AuthProvider,
            ipAddress: String?,
            userAgent: String?,
            now: Instant,
        ) = MemberLoginHistory(member, provider, ipAddress, userAgent, now)
    }
}
