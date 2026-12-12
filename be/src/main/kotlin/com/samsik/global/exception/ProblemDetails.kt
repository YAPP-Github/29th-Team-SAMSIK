package com.samsik.global.exception

import org.springframework.http.ProblemDetail

fun ErrorCode.toProblemDetail(detail: String = message): ProblemDetail =
    ProblemDetail.forStatusAndDetail(status, detail).also { it.setProperty("code", code) }
