package com.samsik.domain.auth.controller

import com.samsik.IntegrationTest
import com.samsik.MutableClock
import com.samsik.TEST_CLIENT_ID
import com.samsik.TEST_CODE_VERIFIER
import com.samsik.TEST_ISSUER
import com.samsik.TEST_REDIRECT_URI
import com.samsik.TEST_TOKEN_URI
import com.samsik.TestIdTokens
import com.samsik.assertNoLeak
import com.samsik.assertProblem
import com.samsik.domain.auth.dto.AuthDto
import com.samsik.domain.auth.service.AuthServiceImpl
import com.samsik.domain.auth.service.KakaoLoginStrategy
import com.samsik.domain.auth.service.KakaoOAuthClient
import com.samsik.domain.auth.service.OidcIdTokenVerifier
import com.samsik.domain.auth.service.RefreshTokenStore
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import com.samsik.global.security.AuthUser
import com.samsik.global.security.JwtProvider
import com.samsik.testAuthProperties
import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ORIGIN = "https://app.example.com"
private const val COOKIE = "refresh_token"

@IntegrationTest
class AuthApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jsonMapper: JsonMapper,
    @Autowired private val store: RefreshTokenStore,
    @Autowired private val cookie: RefreshTokenCookie,
    @Autowired private val jwtProvider: JwtProvider,
) {
    private fun newUser() =
        AuthUser(
            AuthProvider.KAKAO,
            "user-${UUID.randomUUID()}",
            "테스터",
            "https://img.example.com/p.jpg",
        )

    private fun authPost(
        path: String,
        refreshToken: String? = null,
        body: String? = null,
    ) = mockMvc
        .post(path) {
            header(HttpHeaders.ORIGIN, ORIGIN)
            header("X-Requested-With", "nugett")
            refreshToken?.let { cookie(Cookie(COOKIE, it)) }
            body?.let {
                contentType = MediaType.APPLICATION_JSON
                content = it
            }
        }.andReturn()
        .response

    private fun setCookie(response: MockHttpServletResponse): String =
        assertNotNull(response.getHeader(HttpHeaders.SET_COOKIE), "Set-Cookie 없음")

    private fun cookieValue(response: MockHttpServletResponse) =
        setCookie(response).substringAfter("$COOKIE=").substringBefore(";")

    private fun assertCleared(response: MockHttpServletResponse) {
        val header = setCookie(response)
        assertTrue(header.startsWith("$COOKIE=;"), header)
        assertTrue("Max-Age=0" in header, header)
    }

    // refresh

    @Test
    fun `refresh는 새 Access와 member를 주고 쿠키를 새 토큰으로 바꾼다`() {
        val user = newUser()
        val issued = store.issue(user)

        val response = authPost("/auth/refresh", issued.token)

        assertEquals(200, response.status, response.contentAsString)
        val json = jsonMapper.readTree(response.contentAsString)
        assertEquals(1800, json.path("expiresIn").asInt())
        assertEquals(user, jwtProvider.parseAccess(json.path("accessToken").asString()))
        val member = json.path("member")
        assertEquals(user.id, member.path("id").asString())
        assertEquals("KAKAO", member.path("provider").asString())
        assertEquals("테스터", member.path("nickname").asString())
        assertEquals("https://img.example.com/p.jpg", member.path("profileImageUrl").asString())

        val header = setCookie(response)
        listOf("Path=/auth", "HttpOnly", "Secure", "SameSite=Lax").forEach {
            assertTrue(it in header, header)
        }
        assertNotEquals(issued.token, cookieValue(response))
        assertNoLeak(response.contentAsString, issued.token, cookieValue(response))
    }

    @Test
    fun `이미 쓴 Refresh로 다시 요청하면 401 AUTH_REFRESH_REUSED이고 쿠키를 지우며 새 토큰도 폐기된다`() {
        val issued = store.issue(newUser())
        val first = authPost("/auth/refresh", issued.token)
        val latest = authPost("/auth/refresh", cookieValue(first))

        val reused = authPost("/auth/refresh", issued.token)

        assertProblem(
            reused,
            HttpStatus.UNAUTHORIZED,
            "AUTH_REFRESH_REUSED",
            "보안을 위해 로그아웃되었습니다. 다시 로그인해 주세요.",
            "/auth/refresh",
        )
        assertCleared(reused)
        assertEquals(401, authPost("/auth/refresh", cookieValue(latest)).status)
    }

    @Test
    fun `응답을 받지 못해 같은 Refresh로 다시 요청하면 쓸 수 있는 새 쿠키를 준다`() {
        val issued = store.issue(newUser())
        authPost("/auth/refresh", issued.token)

        val retry = authPost("/auth/refresh", issued.token)

        assertEquals(200, retry.status, retry.contentAsString)
        assertEquals(200, authPost("/auth/refresh", cookieValue(retry)).status)
    }

    @Test
    fun `쿠키 없이 refresh하면 401 AUTH_REFRESH_INVALID다`() {
        val response = authPost("/auth/refresh")
        assertProblem(
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTH_REFRESH_INVALID",
            "다시 로그인해 주세요.",
            "/auth/refresh",
        )
    }

    @Test
    fun `모르는 Refresh면 401 AUTH_REFRESH_INVALID이고 쿠키를 지운다`() {
        val response = authPost("/auth/refresh", "unknown-${UUID.randomUUID()}")
        assertProblem(
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTH_REFRESH_INVALID",
            "다시 로그인해 주세요.",
            "/auth/refresh",
        )
        assertCleared(response)
    }

    // logout

    @Test
    fun `logout은 204로 쿠키를 지우고 이후 그 Refresh는 쓸 수 없다`() {
        val issued = store.issue(newUser())

        val response = authPost("/auth/logout", issued.token)

        assertEquals(204, response.status)
        assertCleared(response)
        assertEquals(401, authPost("/auth/refresh", issued.token).status)
    }

    @Test
    fun `쿠키 없이 logout해도 204다`() {
        val response = authPost("/auth/logout")
        assertEquals(204, response.status)
        assertCleared(response)
    }

    // login

    @Test
    fun `허용하지 않은 redirectUri면 400 AUTH_REDIRECT_URI_NOT_ALLOWED다`() {
        val body =
            """{"code":"c","redirectUri":"https://evil.example.com/cb","nonce":"n","codeVerifier":"$TEST_CODE_VERIFIER"}"""
        assertProblem(
            authPost("/auth/kakao/login", body = body),
            HttpStatus.BAD_REQUEST,
            "AUTH_REDIRECT_URI_NOT_ALLOWED",
            "허용되지 않은 로그인 경로입니다.",
            "/auth/kakao/login",
        )
    }

    @Test
    fun `카카오 로그인은 id_token의 사용자로 Access, member, Refresh 쿠키를 발급하고 그 쿠키로 refresh할 수 있다`() {
        val response = MockHttpServletResponse()

        val body =
            kakaoLogin(TestIdTokens.create(subject = "kakao-777", nonce = "nonce-abc"))
                .loginWithKakao(
                    AuthDto.SocialLoginRequest(
                        "code-1",
                        TEST_REDIRECT_URI,
                        "nonce-abc",
                        TEST_CODE_VERIFIER,
                    ),
                    response,
                )

        assertEquals("kakao-777", body.member.id)
        assertEquals(AuthProvider.KAKAO, body.member.provider)
        assertEquals("테스터", body.member.nickname)
        assertEquals("kakao-777", jwtProvider.parseAccess(body.accessToken).id)
        assertEquals(200, authPost("/auth/refresh", cookieValue(response)).status)
    }

    @Test
    fun `카카오 로그인에서 nonce가 다르면 Refresh를 발급하지 않는다`() {
        val response = MockHttpServletResponse()

        val code =
            assertFailsWith<BusinessException> {
                kakaoLogin(TestIdTokens.create(nonce = "nonce-abc"))
                    .loginWithKakao(
                        AuthDto.SocialLoginRequest(
                            "code-1",
                            TEST_REDIRECT_URI,
                            "other",
                            TEST_CODE_VERIFIER,
                        ),
                        response,
                    )
            }.errorCode.code

        assertEquals("AUTH_OAUTH_ID_TOKEN_INVALID", code)
        assertNull(response.getHeader(HttpHeaders.SET_COOKIE))
    }

    // CSRF

    private fun postWithoutGuard(
        path: String,
        origin: String?,
        marker: String?,
        refreshToken: String,
    ) = mockMvc
        .post(path) {
            origin?.let { header(HttpHeaders.ORIGIN, it) }
            marker?.let { header("X-Requested-With", it) }
            cookie(Cookie(COOKIE, refreshToken))
        }.andReturn()
        .response

    @ParameterizedTest(name = "{0} origin={1} header={2}")
    @CsvSource(
        "/auth/refresh,,nugett",
        "/auth/refresh,https://app.example.com,",
        "/auth/refresh,https://app.example.com,other",
        "/auth/logout,,nugett",
        "/auth/kakao/login,https://app.example.com,",
        nullValues = [""],
    )
    fun `Origin이 없거나 X-Requested-With가 맞지 않으면 403 AUTH_CSRF_REJECTED이고 토큰을 건드리지 않는다`(
        path: String,
        origin: String?,
        marker: String?,
    ) {
        val issued = store.issue(newUser())
        val response = postWithoutGuard(path, origin, marker, issued.token)
        assertProblem(response, HttpStatus.FORBIDDEN, "AUTH_CSRF_REJECTED", "허용되지 않은 요청입니다.", path)
        assertNull(response.getHeader(HttpHeaders.SET_COOKIE))
        assertEquals(200, authPost("/auth/refresh", issued.token).status, "거절된 요청이 토큰을 소모하면 안 된다")
    }

    @ParameterizedTest(name = "{0}://{1}:{2} origin={3}")
    @CsvSource(
        "http,localhost,80,http://localhost",
        "https,api.example.com,443,https://api.example.com",
        "http,localhost,8080,http://localhost:8080",
    )
    fun `같은 출처의 요청은 X-Requested-With 헤더 없이 통과한다`(
        scheme: String,
        host: String,
        port: Int,
        origin: String,
    ) {
        val issued = store.issue(newUser())
        val response =
            mockMvc
                .post("/auth/refresh") {
                    header(HttpHeaders.ORIGIN, origin)
                    cookie(Cookie(COOKIE, issued.token))
                    with { request ->
                        val servletRequest = request as MockHttpServletRequest
                        servletRequest.scheme = scheme
                        servletRequest.serverName = host
                        servletRequest.serverPort = port
                        request
                    }
                }.andReturn()
                .response
        assertEquals(200, response.status, response.contentAsString)
        assertTrue(setCookie(response).startsWith("$COOKIE="))
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource("/auth/refresh", "/auth/logout")
    fun `허용 외 Origin은 403으로 막히고 토큰을 건드리지 않는다`(path: String) {
        val issued = store.issue(newUser())
        val response = postWithoutGuard(path, "https://evil.example.com", "nugett", issued.token)
        assertEquals(403, response.status)
        assertEquals(200, authPost("/auth/refresh", issued.token).status, "거절된 요청이 토큰을 소모하면 안 된다")
    }

    // Access 필터

    @Test
    fun `유효한 Access면 보호 경로에 접근한다`() {
        val token = jwtProvider.issueAccess(newUser())
        mockMvc
            .get("/secured/member") { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }
            .andExpect { status { isOk() } }
    }

    @Test
    fun `만료된 Access는 401 AUTH_TOKEN_EXPIRED다`() {
        val past = MutableClock(Instant.now().minusSeconds(3600))
        val expired = JwtProvider(testAuthProperties(), past).issueAccess(newUser())
        val response =
            mockMvc
                .get("/secured/member") {
                    header(HttpHeaders.AUTHORIZATION, "Bearer $expired")
                }.andReturn()
                .response
        assertProblem(
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTH_TOKEN_EXPIRED",
            "로그인이 만료되었습니다.",
            "/secured/member",
        )
    }

    @Test
    fun `잘못된 Access는 401 AUTH_TOKEN_INVALID다`() {
        val response =
            mockMvc
                .get("/secured/member") {
                    header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
                }.andReturn()
                .response
        assertProblem(
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTH_TOKEN_INVALID",
            "인증 정보가 올바르지 않습니다.",
            "/secured/member",
        )
    }

    @Test
    fun `Bearer가 아닌 Authorization은 무시하고 401 AUTHENTICATION_REQUIRED다`() {
        val response =
            mockMvc
                .get("/secured/member") {
                    header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwdw==")
                }.andReturn()
                .response
        assertProblem(
            response,
            HttpStatus.UNAUTHORIZED,
            "AUTHENTICATION_REQUIRED",
            "로그인이 필요합니다.",
            "/secured/member",
        )
    }

    /**
     * 실제 Redis, 쿠키, JWT 빈에 카카오 통신만 MockRestServiceServer로 바꾼 로그인 컨트롤러.
     * 공유 컨텍스트의 설정을 바꾸지 않으려고 직접 조립한다.
     */
    private fun kakaoLogin(idToken: String): AuthController {
        val properties = testAuthProperties()
        val builder = RestClient.builder()
        MockRestServiceServer
            .bindTo(builder)
            .build()
            .expect(requestTo(TEST_TOKEN_URI))
            .andRespond(
                withSuccess(
                    """{"access_token":"a","id_token":"$idToken"}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        val verifier =
            OidcIdTokenVerifier(
                AuthProvider.KAKAO,
                TEST_ISSUER,
                TEST_CLIENT_ID,
                TestIdTokens.jwkSource,
                "nickname",
            )
        val strategy = KakaoLoginStrategy(KakaoOAuthClient(properties, builder.build()), verifier)
        return AuthController(AuthServiceImpl(listOf(strategy), store, jwtProvider), cookie)
    }
}
