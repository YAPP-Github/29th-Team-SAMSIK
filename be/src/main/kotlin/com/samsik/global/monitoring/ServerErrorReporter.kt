package com.samsik.global.monitoring

import io.sentry.Sentry
import io.sentry.SentryLevel

const val ERROR_CODE_TAG = "error.code"

/** 예외를 응답으로 바꾸면 Sentry가 스스로 잡지 못하므로 5xx를 만드는 곳에서 직접 부른다. DSN이 없으면 아무 일도 하지 않는다. */
fun reportServerError(
    ex: Throwable,
    code: String,
) {
    Sentry.captureException(ex) { scope ->
        scope.setTag(ERROR_CODE_TAG, code)
        // 스택이 없는 예외(BusinessException)는 타입만으로 묶여 서로 다른 오류가 한 이슈가 된다
        if (ex.stackTrace.isEmpty()) scope.fingerprint = listOf(ex.javaClass.name, code)
    }
}

/** `sendError(500)`처럼 예외 없이 만들어진 5xx용이다. */
fun reportServerError(code: String) {
    Sentry.captureMessage(code, SentryLevel.ERROR) { scope -> scope.setTag(ERROR_CODE_TAG, code) }
}
