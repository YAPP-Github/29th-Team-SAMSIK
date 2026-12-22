package com.samsik.domain.auth.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class SocialLoginRequest(
    @field:NotBlank
    val code: String,
    @field:NotBlank
    val redirectUri: String,
    @field:NotBlank
    val nonce: String,
    /** PKCE code_verifier (RFC 7636): 인가 요청의 code_challenge(S256)를 만든 원본 값 */
    @field:NotBlank
    @field:Pattern(regexp = CODE_VERIFIER_PATTERN, message = "code_verifier 형식이 올바르지 않습니다.")
    val codeVerifier: String,
) {
    companion object {
        const val CODE_VERIFIER_PATTERN = "^[A-Za-z0-9\\-._~]{43,128}$"
    }
}
