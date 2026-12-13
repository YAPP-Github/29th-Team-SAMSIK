package com.samsik.global.openapi

import com.samsik.IntegrationTest
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.DefaultParameterNameDiscoverer
import org.springframework.core.type.filter.RegexPatternTypeFilter
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.method.HandlerMethod
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import java.util.regex.Pattern
import kotlin.reflect.full.primaryConstructor
import jakarta.validation.constraints.Pattern as PatternConstraint

@IntegrationTest
class ApiConventionTest(
    @Autowired handlerMappings: List<RequestMappingHandlerMapping>,
) {
    private val path = Regex("^(/([a-z0-9]+(-[a-z0-9]+)*|\\{[a-zA-Z0-9]+\\}))+$")
    private val versioned = Regex("^/(api|v[0-9]+)(/|$)")

    private val handlers =
        handlerMappings
            .flatMap { it.handlerMethods.entries }
            .filter {
                it.value.beanType.packageName
                    .startsWith("com.samsik") &&
                    !ErrorController::class.java.isAssignableFrom(it.value.beanType)
            }

    private fun HandlerMethod.name() = "${beanType.simpleName}.${method.name}"

    @Test
    fun `핸들러 파라미터 이름은 항상 해석되어 검증 오류 경로에 쓸 수 있다`() {
        val discoverer = DefaultParameterNameDiscoverer()
        val violations =
            handlers.flatMap { (_, handler) ->
                handler.methodParameters
                    .onEach { it.initParameterNameDiscovery(discoverer) }
                    .filter { it.parameterName == null }
                    .map { "${handler.name()}#${it.parameterIndex}" }
            }
        check(violations, "파라미터 이름이 해석되지 않습니다(kotlin-reflect, -parameters 확인)")
    }

    @Test
    fun `HTTP 메서드는 GET과 POST만 쓴다`() {
        val violations =
            handlers
                .filter { (info, _) ->
                    val methods = info.methodsCondition.methods
                    methods.isEmpty() ||
                        !methods.all { it == RequestMethod.GET || it == RequestMethod.POST }
                }.map { (info, handler) -> "${handler.method.name} ${info.methodsCondition}" }
        check(violations, "GET과 POST만 명시해서 써야 합니다")
    }

    @Test
    fun `경로는 소문자 kebab-case이고 api 접두어와 URL 버전을 쓰지 않는다`() {
        val violations =
            handlers
                .flatMap { (info, _) -> info.pathPatternsCondition?.patternValues.orEmpty() }
                .filter { versioned.containsMatchIn(it) || !path.matches(it) }
        check(violations, "경로 규칙 위반")
    }

    @Test
    fun `응답 상태는 ResponseEntity가 아니라 ResponseStatus로 선언한다`() {
        val violations =
            handlers
                .filter { (_, handler) ->
                    ResponseEntity::class.java.isAssignableFrom(handler.method.returnType)
                }.map { (_, handler) -> handler.name() }
        check(violations, "ResponseEntity의 상태는 명세에 반영되지 않아 FE가 성공 응답을 오류로 처리합니다")
    }

    @Test
    fun `파일 파트를 받는 핸들러는 consumes로 multipart form-data를 선언한다`() {
        val violations =
            handlers
                .filter { (info, handler) ->
                    handler.methodParameters.any {
                        it.hasParameterAnnotation(RequestPart::class.java) ||
                            MultipartFile::class.java.isAssignableFrom(it.parameterType)
                    } &&
                        MediaType.MULTIPART_FORM_DATA !in
                        info.consumesCondition.consumableMediaTypes
                }.map { (_, handler) -> handler.name() }
        check(violations, "consumes가 없으면 springdoc이 요청 본문을 application/json으로 내보내 FE 클라이언트가 깨집니다")
    }

    private fun classes(pattern: String): List<Class<*>> {
        val scanner = ClassPathScanningCandidateComponentProvider(false)
        scanner.addIncludeFilter(RegexPatternTypeFilter(Pattern.compile(pattern)))
        return scanner
            .findCandidateComponents("com.samsik")
            .mapNotNull { it.beanClassName }
            .map { Class.forName(it) }
    }

    private fun check(
        violations: List<String>,
        message: String,
    ) = check(violations.isEmpty()) { "$message: $violations" }

    @Test
    fun `Request와 Response 이름은 패키지가 달라도 겹치지 않는다`() {
        val duplicated =
            classes(".*(Request|Response)$").groupBy { it.simpleName }.filterValues { it.size > 1 }
        check(
            duplicated.keys.toList(),
            "OpenAPI 스키마는 클래스 이름만으로 구분되어 서로 덮어씁니다. 이름을 고유하게 지어 주세요",
        )
    }

    @Test
    fun `Request는 기본값이 있는 non-null 필드를 두지 않는다`() {
        val violations =
            classes(".*Request$").flatMap { type ->
                type.kotlin.primaryConstructor
                    ?.parameters
                    .orEmpty()
                    .filter { it.isOptional && !it.type.isMarkedNullable }
                    .map { "${type.simpleName}.${it.name}" }
            }
        check(
            violations,
            "springdoc 3.2.1은 기본값이 있는 non-null 필드를 필수로 표시해 서버보다 엄격한 명세가 됩니다(springdoc #3463). " +
                "nullable로 바꾸거나 기본값을 제거해 주세요",
        )
    }

    @Test
    fun `Request와 Response는 오프셋 없는 시각 타입을 쓰지 않는다`() {
        val offsetless = Regex("\\b(LocalDateTime|OffsetDateTime|ZonedDateTime|Date|Timestamp)\\b")
        val violations =
            classes(".*(Request|Response)$").flatMap { type ->
                type.declaredFields
                    .filter { offsetless.containsMatchIn(it.genericType.typeName) }
                    .map { "${type.simpleName}.${it.name}" }
            }
        check(violations, "시각은 Instant(UTC)로 주고받아야 FE의 zod date-time 검증과 맞습니다")
    }

    @Test
    fun `Pattern과 상한 없는 Size는 message를 직접 지정한다`() {
        val violations =
            classes(".*(Request|Query)$").flatMap { type ->
                val annotated =
                    type.declaredFields.map { it.name to it.annotations } +
                        type.declaredConstructors.flatMap { constructor ->
                            constructor.parameters.map { it.name to it.annotations }
                        }
                annotated.flatMap { (member, annotations) ->
                    annotations
                        .filter { it.leaksDefaultMessage() }
                        .map { "${type.simpleName}.$member @${it.annotationClass.simpleName}" }
                }
            }
        check(violations, "기본 메시지는 정규식이나 2147483647 같은 내부 값을 그대로 노출합니다. message를 지정해 주세요")
    }

    @Test
    fun `ListResponse는 목록 응답 필드를 모두 가진다`() {
        val required = setOf("items", "page", "size", "totalElements", "hasNext")
        val violations =
            classes(".*ListResponse$").mapNotNull { type ->
                val missing = required - type.declaredFields.map { it.name }.toSet()
                "${type.simpleName} 누락: $missing".takeIf { missing.isNotEmpty() }
            }
        check(violations, "목록 응답 필드는 규칙대로 선언해 주세요")
    }

    @Test
    fun `ListQuery는 page와 size의 범위를 제약으로 선언한다`() {
        val violations =
            classes(".*ListQuery$").flatMap { type ->
                val fields = type.declaredFields.associateBy { it.name }
                listOfNotNull(
                    "page @Min(0)".takeIf {
                        fields["page"]?.getAnnotation(Min::class.java)?.value !=
                            0L
                    },
                    "size @Min(1)".takeIf {
                        fields["size"]?.getAnnotation(Min::class.java)?.value !=
                            1L
                    },
                    "size @Max(100)".takeIf {
                        fields["size"]?.getAnnotation(Max::class.java)?.value !=
                            100L
                    },
                ).map { "${type.simpleName}.$it" }
            }
        check(violations, "size 상한을 두지 않으면 한 번에 무제한 조회가 가능합니다. 목록 쿼리 규칙대로 선언해 주세요")
    }

    private fun Annotation.leaksDefaultMessage(): Boolean =
        when (this) {
            is PatternConstraint -> message == DEFAULT_PATTERN_MESSAGE
            is Size -> max == Int.MAX_VALUE && message == DEFAULT_SIZE_MESSAGE
            else -> false
        }

    private companion object {
        val DEFAULT_PATTERN_MESSAGE =
            PatternConstraint::class.java
                .getMethod(
                    "message",
                ).defaultValue
        val DEFAULT_SIZE_MESSAGE = Size::class.java.getMethod("message").defaultValue
    }
}
