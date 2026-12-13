package com.samsik.global.openapi

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.json.JsonTest
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@JsonTest
class JacksonConventionTest(
    @Autowired private val jsonMapper: JsonMapper,
) {
    enum class Level { LOW, HIGH }

    data class Sample(
        val createdAt: Instant,
        val nickname: String?,
    )

    data class Strict(
        val count: Int,
        val id: Long,
        val level: Level,
    )

    private fun read(json: String) = jsonMapper.readValue(json, Strict::class.java)

    @Test
    fun `null 필드는 생략하지 않고 시각은 UTC ISO-8601 문자열로 내려보낸다`() {
        val json =
            jsonMapper.writeValueAsString(
                Sample(Instant.parse("2026-12-13T00:00:00Z"), null),
            )
        assertEquals("""{"createdAt":"2026-12-13T00:00:00Z","nickname":null}""", json)
    }

    @Test
    fun `명세가 정수인 필드는 정수만 받는다`() {
        assertEquals(2, read("""{"count":2,"id":1,"level":"LOW"}""").count)
        assertFailsWith<JacksonException> { read("""{"count":2.5,"id":1,"level":"LOW"}""") }
        assertFailsWith<JacksonException> { read("""{"count":"2","id":1,"level":"LOW"}""") }
        assertFailsWith<JacksonException> { read("""{"count":2,"id":"1","level":"LOW"}""") }
    }

    @Test
    fun `enum은 이름 문자열만 받고 숫자나 빈 문자열은 거부한다`() {
        assertEquals(Level.HIGH, read("""{"count":2,"id":1,"level":"HIGH"}""").level)
        assertFailsWith<JacksonException> { read("""{"count":2,"id":1,"level":1}""") }
        assertFailsWith<JacksonException> { read("""{"count":2,"id":1,"level":""}""") }
    }
}
