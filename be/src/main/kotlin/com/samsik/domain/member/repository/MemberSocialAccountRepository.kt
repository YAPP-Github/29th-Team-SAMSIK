package com.samsik.domain.member.repository

import com.samsik.domain.member.entity.MemberSocialAccount
import com.samsik.global.security.AuthProvider
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface MemberSocialAccountRepository : JpaRepository<MemberSocialAccount, Long> {
    /** 로그인할 때 회원까지 한 번에 가져온다. */
    @EntityGraph(attributePaths = ["member"])
    fun findByProviderAndProviderUserId(
        provider: AuthProvider,
        providerUserId: String,
    ): MemberSocialAccount?
}
