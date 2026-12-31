package com.samsik.global.security

import com.samsik.global.exception.CommonErrorCode
import com.samsik.global.exception.ErrorCode
import com.samsik.global.exception.problemInstance
import com.samsik.global.exception.toProblemDetail
import com.samsik.global.exception.writeProblem
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class SecurityProblemHandler(
    private val jsonMapper: JsonMapper,
) : AuthenticationEntryPoint,
    AccessDeniedHandler {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) = write(
        request,
        response,
        request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE) as? ErrorCode
            ?: CommonErrorCode.AUTHENTICATION_REQUIRED,
    )

    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) = write(request, response, CommonErrorCode.ACCESS_DENIED)

    private fun write(
        request: HttpServletRequest,
        response: HttpServletResponse,
        errorCode: ErrorCode,
    ) {
        val body = errorCode.toProblemDetail()
        body.instance = problemInstance(request.requestURI)
        response.writeProblem(jsonMapper, body)
    }
}
