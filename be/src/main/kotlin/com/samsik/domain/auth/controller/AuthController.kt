package com.samsik.domain.auth.controller

import com.samsik.domain.auth.dto.AuthResponse
import com.samsik.domain.auth.dto.SocialLoginRequest
import com.samsik.domain.auth.service.AuthService
import com.samsik.domain.auth.service.RefreshTokenCookie
import com.samsik.global.exception.BusinessException
import com.samsik.global.security.AuthProvider
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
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
            "X-Requested-With: nugett 헤더가 필요하다. " +
                "Refresh Token은 HttpOnly 쿠키로 내려간다.",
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
        @Valid @RequestBody request: SocialLoginRequest,
        response: HttpServletResponse,
    ): AuthResponse = respond(authService.login(AuthProvider.KAKAO, request), response)

    @Operation(
        summary = "Access Token 재발급",
        description =
            "X-Requested-With: nugett 헤더가 필요하다. " +
                "refresh_token 쿠키를 읽고 새 쿠키로 교체한다. 응답을 받지 못했으면 30초 안에 같은 쿠키로 다시 보낼 수 있다.",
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
    ): AuthResponse {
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
            "X-Requested-With: nugett 헤더가 필요하다. " +
                "refresh_token 쿠키를 폐기하고 지운다. 쿠키가 없어도 204를 준다.",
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
    ): AuthResponse {
        refreshTokenCookie.write(response, result.refreshToken, result.refreshMaxAge)
        return result.body
    }
}
