package com.samsik.domain.member.entity

import com.samsik.global.entity.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Version
import java.time.Instant

/** 회원. 약관에 동의하면 생기고, 프로필을 완성하면 질문을 받을 수 있다. */
@Entity
class Member protected constructor() : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    var id: Long? = null
        protected set

    /** 회원이 직접 정하는 공개 ID. 질문 링크 주소에 쓰며 PK나 FK가 아니다 */
    var memberLinkId: String? = null
        protected set

    /** 다른 회원과 겹칠 수 있다. 사람은 [memberLinkId]로 구분한다 */
    var nickname: String? = null
        protected set

    var profileImageUrl: String? = null
        protected set

    var introduction: String? = null
        protected set

    var occupation: String? = null
        protected set

    /** 암호화한 값만 저장한다. 수집과 암호화는 아직 구현하지 않았다 */
    var phoneNumber: String? = null
        protected set

    var profileCompletedAt: Instant? = null
        protected set

    var withdrawnAt: Instant? = null
        protected set

    /** 탈퇴 후 보관 기간이 지나 개인정보를 지운 시각 */
    var anonymizedAt: Instant? = null
        protected set

    /** 탈퇴와 프로필 완성이 겹쳐도 나중 요청이 앞선 변경을 덮어쓰지 않게 한다 */
    @Version
    @Column(nullable = false)
    var version: Long = 0
        protected set

    /** 공개 ID는 한 번 정하면 바꿀 수 없으므로 프로필 완성도 한 번만 허용한다. */
    fun completeProfile(
        memberLinkId: String,
        nickname: String,
        profileImageUrl: String?,
        introduction: String?,
        occupation: String?,
        now: Instant,
    ) {
        check(withdrawnAt == null) { "탈퇴한 회원은 프로필을 만들 수 없습니다." }
        check(profileCompletedAt == null) { "이미 프로필을 만든 회원입니다." }
        this.memberLinkId = memberLinkId
        this.nickname = nickname
        this.profileImageUrl = profileImageUrl
        this.introduction = introduction
        this.occupation = occupation
        profileCompletedAt = now
    }

    /** 개인정보는 보관 기간이 지난 뒤 따로 지운다. */
    fun withdraw(now: Instant) {
        check(withdrawnAt == null) { "이미 탈퇴한 회원입니다." }
        withdrawnAt = now
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Member && id != null && id == other.id)

    override fun hashCode(): Int = Member::class.java.hashCode()

    companion object {
        fun signUp() = Member()
    }
}
