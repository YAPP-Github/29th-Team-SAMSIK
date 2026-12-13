package com.samsik

import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val problemMapper = JsonMapper.builder().build()
private val PROBLEM_KEYS = setOf("status", "title", "detail", "instance", "code")

/**
 * 오류 응답이 공통 형식과 정확히 일치하는지 검사한다.
 * 기대값은 호출하는 쪽이 문자열로 직접 적는다. 운영 코드의 상수나 함수를 가져오면 둘이 같이 틀려도 통과한다.
 */
internal fun assertProblem(
    response: MockHttpServletResponse,
    status: HttpStatus,
    code: String,
    detail: String,
    instance: String,
    withFieldErrors: Boolean = false,
) = assertProblem(
    response.status,
    response.contentType,
    response.contentAsString,
    status.value(),
    code,
    detail,
    instance,
    withFieldErrors,
)

internal fun assertProblem(
    response: RawResponse,
    status: Int,
    code: String,
    detail: String,
    instance: String,
    withFieldErrors: Boolean = false,
) = assertProblem(
    response.status,
    response.contentType,
    response.body,
    status,
    code,
    detail,
    instance,
    withFieldErrors,
)

private fun assertProblem(
    actualStatus: Int,
    contentType: String?,
    body: String,
    status: Int,
    code: String,
    detail: String,
    instance: String,
    withFieldErrors: Boolean,
) {
    assertEquals(status, actualStatus, body)
    assertTrue(contentType.orEmpty().startsWith("application/problem+json"), "$contentType $body")
    val json = problemMapper.readTree(body)
    val keys = json.propertyNames().asSequence().toSet()
    assertEquals(if (withFieldErrors) PROBLEM_KEYS + "fieldErrors" else PROBLEM_KEYS, keys, body)
    assertEquals(HttpStatus.valueOf(status).reasonPhrase, json.path("title").asString(), body)
    assertEquals(status, json.path("status").asInt(), body)
    assertEquals(code, json.path("code").asString(), body)
    assertEquals(detail, json.path("detail").asString(), body)
    assertEquals(instance, json.path("instance").asString(), body)
}

/** 응답 본문에 비밀 값이 하나라도 있으면 어떤 값이 샜는지 알려 준다. */
internal fun assertNoLeak(
    body: String,
    vararg secrets: String,
) {
    val leaked = secrets.filter { it in body }
    assertTrue(leaked.isEmpty(), "응답에 노출되면 안 되는 값: $leaked, body=$body")
}
