package com.samsik.domain.auth

import com.samsik.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class AuthErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    AUTH_REDIRECT_URI_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "허용되지 않은 로그인 경로입니다."),
    AUTH_OAUTH_CODE_INVALID(HttpStatus.UNAUTHORIZED, "소셜 로그인을 다시 시도해 주세요."),
    AUTH_OAUTH_ID_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "소셜 로그인을 다시 시도해 주세요."),
    AUTH_OAUTH_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "소셜 로그인을 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    AUTH_REFRESH_INVALID(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    AUTH_REFRESH_REUSED(HttpStatus.UNAUTHORIZED, "보안을 위해 로그아웃되었습니다. 다시 로그인해 주세요."),
    ;

    override val code: String get() = name
}
