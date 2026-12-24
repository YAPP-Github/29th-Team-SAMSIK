package com.samsik.domain.auth.controller

import com.samsik.domain.auth.dto.AuthDto
import com.samsik.domain.auth.service.AuthService
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.Parameters
import io.swagger.v3.oas.annotations.enums.ParameterIn
import io.swagger.v3.oas.annotations.headers.Header
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

private const val PROBLEM_JSON = "application/problem+json"
private const val ERROR_SCHEMA = "#/components/schemas/ErrorResponse"
private const val AUTH_RESPONSE_SCHEMA = "#/components/schemas/AuthResponse"
private const val REFRESH_COOKIE_DESCRIPTION =
    "refresh_token=...; HttpOnly; Secure; SameSite=Lax; Path=/auth"

/** Access Token 없이 부르는 공개 API. 빈 @SecurityRequirements가 명세의 전역 bearerAuth를 해제한다. */
@RestController
@SecurityRequirements
class AuthController(
    private val authService: AuthService,
    private val refreshTokenCookie: RefreshTokenCookie,
) {
    @Operation(
        summary = "카카오 로그인",
        description =
            "Refresh Token은 HttpOnly, SameSite=Lax, Path=/auth 쿠키로 내려간다. " +
                "다른 출처의 FE 요청은 허용 origin과 X-Requested-With: nugett 헤더가 필요하다. " +
                "같은 출처(Swagger UI)는 헤더 없이 호출할 수 있다.",
    )
    @Parameters(
        value = [
            Parameter(
                name = "X-Requested-With",
                `in` = ParameterIn.HEADER,
                required = false,
                description = "다른 출처의 FE 요청에 필요한 값: nugett. 같은 출처(Swagger UI)는 생략한다.",
            ),
        ],
    )
    @ApiResponse(
        responseCode = "200",
        description = "로그인 완료, refresh_token 쿠키를 내려준다",
        headers = [
            Header(
                name = "Set-Cookie",
                description = REFRESH_COOKIE_DESCRIPTION,
                schema = Schema(type = "string"),
            ),
        ],
        content = [
            Content(
                mediaType = "application/json",
                schema = Schema(ref = AUTH_RESPONSE_SCHEMA),
            ),
        ],
    )
    @ApiResponse(
        responseCode = "400",
        description = "VALIDATION_FAILED, AUTH_REDIRECT_URI_NOT_ALLOWED",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "AUTH_OAUTH_CODE_INVALID, AUTH_OAUTH_ID_TOKEN_INVALID",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "403",
        description = "AUTH_CSRF_REJECTED: Origin 또는 X-Requested-With 헤더 오류",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "502",
        description = "AUTH_OAUTH_UNAVAILABLE: 카카오 응답 오류",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "SERVICE_UNAVAILABLE: 토큰 저장소 일시 장애",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @PostMapping("/auth/kakao/login")
    @ResponseStatus(HttpStatus.OK)
    fun loginWithKakao(
        @Valid @RequestBody request: AuthDto.SocialLoginRequest,
        response: HttpServletResponse,
    ): AuthDto.AuthResponse = respond(authService.login(AuthProvider.KAKAO, request), response)

    @Operation(
        summary = "Access Token 재발급",
        description =
            "refresh_token 쿠키(HttpOnly, SameSite=Lax, Path=/auth)를 읽고 새 쿠키로 교체한다. " +
                "응답을 받지 못했으면 30초 안에 같은 쿠키로 한 번만 다시 보낼 수 있다. " +
                "다른 출처의 FE 요청은 허용 origin과 X-Requested-With: nugett 헤더가 필요하다. " +
                "같은 출처(Swagger UI)는 헤더 없이 호출할 수 있다.",
    )
    @Parameters(
        value = [
            Parameter(
                name = "X-Requested-With",
                `in` = ParameterIn.HEADER,
                required = false,
                description = "다른 출처의 FE 요청에 필요한 값: nugett. 같은 출처(Swagger UI)는 생략한다.",
            ),
        ],
    )
    @ApiResponse(
        responseCode = "200",
        description = "재발급 완료, refresh_token 쿠키를 교체한다",
        headers = [
            Header(
                name = "Set-Cookie",
                description = REFRESH_COOKIE_DESCRIPTION,
                schema = Schema(type = "string"),
            ),
        ],
        content = [
            Content(
                mediaType = "application/json",
                schema = Schema(ref = AUTH_RESPONSE_SCHEMA),
            ),
        ],
    )
    @ApiResponse(
        responseCode = "401",
        description = "AUTH_REFRESH_INVALID, AUTH_REFRESH_REUSED",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "403",
        description = "AUTH_CSRF_REJECTED: Origin 또는 X-Requested-With 헤더 오류",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "SERVICE_UNAVAILABLE: 토큰 저장소 일시 장애",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @PostMapping("/auth/refresh")
    @ResponseStatus(HttpStatus.OK)
    fun refreshAccessToken(
        @Parameter(hidden = true)
        @CookieValue(RefreshTokenCookie.NAME, required = false) refreshToken: String?,
        response: HttpServletResponse,
    ): AuthDto.AuthResponse {
        val result =
            try {
                authService.refresh(refreshToken)
            } catch (ex: BusinessException) {
                // 더 쓸 수 없는 토큰이므로 지운다. Redis 장애(503)는 여기로 오지 않아 쿠키가 남는다
                refreshTokenCookie.clear(response)
                throw ex
            }
        return respond(result, response)
    }

    @Operation(
        summary = "로그아웃",
        description =
            "refresh_token 쿠키(HttpOnly, SameSite=Lax, Path=/auth)를 폐기하고 지운다. 쿠키가 없어도 204를 준다. " +
                "다른 출처의 FE 요청은 허용 origin과 X-Requested-With: nugett 헤더가 필요하다. " +
                "같은 출처(Swagger UI)는 헤더 없이 호출할 수 있다.",
    )
    @Parameters(
        value = [
            Parameter(
                name = "X-Requested-With",
                `in` = ParameterIn.HEADER,
                required = false,
                description = "다른 출처의 FE 요청에 필요한 값: nugett. 같은 출처(Swagger UI)는 생략한다.",
            ),
        ],
    )
    @ApiResponse(
        responseCode = "204",
        description = "로그아웃 완료, refresh_token 쿠키를 지운다",
        headers = [
            Header(
                name = "Set-Cookie",
                description =
                    "refresh_token=; HttpOnly; Secure; SameSite=Lax; Path=/auth; " +
                        "Max-Age=0",
                schema = Schema(type = "string"),
            ),
        ],
    )
    @ApiResponse(
        responseCode = "403",
        description = "AUTH_CSRF_REJECTED: Origin 또는 X-Requested-With 헤더 오류",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "SERVICE_UNAVAILABLE: 토큰 저장소 일시 장애",
        content = [Content(mediaType = PROBLEM_JSON, schema = Schema(ref = ERROR_SCHEMA))],
    )
    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @Parameter(hidden = true)
        @CookieValue(RefreshTokenCookie.NAME, required = false) refreshToken: String?,
        response: HttpServletResponse,
    ) {
        authService.logout(refreshToken)
        refreshTokenCookie.clear(response)
    }

    private fun respond(
        result: AuthService.AuthResult,
        response: HttpServletResponse,
    ): AuthDto.AuthResponse {
        refreshTokenCookie.write(response, result.refreshToken, result.refreshMaxAge)
        return result.body
    }
}
