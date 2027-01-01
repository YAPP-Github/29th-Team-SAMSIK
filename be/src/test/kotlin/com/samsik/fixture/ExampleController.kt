package com.samsik.fixture

import com.samsik.global.exception.BusinessException
import com.samsik.global.exception.ErrorCode
import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.dao.CannotAcquireLockException
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.dao.QueryTimeoutException
import org.springframework.dao.TransientDataAccessResourceException
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotWritableException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.transaction.TransactionTimedOutException
import org.springframework.web.ErrorResponseException
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.sql.SQLException
import kotlin.reflect.KClass

enum class ExampleErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    EXAMPLE_NOT_FOUND(HttpStatus.NOT_FOUND, "예시를 찾을 수 없습니다."),
    EXAMPLE_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 존재하는 예시입니다."),
    EXAMPLE_UPSTREAM_FAILED(HttpStatus.BAD_GATEWAY, "외부 서비스 오류입니다."),
    ;

    override val code: String get() = name
}

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [ValidRangeValidator::class])
annotation class ValidRange(
    val message: String = "범위가 올바르지 않습니다.",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

class ValidRangeValidator : ConstraintValidator<ValidRange, ExampleController.RangeRequest> {
    override fun isValid(
        value: ExampleController.RangeRequest,
        context: ConstraintValidatorContext,
    ) = value.from <= value.to
}

const val LOG_MARKER = "fixture-request-log-marker"

private val FAILURES: Map<String, () -> Exception> =
    mapOf(
        "optimistic" to { OptimisticLockingFailureException("secret") },
        "pessimistic" to { CannotAcquireLockException("secret") },
        "resource" to { DataAccessResourceFailureException("secret") },
        "timeout" to { QueryTimeoutException("secret") },
        "transient" to { TransientDataAccessResourceException("secret") },
        "tx-create" to
            { CannotCreateTransactionException("secret", SQLException("pool exhausted detail")) },
        "tx-timeout" to { TransactionTimedOutException("secret") },
        "not-writable" to { HttpMessageNotWritableException("secret") },
        "unique" to
            {
                DataIntegrityViolationException(
                    "secret",
                    SQLException("uk_secret_index", "23505"),
                )
            },
        "not-null" to
            { DataIntegrityViolationException("secret", SQLException("secret_column", "23502")) },
        "boom" to { IllegalStateException("select secret from member") },
        "status" to { ResponseStatusException(HttpStatus.CONFLICT, "secret") },
        "error-response" to
            {
                val body = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(418), "secret")
                body.setProperty("code", "CUSTOM")
                body.setProperty("leak", "secret")
                ErrorResponseException(HttpStatusCode.valueOf(418), body, null)
            },
        "unauthenticated" to { BadCredentialsException("secret") },
        "missing" to { BusinessException(ExampleErrorCode.EXAMPLE_NOT_FOUND) },
        "conflict" to { BusinessException(ExampleErrorCode.EXAMPLE_ALREADY_EXISTS) },
        "upstream" to { BusinessException(ExampleErrorCode.EXAMPLE_UPSTREAM_FAILED, "secret") },
        "custom-message" to
            { BusinessException(ExampleErrorCode.EXAMPLE_NOT_FOUND, "직접 지정한 문구") },
    )

@RestController
class ExampleController {
    private val log = LoggerFactory.getLogger(javaClass)

    data class ExampleResponse(
        val name: String,
    )

    data class CreateRequest(
        @field:NotBlank val name: String,
        @field:Pattern(regexp = "[a-z]+", message = "소문자만 입력해 주세요.")
        @field:Size(min = 2, message = "두 글자 이상 입력해 주세요.")
        val code: String,
    )

    @GetMapping("/examples")
    fun get() = ExampleResponse("example")

    @PostMapping("/examples")
    fun create(
        @Valid @RequestBody request: CreateRequest,
    ) = ExampleResponse(request.name)

    @GetMapping("/examples/fail")
    fun fail(
        @RequestParam kind: String,
    ): ExampleResponse = throw FAILURES.getValue(kind)()

    @GetMapping("/examples/log")
    fun logMarker(): ExampleResponse {
        log.info(LOG_MARKER)
        return ExampleResponse(MDC.get("requestId").orEmpty())
    }

    @GetMapping("/examples/page")
    fun page(
        @RequestParam @Min(value = 1, message = "1 이상이어야 합니다.") page: Int,
    ) = ExampleResponse("page $page")

    data class ExampleQuery(
        val size: Int,
        val page: Int,
    )

    @GetMapping("/examples/search")
    fun search(
        @Valid query: ExampleQuery,
    ) = ExampleResponse("search ${query.page}")

    @GetMapping("/examples/header")
    fun header(
        @RequestHeader("X-Tenant") tenant: String,
    ) = ExampleResponse(tenant)

    @GetMapping("/examples/cookie")
    fun cookie(
        @CookieValue("sid") sid: String,
    ) = ExampleResponse(sid)

    @PostMapping("/examples/upload", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun upload(
        @RequestPart("file") file: MultipartFile,
    ) = ExampleResponse(file.originalFilename.orEmpty())

    data class CountItem(
        val count: Int,
    )

    data class CountsRequest(
        val count: Int,
        val nested: CountItem,
        val items: List<CountItem>,
        val byKey: Map<String, Int>,
        val label: String?,
    )

    @PostMapping("/examples/counts")
    fun counts(
        @Valid @RequestBody request: CountsRequest,
    ) = ExampleResponse("counts ${request.count}")

    data class ItemRequest(
        @field:NotBlank(message = "이름을 입력해 주세요.")
        val name: String,
    )

    data class OrderRequest(
        @field:Valid
        val items: List<ItemRequest>,
        @field:Valid
        val address: AddressRequest,
    )

    data class AddressRequest(
        @field:NotBlank(message = "도시를 입력해 주세요.")
        val city: String,
    )

    @PostMapping("/examples/orders")
    fun order(
        @Valid @RequestBody request: OrderRequest,
    ) = ExampleResponse("order ${request.items.size}")

    @PostMapping("/examples/list-body")
    fun listBody(
        @Valid @RequestBody items: List<ItemRequest>,
    ) = ExampleResponse("list ${items.size}")

    @PostMapping("/examples/map-body")
    fun mapBody(
        @Valid @RequestBody items: Map<String, ItemRequest>,
    ) = ExampleResponse("map ${items.size}")

    @ValidRange
    data class RangeRequest(
        val from: Int,
        val to: Int,
    )

    @PostMapping("/examples/range")
    fun range(
        @Valid @RequestBody request: RangeRequest,
    ) = ExampleResponse("range ${request.to - request.from}")
}
