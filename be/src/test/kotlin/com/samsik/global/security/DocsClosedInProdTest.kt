package com.samsik.global.security

import org.junit.jupiter.api.Test
import org.springframework.mock.env.MockEnvironment
import kotlin.test.assertFailsWith

class DocsClosedInProdTest {
    private fun environment(vararg profiles: String) =
        MockEnvironment().apply { setActiveProfiles(*profiles) }

    @Test
    fun `prod에서 명세나 UI가 켜져 있으면 기동을 막는다`() {
        assertFailsWith<IllegalStateException> {
            requireDocsClosedInProd(
                environment("prod"),
                true,
                false,
            )
        }
        assertFailsWith<IllegalStateException> {
            requireDocsClosedInProd(
                environment("prod"),
                false,
                true,
            )
        }
        assertFailsWith<IllegalStateException> {
            requireDocsClosedInProd(environment("dev", "prod"), true, true)
        }
    }

    @Test
    fun `prod에서 둘 다 꺼져 있거나 다른 프로파일이면 통과한다`() {
        requireDocsClosedInProd(environment("prod"), false, false)
        requireDocsClosedInProd(environment("dev"), true, true)
        requireDocsClosedInProd(environment(), true, true)
    }
}
