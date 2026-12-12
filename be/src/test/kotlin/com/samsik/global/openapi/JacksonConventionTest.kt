package com.samsik.global.openapi

import com.fasterxml.jackson.annotation.JsonValue
import com.samsik.global.web.JacksonConfig
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.json.JsonTest
import org.springframework.context.annotation.Import
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@JsonTest
@Import(JacksonConfig::class)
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

    enum class Grade(
        @get:JsonValue val label: String,
    ) {
        GOLD("gold"),
    }

    data class Scalars(
        val text: String? = null,
        val id: UUID? = null,
        val count: Long? = null,
        val flag: Boolean? = null,
        val ratio: Double? = null,
        val price: BigDecimal? = null,
        val at: Instant? = null,
        val grade: Grade? = null,
        val tags: List<String>? = null,
        val extra: Map<String, String>? = null,
    )

    private fun scalars(json: String) = jsonMapper.readValue(json, Scalars::class.java)

    @Test
    fun `문자열 필드는 숫자와 불리언을 거부하고 문자열은 그대로 받는다`() {
        listOf("1", "1.5", "true").forEach { value ->
            assertFailsWith<JacksonException>(value) { scalars("""{"text":$value}""") }
        }
        assertEquals("", scalars("""{"text":""}""").text)
        assertEquals("1", scalars("""{"text":"1"}""").text)
    }

    @Test
    fun `UUID와 숫자와 불리언은 빈 문자열과 공백 문자열을 null로 받지 않는다`() {
        listOf("id", "count", "flag", "ratio", "price", "at", "grade").forEach { field ->
            listOf("\"\"", "\" \"").forEach { value ->
                assertFailsWith<JacksonException>("$field=$value") {
                    scalars("""{"$field":$value}""")
                }
            }
        }
    }

    @Test
    fun `중복 키는 마지막 값으로 덮어쓰지 않고 거부한다`() {
        assertFailsWith<JacksonException> {
            read("""{"count":1,"count":2,"id":1,"level":"LOW"}""")
        }
    }

    @Test
    fun `정당한 입력은 그대로 받는다`() {
        val id = "123e4567-e89b-12d3-a456-426614174000"
        val json =
            listOf(
                """"id":"$id"""",
                """"count":1""",
                """"flag":false""",
                """"ratio":1""",
                """"price":2""",
                """"at":"2026-12-13T09:00:00+09:00"""",
                """"grade":"gold"""",
                """"tags":[]""",
                """"extra":{}""",
            ).joinToString(",", "{", "}")
        val parsed = scalars(json)
        assertEquals(UUID.fromString(id), parsed.id)
        assertEquals(1.0, parsed.ratio)
        assertEquals(BigDecimal(2), parsed.price)
        assertEquals(Instant.parse("2026-12-13T00:00:00Z"), parsed.at)
        assertEquals(Grade.GOLD, parsed.grade)
        assertEquals(emptyList(), parsed.tags)
        assertEquals(emptyMap(), parsed.extra)
    }
}
