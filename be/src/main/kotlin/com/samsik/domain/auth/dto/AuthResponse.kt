package com.samsik.domain.auth.dto

import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser

/** 로그인과 refresh 응답. 새로고침 후에도 refresh 응답으로 사용자 정보를 복원한다. */
data class AuthResponse(
    val accessToken: String,
    /** Access Token 남은 시간(초) */
    val expiresIn: Long,
    val member: AuthMemberResponse,
)

data class AuthMemberResponse(
    /** 1단계는 공급자의 회원번호. 회원 DB가 생기면 내부 회원 id로 바뀐다 */
    val id: String,
    val provider: AuthProvider,
    val nickname: String?,
    val profileImageUrl: String?,
) {
    companion object {
        fun from(user: AuthUser) =
            AuthMemberResponse(user.id, user.provider, user.nickname, user.profileImageUrl)
    }
}
