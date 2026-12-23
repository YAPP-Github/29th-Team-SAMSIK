package com.samsik.global.exception

import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import tools.jackson.databind.json.JsonMapper
import java.net.URI

fun ErrorCode.toProblemDetail(detail: String = message): ProblemDetail =
    ProblemDetail.forStatusAndDetail(status, detail).also { it.setProperty("code", code) }

private val ROOT: URI = URI.create("/")

private val FIXED_STATUS_CODES =
    listOf(
        CommonErrorCode.AUTHENTICATION_REQUIRED,
        CommonErrorCode.ACCESS_DENIED,
        CommonErrorCode.INTERNAL_SERVER_ERROR,
        CommonErrorCode.SERVICE_UNAVAILABLE,
    )

private val FRAMEWORK_CODES =
    mapOf(
        400 to "BAD_REQUEST",
        404 to "NOT_FOUND",
        405 to "METHOD_NOT_ALLOWED",
        406 to "NOT_ACCEPTABLE",
        408 to "REQUEST_TIMEOUT",
        409 to "CONFLICT",
        413 to "PAYLOAD_TOO_LARGE",
        415 to "UNSUPPORTED_MEDIA_TYPE",
        429 to "TOO_MANY_REQUESTS",
    )

fun frameworkCode(status: Int): String =
    FIXED_STATUS_CODES.firstOrNull { it.status.value() == status }?.code
        ?: FRAMEWORK_CODES[status]
        ?: "HTTP_$status"

fun frameworkDetail(status: Int): String =
    FIXED_STATUS_CODES.firstOrNull { it.status.value() == status }?.message
        ?: when (status) {
            400 -> "요청을 확인해 주세요."
            404 -> "요청한 경로를 찾을 수 없습니다."
            405 -> "허용하지 않는 요청 방식입니다."
            406, 415 -> "지원하지 않는 요청 형식입니다."
            408 -> "요청 시간이 초과되었습니다."
            409 -> "요청을 처리할 수 없는 상태입니다."
            413 -> "요청 본문이 너무 큽니다."
            429 -> "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."
            else -> "요청을 처리할 수 없습니다."
        }

fun containerProblem(
    status: Int,
    requestUri: String?,
): ProblemDetail =
    ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), frameworkDetail(status)).also {
        it.setProperty("code", frameworkCode(status))
        it.instance =
            problemInstance(requestUri)?.takeIf { uri -> uri.toString().isNotEmpty() } ?: ROOT
    }

fun problemInstance(rawPath: String?): URI? =
    rawPath?.let { path ->
        runCatching { URI.create(path) }
            .recoverCatching { URI(null, null, path, null) }
            .getOrNull()
    }

fun HttpServletResponse.writeProblem(
    jsonMapper: JsonMapper,
    body: ProblemDetail,
) {
    status = body.status
    contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
    outputStream.write(jsonMapper.writeValueAsBytes(body))
}
