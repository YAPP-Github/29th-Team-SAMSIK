package com.samsik.fixture

import com.samsik.global.exception.BusinessException
import com.samsik.global.exception.ErrorCode
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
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
