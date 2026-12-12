package com.samsik.global.openapi

import jakarta.validation.constraints.Size
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.filter.RegexPatternTypeFilter
import java.util.regex.Pattern
import kotlin.reflect.full.primaryConstructor
import jakarta.validation.constraints.Pattern as PatternConstraint

class DtoNamingTest {
    private fun simpleNames(pattern: String): List<Pair<String, String>> {
        val scanner = ClassPathScanningCandidateComponentProvider(false)
        scanner.addIncludeFilter(RegexPatternTypeFilter(Pattern.compile(pattern)))
        return scanner
            .findCandidateComponents("com.samsik")
            .mapNotNull { it.beanClassName }
            .map { it.substringAfterLast('.').substringAfterLast('$') to it }
    }

    @Test
    fun `Request와 Response 이름은 패키지가 달라도 겹치지 않는다`() {
        val duplicated =
            simpleNames(".*(Request|Response)$")
                .groupBy({ it.first }, { it.second })
                .filterValues { it.size > 1 }
        check(duplicated.isEmpty()) {
            "OpenAPI 스키마는 클래스 이름만으로 구분되어 서로 덮어씁니다. 이름을 고유하게 지어 주세요: $duplicated"
        }
    }

    @Test
    fun `Request는 기본값이 있는 non-null 필드를 두지 않는다`() {
        val violations =
            simpleNames(".*Request$").flatMap { (name, className) ->
                Class
                    .forName(className)
                    .kotlin.primaryConstructor
                    ?.parameters
                    .orEmpty()
                    .filter { it.isOptional && !it.type.isMarkedNullable }
                    .map { "$name.${it.name}" }
            }
        check(violations.isEmpty()) {
            "springdoc 3.2.1은 기본값이 있는 non-null 필드를 필수로 표시해 서버보다 엄격한 명세가 됩니다(springdoc #3463). " +
                "nullable로 바꾸거나 기본값을 제거해 주세요: $violations"
        }
    }

    @Test
    fun `Request와 Response는 오프셋 없는 시각 타입을 쓰지 않는다`() {
        val offsetless = Regex("\\b(LocalDateTime|OffsetDateTime|ZonedDateTime|Date|Timestamp)\\b")
        val violations =
            simpleNames(".*(Request|Response)$").flatMap { (name, className) ->
                Class
                    .forName(className)
                    .declaredFields
                    .filter { offsetless.containsMatchIn(it.genericType.typeName) }
                    .map { "$name.${it.name}" }
            }
        check(violations.isEmpty()) {
            "시각은 Instant(UTC)로 주고받아야 FE의 zod date-time 검증과 맞습니다: $violations"
        }
    }

    @Test
    fun `Pattern과 상한 없는 Size는 message를 직접 지정한다`() {
        val violations =
            simpleNames(".*(Request|Query)$").flatMap { (name, className) ->
                val type = Class.forName(className)
                val annotated =
                    type.declaredFields.map { it.name to it.annotations } +
                        type.declaredConstructors.flatMap { constructor ->
                            constructor.parameters.map { it.name to it.annotations }
                        }
                annotated.flatMap { (member, annotations) ->
                    annotations
                        .filter { it.leaksDefaultMessage() }
                        .map { "$name.$member @${it.annotationClass.simpleName}" }
                }
            }
        check(violations.isEmpty()) {
            "기본 메시지는 정규식이나 2147483647 같은 내부 값을 그대로 노출합니다. message를 지정해 주세요: $violations"
        }
    }

    private fun Annotation.leaksDefaultMessage(): Boolean =
        when (this) {
            is PatternConstraint -> message == DEFAULT_PATTERN_MESSAGE
            is Size -> max == Int.MAX_VALUE && message == DEFAULT_SIZE_MESSAGE
            else -> false
        }

    private companion object {
        val DEFAULT_PATTERN_MESSAGE: String =
            PatternConstraint::class.java.getMethod("message").defaultValue as String
        val DEFAULT_SIZE_MESSAGE: String =
            Size::class.java.getMethod("message").defaultValue as String
    }
}
