package com.samsik.global.monitoring

import io.sentry.Sentry

/** 예외를 응답으로 바꾸면 Sentry가 스스로 잡지 못하므로 5xx를 만드는 곳에서 직접 부른다. DSN이 없으면 아무 일도 하지 않는다. */
fun reportServerError(
    ex: Throwable,
    code: String,
) {
    Sentry.captureException(ex) { scope ->
        scope.setTag("error.code", code)
        // 스택이 없는 예외(BusinessException)는 타입만으로 묶여 서로 다른 오류가 한 이슈가 된다
        if (ex.stackTrace.isEmpty()) scope.fingerprint = listOf(ex.javaClass.name, code)
    }
}
