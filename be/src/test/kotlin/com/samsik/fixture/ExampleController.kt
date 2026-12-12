package com.samsik.fixture

import com.samsik.global.exception.BusinessException
import com.samsik.global.exception.ErrorCode
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.slf4j.MDC
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.sql.SQLException

enum class ExampleErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    EXAMPLE_NOT_FOUND(HttpStatus.NOT_FOUND, "예시를 찾을 수 없습니다."),
    EXAMPLE_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 존재하는 예시입니다."),
    ;

    override val code: String get() = name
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
        @field:Pattern(regexp = "(createdAt|name),(asc|desc)")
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

    @PostMapping("/examples/upload")
    fun upload(
        @RequestPart("file") file: MultipartFile,
    ) = ExampleResponse(file.originalFilename ?: "")

    data class DefaultMessagesRequest(
        @field:NotBlank val name: String,
        @field:Min(1) val age: Int,
        @field:Size(min = 2, max = 5) val nick: String,
        @field:Email val email: String,
        @field:Pattern(regexp = "[a-z]+") val code: String,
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
