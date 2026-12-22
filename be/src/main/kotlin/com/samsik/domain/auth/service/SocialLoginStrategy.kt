package com.samsik.domain.auth.service

import com.samsik.domain.auth.dto.SocialLoginRequest
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser

/** 공급자별 로그인 방식. 공급자를 추가할 때 구현 빈을 하나 더 만들면 AuthService가 provider로 골라 쓴다. */
interface SocialLoginStrategy {
    val provider: AuthProvider

    /** 공급자에게 사용자를 확인받는다. 확인하지 못하면 BusinessException(AUTH_OAUTH_*)을 던진다. */
    fun authenticate(request: SocialLoginRequest): AuthUser
}
