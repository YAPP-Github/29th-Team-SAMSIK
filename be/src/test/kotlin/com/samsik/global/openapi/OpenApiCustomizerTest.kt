package com.samsik.global.openapi

import com.samsik.domain.sample.SampleHandler
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.PathItem
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.MapSchema
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.oas.models.media.ObjectSchema
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.parameters.Parameter
import io.swagger.v3.oas.models.parameters.RequestBody
import io.swagger.v3.oas.models.responses.ApiResponse
import io.swagger.v3.oas.models.responses.ApiResponses
import org.junit.jupiter.api.Named.named
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.web.method.HandlerMethod
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun ref(name: String = "Child"): Schema<*> =
    Schema<Any>().`$ref`("#/components/schemas/$name")

private fun content(schema: Schema<*>) =
    Content().addMediaType("application/json", MediaType().schema(schema))

private fun responding(
    status: String,
    schema: Schema<*>,
) = Operation().responses(
    ApiResponses().addApiResponse(status, ApiResponse().content(content(schema))),
)

class OpenApiCustomizerTest {
    private fun marked(
        operation: Operation,
        holder: Schema<*> = ref(),
    ): Map<String, Schema<*>> {
        val child = ObjectSchema().addProperty("a", StringSchema()).addProperty("b", StringSchema())
        val parent = ObjectSchema().addProperty("holder", holder)
        val spec =
            OpenAPI()
                .components(Components().addSchemas("Parent", parent).addSchemas("Child", child))
                .path("/x", PathItem().get(operation))
        ResponseRequiredMarker.mark(spec)
        return spec.components.schemas
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("referenceShapes")
    fun `응답에서만 닿는 스키마는 참조 방식과 무관하게 모든 필드가 필수다`(holder: Schema<*>) {
        val schemas = marked(responding("200", ref("Parent")), holder)
        assertEquals(listOf("holder"), schemas["Parent"]?.required)
        assertEquals(listOf("a", "b"), schemas["Child"]?.required)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nonResponseOnly")
    fun `요청에도 쓰이거나 오류 응답에만 쓰이는 스키마는 필수를 강제하지 않는다`(operation: Operation) {
        assertNull(marked(operation)["Child"]?.required)
    }

    private fun customized(operation: Operation): Operation =
        OpenApiConfig()
            .commonErrorResponses()
            .customize(operation, HandlerMethod(this, javaClass.getMethod("hashCode")))

    @ParameterizedTest(name = "본문 {0}, 쿼리 {1} -> 400 {2}")
    @CsvSource("false,false,false", "true,false,true", "false,true,true")
    fun `400은 입력이 있는 operation에만 붙고 401과 403과 500은 항상 붙는다`(
        body: Boolean,
        query: Boolean,
        expects400: Boolean,
    ) {
        val operation =
            Operation().apply {
                if (body) requestBody = RequestBody()
                if (query) parameters = listOf(Parameter().name("keyword").schema(StringSchema()))
            }
        val responses = customized(operation).responses
        assertEquals(expects400, responses.containsKey("400"))
        assertTrue(
            listOf("401", "403", "500").all { responses.containsKey(it) },
            "${responses.keys}",
        )
    }

    @Test
    fun `직접 선언한 오류 응답은 덮어쓰지 않고 모든 응답에 요청 ID 헤더를 선언한다`() {
        val declared = listOf("400", "401", "403", "409", "500")
        val responses = ApiResponses()
        declared.forEach { responses.addApiResponse(it, ApiResponse().description("직접 선언 $it")) }
        val result =
            customized(
                Operation().requestBody(RequestBody()).responses(responses),
            ).responses
        assertEquals(declared.toSet(), result.keys)
        result.forEach { (status, response) ->
            assertEquals("직접 선언 $status", response.description)
            assertTrue(response.headers?.containsKey("X-Request-Id") == true, status)
        }
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "app.domain.member.controller,member",
        "app.domain.order,order",
        "app.global.openapi,",
        "com.samsik.domain,",
    )
    fun `domain 패키지 바로 아래 이름을 태그로 쓰고 그 밖은 기본 태그를 유지한다`(
        packageName: String,
        tag: String?,
    ) {
        assertEquals(tag, domainTag(packageName))
    }

    @Test
    fun `도메인 패키지의 핸들러 operation만 도메인 이름 태그를 가진다`() {
        fun tagsOf(handler: Any) =
            OpenApiConfig()
                .domainTags()
                .customize(
                    Operation().tags(listOf("default")),
                    HandlerMethod(handler, handler.javaClass.getMethod("hashCode")),
                ).tags
        assertEquals(listOf("sample"), tagsOf(SampleHandler()))
        assertEquals(listOf("default"), tagsOf(this))
    }

    companion object {
        @JvmStatic
        fun referenceShapes(): Stream<Arguments> =
            Stream.of(
                arguments(named("프로퍼티", ref())),
                arguments(named("배열 원소", ArraySchema().items(ref()))),
                arguments(named("맵 값", MapSchema().additionalProperties(ref()))),
                arguments(named("allOf", Schema<Any>().addAllOfItem(ref()))),
                arguments(named("oneOf", Schema<Any>().addOneOfItem(ref()))),
                arguments(named("anyOf", Schema<Any>().addAnyOfItem(ref()))),
            )

        @JvmStatic
        fun nonResponseOnly(): Stream<Arguments> =
            Stream.of(
                arguments(
                    named(
                        "요청 본문",
                        responding("200", ref()).requestBody(RequestBody().content(content(ref()))),
                    ),
                ),
                arguments(
                    named(
                        "쿼리 파라미터",
                        responding(
                            "200",
                            ref(),
                        ).addParametersItem(Parameter().name("q").schema(ref())),
                    ),
                ),
                arguments(named("오류 응답만", responding("400", ref()))),
            )
    }
}
