package com.samsik.fixture

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class SecuredResponse(
    val scope: String,
)

@RestController
@RequestMapping("/secured")
class SecuredFixtureController {
    @GetMapping("/member")
    fun getMemberScope() = SecuredResponse("member")

    @PostMapping("/member")
    fun postMemberScope() = SecuredResponse("member")

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    fun getAdminScope() = SecuredResponse("admin")
}
