package com.samsik.fixture

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

enum class FixtureStatus { ACTIVE, INACTIVE }

data class FixtureAddress(
    val city: String,
    val zip: String?,
)

data class FixtureResponse(
    val address: FixtureAddress,
    val nickname: String?,
    val tags: List<FixtureAddress>,
    val status: FixtureStatus,
    val previous: FixtureStatus?,
)

data class FixtureRequest(
    @field:NotBlank val name: String,
    val memo: String?,
    val status: FixtureStatus,
)

data class FixtureQuery(
    val keyword: String?,
    val page: Int = 0,
)

data class FixtureShared(
    val id: Long,
    val note: String?,
)

@RestController
@RequestMapping("/fixtures")
class FixtureController {
    @GetMapping
    fun listFixtures(query: FixtureQuery): FixtureResponse = TODO()

    @PostMapping
    fun createFixture(
        @Valid @RequestBody request: FixtureRequest,
    ): FixtureResponse = TODO()

    @PostMapping("/echo")
    fun echoFixture(
        @RequestBody item: FixtureShared,
    ): FixtureShared = TODO()

    @PostMapping("/ping")
    fun pingFixture() {
    }
}
