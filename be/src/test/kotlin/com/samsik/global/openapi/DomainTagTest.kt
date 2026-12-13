package com.samsik.global.openapi

import org.junit.jupiter.api.Test

class DomainTagTest {
    @Test
    fun `domain 패키지 바로 아래 이름을 태그로 쓴다`() {
        check(domainTag("app.domain.member.controller") == "member")
        check(domainTag("app.domain.order") == "order")
    }

    @Test
    fun `domain 패키지가 아니면 기본 태그를 유지한다`() {
        check(domainTag("app.fixture") == null)
        check(domainTag("app.global.openapi") == null)
        check(domainTag("com.samsik.domain") == null)
    }
}
