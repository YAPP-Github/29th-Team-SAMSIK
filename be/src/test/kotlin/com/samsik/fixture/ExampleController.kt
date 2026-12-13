package com.samsik.fixture

import com.samsik.global.exception.BusinessException
import com.samsik.global.exception.ErrorCode
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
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
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.transaction.TransactionTimedOutException
import org.springframework.web.ErrorResponseException
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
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

@RestController
class ExampleController {
    data class CreateRequest(
        @field:NotBlank(message = "이름을 입력해 주세요.")
        val name: String,
    )

    data class ExampleResponse(
        val name: String,
    )

    @GetMapping("/examples")
    fun get() = ExampleResponse("example")

    @PostMapping("/examples")
    fun create(
        @Valid @RequestBody request: CreateRequest,
    ) = ExampleResponse(request.name)

    @GetMapping("/examples/page")
    fun page(
        @RequestParam @Min(value = 1, message = "1 이상이어야 합니다.") page: Int,
    ) = ExampleResponse("page $page")

    data class StrictRequest(
        val name: String,
        val age: Int,
    )

    @PostMapping("/examples/strict")
    fun strict(
        @Valid @RequestBody request: StrictRequest,
    ) = ExampleResponse(request.name)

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

    @GetMapping("/examples/fail")
    fun fail(
        @RequestParam kind: String,
    ): ExampleResponse =
        throw when (kind) {
            "optimistic" -> {
                OptimisticLockingFailureException("version conflict secret")
            }

            "pessimistic" -> {
                CannotAcquireLockException("deadlock secret")
            }

            "resource" -> {
                DataAccessResourceFailureException("connection secret")
            }

            "timeout" -> {
                QueryTimeoutException("slow secret")
            }

            "transient" -> {
                TransientDataAccessResourceException("transient secret")
            }

            "tx-create" -> {
                CannotCreateTransactionException("tx secret", SQLException("pool exhausted detail"))
            }

            "tx-timeout" -> {
                TransactionTimedOutException("tx timeout secret")
            }

            "not-writable" -> {
                HttpMessageNotWritableException("writer secret")
            }

            "error-response" -> {
                ErrorResponseException(
                    HttpStatusCode.valueOf(418),
                    ProblemDetail
                        .forStatusAndDetail(
                            HttpStatusCode.valueOf(418),
                            "secret-detail",
                        ).also {
                            it.setProperty("code", "CUSTOM")
                            it.setProperty("leak", "secret-property")
                        },
                    null,
                )
            }

            else -> {
                ResponseStatusException(HttpStatus.CONFLICT, "secret-reason")
            }
        }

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

    data class ExampleQuery(
        val size: Int,
        @field:Min(1)
        val page: Int,
        val keyword: String?,
    )

    @GetMapping("/examples/search")
    fun search(
        @Valid query: ExampleQuery,
    ) = ExampleResponse("search ${query.page}")

    data class ExamplePageQuery(
        @field:Min(0)
        val page: Int = 0,
        @field:Min(1)
        @field:Max(100)
        val size: Int = 20,
        @field:Pattern(regexp = "(createdAt|name),(asc|desc)", message = "정렬 형식이 올바르지 않습니다.")
        val sort: String? = null,
    )

    data class ExampleListResponse(
        val items: List<ExampleResponse>,
        val page: Int,
        val size: Int,
        val totalElements: Long,
        val hasNext: Boolean,
    )

    @GetMapping("/examples/list")
    fun list(
        @Valid query: ExamplePageQuery,
    ): ExampleListResponse {
        val total = 45L
        val count = minOf(query.size.toLong(), maxOf(0L, total - query.page.toLong() * query.size))
        return ExampleListResponse(
            items = List(count.toInt()) { ExampleResponse("item $it") },
            page = query.page,
            size = query.size,
            totalElements = total,
            hasNext = (query.page + 1L) * query.size < total,
        )
    }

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
    ) = ExampleResponse(file.originalFilename ?: "")

    data class DefaultMessagesRequest(
        @field:NotBlank val name: String,
        @field:Min(1) val age: Int,
        @field:Size(min = 2, max = 5) val nick: String,
        @field:Email val email: String,
        @field:Pattern(regexp = "[a-z]+", message = "소문자만 입력해 주세요.") val code: String,
        @field:Positive val amount: Int,
        @field:NotBlank(message = "직접 쓴 문구") val custom: String,
    )

    @PostMapping("/examples/defaults")
    fun defaults(
        @Valid @RequestBody request: DefaultMessagesRequest,
    ) = ExampleResponse(request.name)

    @GetMapping("/examples/request-id")
    fun requestId() = ExampleResponse(MDC.get("requestId") ?: "")

    @GetMapping("/examples/missing")
    fun missing(): ExampleResponse = throw BusinessException(ExampleErrorCode.EXAMPLE_NOT_FOUND)

    @PostMapping("/examples/conflict")
    fun conflict(): ExampleResponse =
        throw BusinessException(ExampleErrorCode.EXAMPLE_ALREADY_EXISTS)

    @PostMapping("/examples/race")
    fun race(): ExampleResponse =
        throw DataIntegrityViolationException(
            "could not execute statement",
            SQLException("duplicate key value violates unique constraint uk_secret_index", "23505"),
        )

    @PostMapping("/examples/not-null")
    fun notNull(): ExampleResponse =
        throw DataIntegrityViolationException(
            "could not execute statement",
            SQLException("null value in column secret_column", "23502"),
        )

    @GetMapping("/examples/no-path-variable")
    fun noPathVariable(
        @PathVariable id: Long,
    ) = ExampleResponse("$id")

    @GetMapping("/examples/boom")
    fun boom(): ExampleResponse =
        throw IllegalStateException("select * from member where password = 'secret'")

    @GetMapping("/examples/admin")
    @PreAuthorize("hasRole('ADMIN')")
    fun admin() = ExampleResponse("admin")

    @GetMapping("/examples/send-error")
    fun sendError(response: HttpServletResponse) {
        response.sendError(503)
    }
}
