package com.samsik.global.monitoring

import com.samsik.global.web.REQUEST_ID_MDC_KEY
import io.sentry.Hint
import io.sentry.SentryEvent
import io.sentry.SentryOptions
import org.slf4j.MDC
import org.springframework.stereotype.Component
import org.springframework.web.context.request.RequestAttributes
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.servlet.HandlerMapping

/**
 * 전송 직전에 개인정보가 섞일 수 있는 값을 지운다. 예외 메시지에는 입력값과 DB 값이 들어갈 수 있어 타입과 스택만 남긴다.
 */
@Component
class SentryEventScrubber : SentryOptions.BeforeSendCallback {
    override fun execute(
        event: SentryEvent,
        hint: Hint,
    ): SentryEvent {
        event.user = null
        event.request = null
        event.breadcrumbs = null
        event.message = null
        event.exceptions?.forEach { it.value = null }
        event.transaction = routeTemplate()
        MDC.get(REQUEST_ID_MDC_KEY)?.let { event.setTag("requestId", it) }
        return event
    }

    /** 실제 경로에는 회원 ID 같은 값이 들어가므로 매핑 템플릿만 쓴다. */
    private fun routeTemplate(): String? =
        RequestContextHolder
            .getRequestAttributes()
            ?.getAttribute(
                HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE,
                RequestAttributes.SCOPE_REQUEST,
            )?.toString()
}
