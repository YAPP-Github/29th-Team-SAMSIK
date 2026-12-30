package com.samsik

import io.sentry.Hint
import io.sentry.ITransportFactory
import io.sentry.SentryEnvelope
import io.sentry.transport.ITransport
import io.sentry.transport.RateLimiter
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import java.util.concurrent.CopyOnWriteArrayList

/** 네트워크로 보내는 마지막 단계만 메모리로 바꾼다. 설정과 전송 전 가공은 운영과 같은 경로를 지난다. */
@TestConfiguration(proxyBeanMethods = false)
class SentryTestConfiguration {
    @Bean
    fun sentryOutbox() = SentryOutbox()

    @Bean
    fun sentryTransportFactory(outbox: SentryOutbox) = ITransportFactory { _, _ -> outbox }
}

class SentryOutbox : ITransport {
    private val sent = CopyOnWriteArrayList<String>()

    /** 실제로 전송될 이벤트 JSON */
    val events: List<String> get() = sent

    fun clear() = sent.clear()

    override fun send(
        envelope: SentryEnvelope,
        hint: Hint,
    ) {
        envelope.items
            .filter { it.header.type.itemType == "event" }
            .forEach { sent += it.data.toString(Charsets.UTF_8) }
    }

    override fun flush(timeoutMillis: Long) = Unit

    override fun getRateLimiter(): RateLimiter? = null

    override fun close(isRestarting: Boolean) = Unit

    override fun close() = Unit
}
