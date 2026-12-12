package com.samsik.global.exception

import org.slf4j.LoggerFactory
import org.springframework.beans.TypeMismatchException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import tools.jackson.databind.DatabindException
import tools.jackson.databind.exc.InvalidNullException
import tools.jackson.module.kotlin.KotlinInvalidNullException
import java.net.URI
import java.sql.SQLException

@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    private companion object {
        val INDEX_BRACKET = Regex("\\[([^\\]]*)]")
    }

    @ExceptionHandler(BusinessException::class)
    fun handleBusiness(
        ex: BusinessException,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val errorCode = ex.errorCode
        if (errorCode.status.is5xxServerError) {
            log.error("업무 예외: {}", errorCode.code, ex)
        }
        return problem(ex, errorCode, ex.message ?: errorCode.message, request)
    }

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrity(
        ex: DataIntegrityViolationException,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val unique =
            generateSequence<Throwable>(ex) { it.cause }.any {
                it is SQLException &&
                    it.sqlState == UNIQUE_VIOLATION
            }
        return if (unique) {
            problem(ex, CommonErrorCode.DATA_CONFLICT, request = request)
        } else {
            handleUnexpected(ex, request)
        }
    }

    @ExceptionHandler(AccessDeniedException::class, AuthenticationException::class)
    fun rethrowSecurity(ex: Exception): Nothing = throw ex

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(
        ex: Exception,
        request: WebRequest,
    ): ResponseEntity<Any> {
        log.error("예상하지 못한 오류: {}", request.getDescription(false), ex)
        return problem(ex, CommonErrorCode.INTERNAL_SERVER_ERROR, request = request)
    }

    override fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val fieldErrors =
            ex.bindingResult.fieldErrors.map {
                FieldErrorDetail(toDotPath(it.field), it.code ?: "Invalid", it.defaultMessage ?: "")
            }
        return validationProblem(ex, fieldErrors, request)
    }

    override fun handleHandlerMethodValidationException(
        ex: HandlerMethodValidationException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val fieldErrors =
            ex.parameterValidationResults.flatMap { result ->
                val name =
                    result.methodParameter.parameterName
                        ?: "arg${result.methodParameter.parameterIndex}"
                result.resolvableErrors.map { error ->
                    val field = (error as? FieldError)?.field?.let(::toDotPath) ?: name
                    FieldErrorDetail(
                        field,
                        error.codes?.firstOrNull()?.substringBefore('.') ?: "Invalid",
                        error.defaultMessage ?: "",
                    )
                }
            }
        return validationProblem(ex, fieldErrors, request)
    }

    override fun handleHttpMessageNotReadable(
        ex: HttpMessageNotReadableException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val cause = ex.cause
        if (cause is DatabindException && cause.path.isNotEmpty()) {
            val required = isRequiredViolation(cause)
            val detail =
                FieldErrorDetail(
                    field = fieldPath(cause),
                    code = if (required) "Required" else "InvalidFormat",
                    message = if (required) "필수 값입니다." else "형식이 올바르지 않습니다.",
                )
            return validationProblem(ex, listOf(detail), request)
        }
        return validationProblem(ex, emptyList(), request)
    }

    override fun handleTypeMismatch(
        ex: TypeMismatchException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val detail =
            FieldErrorDetail(ex.propertyName ?: "value", "TypeMismatch", "형식이 올바르지 않습니다.")
        return validationProblem(ex, listOf(detail), request)
    }

    override fun handleMissingServletRequestParameter(
        ex: MissingServletRequestParameterException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val detail = FieldErrorDetail(ex.parameterName, "Required", "필수 값입니다.")
        return validationProblem(ex, listOf(detail), request)
    }

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val response = super.handleExceptionInternal(ex, body, headers, statusCode, request)
        val problem = response?.body as? ProblemDetail ?: return response
        if (problem.properties?.containsKey("code") != true) {
            problem.setProperty("code", HttpStatus.resolve(statusCode.value())?.name ?: "ERROR")
            problem.detail = frameworkDetail(statusCode.value())
        }
        if (problem.instance == null && request is ServletWebRequest) {
            problem.instance = URI.create(request.request.requestURI)
        }
        return response
    }

    private fun frameworkDetail(status: Int): String =
        when (status) {
            400 -> "요청을 확인해 주세요."
            404 -> "요청한 경로를 찾을 수 없습니다."
            405 -> "허용하지 않는 요청 방식입니다."
            406, 415 -> "지원하지 않는 요청 형식입니다."
            else -> "요청을 처리할 수 없습니다."
        }

    private fun isRequiredViolation(ex: DatabindException): Boolean =
        ex is KotlinInvalidNullException ||
            ex is InvalidNullException ||
            ex.originalMessage.startsWith("Missing required creator property")

    private fun fieldPath(ex: DatabindException): String =
        ex.path.joinToString(".") { ref -> ref.propertyName ?: ref.index.toString() }

    private fun toDotPath(path: String): String = path.replace(INDEX_BRACKET, ".$1").trimStart('.')

    private fun problem(
        ex: Exception,
        errorCode: ErrorCode,
        detail: String = errorCode.message,
        request: WebRequest,
    ): ResponseEntity<Any> =
        respond(ex, errorCode.toProblemDetail(detail), errorCode.status, request)

    private fun validationProblem(
        ex: Exception,
        fieldErrors: List<FieldErrorDetail>,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val errorCode = CommonErrorCode.VALIDATION_FAILED
        val body = errorCode.toProblemDetail()
        body.setProperty("fieldErrors", fieldErrors)
        return respond(ex, body, errorCode.status, request)
    }

    private fun respond(
        ex: Exception,
        body: ProblemDetail,
        status: HttpStatus,
        request: WebRequest,
    ): ResponseEntity<Any> =
        handleExceptionInternal(ex, body, HttpHeaders(), status, request)
            ?: ResponseEntity.status(status).body(body)
}

private const val UNIQUE_VIOLATION = "23505"
