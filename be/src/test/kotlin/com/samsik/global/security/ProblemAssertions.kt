package com.samsik.global.security

import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletResponse
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

internal fun assertProblem(
    response: MockHttpServletResponse,
    jsonMapper: JsonMapper,
    status: HttpStatus,
    code: String,
    detail: String,
    instance: String,
) {
    assertEquals(status.value(), response.status)
    assertEquals("application/problem+json", response.contentType)
    val body = jsonMapper.readTree(response.contentAsByteArray)
    assertEquals(
        setOf("status", "title", "detail", "instance", "code"),
        body
            .propertyNames()
            .asSequence()
            .toSet(),
    )
    assertEquals(status.value(), body.path("status").asInt())
    assertEquals(status.reasonPhrase, body.path("title").asString())
    assertEquals(detail, body.path("detail").asString())
    assertEquals(instance, body.path("instance").asString())
    assertEquals(code, body.path("code").asString())
}
