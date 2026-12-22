package com.samsik.domain.auth.dto

import jakarta.validation.Validation
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialLoginRequestTest {
    private val validator = Validation.buildDefaultValidatorFactory().validator

    private fun request(codeVerifier: String) =
        SocialLoginRequest(
            code = "code",
            redirectUri = "https://example.com/cb",
            nonce = "nonce",
            codeVerifier = codeVerifier,
        )

    private fun verifierViolations(codeVerifier: String) =
        validator.validate(request(codeVerifier)).filter {
            it.propertyPath.toString() ==
                "codeVerifier"
        }

    @Test
    fun `RFC 7636 형식의 code_verifier는 통과한다`() {
        // 32바이트 난수를 base64url(패딩 없음)로 인코딩한 43자 값
        assertTrue(verifierViolations("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk").isEmpty())
        assertTrue(verifierViolations("a.b_c~d-" + "x".repeat(120)).isEmpty())
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "short",
            "has space dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1g",
            "dBjftJeZ4CVP+mB92K27uhbUJU1p1r/wW1gFWFOEjXk=",
        ],
    )
    fun `형식에 맞지 않는 code_verifier는 거절한다`(codeVerifier: String) {
        assertTrue(verifierViolations(codeVerifier).isNotEmpty())
    }

    @Test
    fun `128자를 넘는 code_verifier는 거절한다`() {
        assertEquals(1, verifierViolations("a".repeat(129)).size)
    }
}
