package com.samsik.domain.member.repository

import com.samsik.domain.member.entity.Member
import org.springframework.data.jpa.repository.JpaRepository

interface MemberRepository : JpaRepository<Member, Long> {
    fun existsByMemberLinkId(memberLinkId: String): Boolean
}
