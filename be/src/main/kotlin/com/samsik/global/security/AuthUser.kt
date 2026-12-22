package com.samsik.global.security

/**
 * 인증된 요청의 principal.
 * 1단계는 회원 DB가 없어 공급자와 공급자의 회원번호로 식별한다. 회원 DB가 생기면 id를 내부 회원 id로 바꾼다.
 */
data class AuthUser(
    val provider: AuthProvider,
    val id: String,
    val nickname: String?,
    val profileImageUrl: String?,
)
