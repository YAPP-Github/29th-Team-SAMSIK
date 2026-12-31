package com.samsik.domain.auth.service

import com.samsik.TEST_CODE_VERIFIER
import com.samsik.TEST_REDIRECT_URI
import com.samsik.TEST_TOKEN_URI
import com.samsik.global.exception.BusinessException
import com.samsik.testAuthProperties
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KakaoOAuthClientTest {
    private val builder = RestClient.builder()
    private val kakao = MockRestServiceServer.bindTo(builder).build()
    private val restClient = builder.build()
    private val client = KakaoOAuthClient(testAuthProperties(), restClient)

    private fun exchange(target: KakaoOAuthClient = client) =
        target.exchangeCodeForIdToken("code-1", TEST_REDIRECT_URI, TEST_CODE_VERIFIER)

    private fun errorCodeOf(target: KakaoOAuthClient = client) =
        assertFailsWith<BusinessException> { exchange(target) }.errorCode.code

    private fun respond(
        status: HttpStatus,
        body: String,
    ) = kakao
        .expect(requestTo(TEST_TOKEN_URI))
        .andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(body))

    @Test
    fun `인가 코드를 code_verifier, client_secret과 함께 폼으로 보내고 id_token을 돌려준다`() {
        val form =
            LinkedMultiValueMap<String, String>().apply {
                add("grant_type", "authorization_code")
                add("client_id", "test-client-id")
                add("client_secret", "test-client-secret")
                add("redirect_uri", TEST_REDIRECT_URI)
                add("code", "code-1")
                add("code_verifier", TEST_CODE_VERIFIER)
            }
        kakao
            .expect(requestTo(TEST_TOKEN_URI))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(
                withSuccess(
                    """{"access_token":"a","id_token":"id-token-value"}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        assertEquals("id-token-value", exchange())
        kakao.verify()
    }

    @ParameterizedTest(name = "카카오 {0} -> {1}")
    @CsvSource(
        "BAD_REQUEST, AUTH_OAUTH_CODE_INVALID",
        "UNAUTHORIZED, AUTH_OAUTH_CODE_INVALID",
        "INTERNAL_SERVER_ERROR, AUTH_OAUTH_UNAVAILABLE",
        "SERVICE_UNAVAILABLE, AUTH_OAUTH_UNAVAILABLE",
    )
    fun `카카오 오류 응답을 우리 에러 코드로 바꾼다`(
        status: HttpStatus,
        code: String,
    ) {
        respond(status, """{"error":"invalid_grant","error_code":"KOE320"}""")
        assertEquals(code, errorCodeOf())
    }

    @Test
    fun `응답에 id_token이 없으면 AUTH_OAUTH_ID_TOKEN_INVALID다`() {
        respond(HttpStatus.OK, """{"access_token":"a"}""")
        assertEquals("AUTH_OAUTH_ID_TOKEN_INVALID", errorCodeOf())
    }

    @Test
    fun `카카오에 연결할 수 없으면 AUTH_OAUTH_UNAVAILABLE이다`() {
        kakao.expect(requestTo(TEST_TOKEN_URI)).andRespond(withException(IOException("timeout")))
        assertEquals("AUTH_OAUTH_UNAVAILABLE", errorCodeOf())
    }

    @Test
    fun `client-id가 비어 있으면 카카오를 부르지 않고 AUTH_OAUTH_UNAVAILABLE이다`() {
        kakao.expect(ExpectedCount.never(), requestTo(TEST_TOKEN_URI))
        assertEquals(
            "AUTH_OAUTH_UNAVAILABLE",
            errorCodeOf(KakaoOAuthClient(testAuthProperties(clientId = ""), restClient)),
        )
        kakao.verify()
    }
}
