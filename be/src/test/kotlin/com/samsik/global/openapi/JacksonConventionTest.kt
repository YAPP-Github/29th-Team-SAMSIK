package com.samsik.global.openapi

import com.fasterxml.jackson.annotation.JsonValue
import com.samsik.IntegrationTest
import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@IntegrationTest
class JacksonConventionTest(
    @Autowired private val jsonMapper: JsonMapper,
) {
    enum class Level { LOW, HIGH }

    enum class Grade(
        @get:JsonValue val label: String,
    ) {
        GOLD("gold"),
    }

    data class Body(
        val text: String? = null,
        val count: Int? = null,
        val id: Long? = null,
        val level: Level? = null,
        val uuid: UUID? = null,
        val flag: Boolean? = null,
        val ratio: Double? = null,
        val price: BigDecimal? = null,
        val at: Instant? = null,
        val grade: Grade? = null,
        val tags: List<String>? = null,
        val extra: Map<String, String>? = null,
    )

    private fun read(json: String) = jsonMapper.readValue(json, Body::class.java)

    @Test
    fun `null 필드는 생략하지 않고 시각은 UTC ISO-8601 문자열로 내려보낸다`() {
        val tree =
            jsonMapper.readTree(
                jsonMapper.writeValueAsString(Body(at = Instant.parse("2026-12-13T00:00:00Z"))),
            )
        assertEquals("2026-12-13T00:00:00Z", tree.path("at").asString())
        assertTrue(tree.path("text").isNull)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedPayloads")
    fun `명세와 다른 타입의 값은 소수와 숫자 문자열과 숫자 enum과 중복 키까지 거부한다`(json: String) {
        assertFailsWith<JacksonException> { read(json) }
    }

    @ParameterizedTest(name = "{0}={1}")
    @MethodSource("blankScalars")
    fun `UUID와 숫자와 불리언은 빈 문자열과 공백 문자열을 null로 받지 않는다`(
        field: String,
        value: String,
    ) {
        assertFailsWith<JacksonException> { read("""{"$field":$value}""") }
    }

    @Test
    fun `정당한 입력은 그대로 받는다`() {
        val id = "123e4567-e89b-12d3-a456-426614174000"
        val json =
            """
            {"text":"1","count":2,"id":1,"level":"HIGH","uuid":"$id","flag":false,"ratio":1,"price":2,
             "at":"2026-12-13T09:00:00+09:00","grade":"gold","tags":[],"extra":{}}
            """.trimIndent()
        assertEquals(
            Body(
                "1",
                2,
                1,
                Level.HIGH,
                UUID.fromString(id),
                false,
                1.0,
                BigDecimal(2),
                Instant.parse("2026-12-13T00:00:00Z"),
                Grade.GOLD,
                emptyList(),
                emptyMap(),
            ),
            read(json),
        )
        assertEquals("", read("""{"text":""}""").text)
    }

    companion object {
        @JvmStatic
        fun rejectedPayloads(): Stream<Arguments> =
            Stream.of(
                arguments(named("정수 필드에 소수", """{"count":2.5}""")),
                arguments(named("정수 필드에 숫자 문자열", """{"count":"2"}""")),
                arguments(named("enum에 숫자", """{"level":1}""")),
                arguments(named("enum에 빈 문자열", """{"level":""}""")),
                arguments(named("문자열 필드에 정수", """{"text":1}""")),
                arguments(named("문자열 필드에 소수", """{"text":1.5}""")),
                arguments(named("문자열 필드에 불리언", """{"text":true}""")),
                arguments(named("중복 키", """{"count":1,"count":2}""")),
            )

        @JvmStatic
        fun blankScalars(): Stream<Arguments> =
            listOf("id", "uuid", "count", "flag", "ratio", "price", "at", "grade")
                .flatMap { field -> listOf("\"\"", "\" \"").map { arguments(field, it) } }
                .stream()
    }
}
