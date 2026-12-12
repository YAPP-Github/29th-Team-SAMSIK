package com.samsik.global.security

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.mock.env.MockEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CorsWarningTest {
    private val logger = LoggerFactory.getLogger(SecurityConfig::class.java) as Logger
    private val appender = ListAppender<ILoggingEvent>()

    @BeforeEach
    fun attach() {
        appender.start()
        logger.addAppender(appender)
    }

    @AfterEach
    fun detach() {
        logger.detachAppender(appender)
    }

    private fun build(
        vararg profiles: String,
        origins: List<String> = emptyList(),
    ) {
        val environment = MockEnvironment().apply { setActiveProfiles(*profiles) }
        SecurityConfig().corsConfigurationSource(CorsProperties(origins), environment)
    }

    private val warnings get() = appender.list.filter { it.level == Level.WARN }

    @Test
    fun `dev와 prod에서 허용 origin이 비어 있으면 WARN을 한 번 남긴다`() {
        listOf("dev", "prod").forEach { profile ->
            appender.list.clear()
            build(profile)
            assertEquals(1, warnings.size, profile)
            val message = warnings.single().formattedMessage
            assertTrue("CORS_ALLOWED_ORIGINS" in message && profile in message, message)
        }
    }

    @Test
    fun `허용 origin이 있으면 WARN이 없다`() {
        build("prod", origins = listOf("https://app.example.com"))
        assertTrue(warnings.isEmpty())
    }

    @Test
    fun `local과 프로파일 없음은 빈 값이어도 WARN이 없다`() {
        build("local")
        build()
        assertTrue(warnings.isEmpty())
    }
}
