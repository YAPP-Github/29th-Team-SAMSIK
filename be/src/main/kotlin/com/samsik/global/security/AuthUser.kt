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
    /**
     * 공급자가 준 이메일. 로그인 직후(id_token 검증 결과)에만 값이 있고, 동의하지 않았으면 null이다.
     * 개인정보라 Access JWT, Redis, 응답에 넣지 않으므로 `@AuthenticationPrincipal`로 받으면 항상 null이다.
     */
    val email: String? = null,
)
