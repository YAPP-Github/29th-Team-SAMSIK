package com.samsik.global.security

import com.samsik.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class SecurityErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    AUTH_TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다."),
    AUTH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "인증 정보가 올바르지 않습니다."),
    AUTH_CSRF_REJECTED(HttpStatus.FORBIDDEN, "허용되지 않은 요청입니다."),
    ;

    override val code: String get() = name
}
