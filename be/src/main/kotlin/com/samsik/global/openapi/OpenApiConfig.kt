package com.samsik.global.openapi

import io.swagger.v3.core.jackson.ModelResolver
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.responses.ApiResponses
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springdoc.core.customizers.OperationCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.web.method.HandlerMethod

@Configuration
class OpenApiConfig {
    init {
        ModelResolver.enumsAsRef = true
    }

    @Bean
    fun openApi(): OpenAPI =
        OpenAPI()
            .info(
                Info()
                    .title("SAMSIK API")
                    .description(API_DESCRIPTION)
                    .version("v1"),
            ).components(
                Components().addSecuritySchemes(
                    BEARER_AUTH,
                    SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT"),
                ),
            ).addSecurityItem(SecurityRequirement().addList(BEARER_AUTH))

    @Bean
    fun specPostProcessor(): OpenApiCustomizer =
        OpenApiCustomizer { openApi ->
            openApi.servers = null
            val components = openApi.components ?: Components().also { openApi.components = it }
            val schemas =
                components.schemas
                    ?: linkedMapOf<String, Schema<*>>().also { components.schemas = it }
            schemas.putAll(CommonSchemas.all())
            ResponseRequiredMarker.mark(openApi)
        }

    @Bean
    fun domainTags(): OperationCustomizer =
        OperationCustomizer { operation, handlerMethod ->
            domainTag(handlerMethod.beanType.packageName)?.let { operation.tags = listOf(it) }
            operation
        }

    @Bean
    fun commonErrorResponses(): OperationCustomizer =
        OperationCustomizer { operation, handlerMethod ->
            val hasInput = operation.requestBody != null || !operation.parameters.isNullOrEmpty()
            val responses = operation.responses ?: ApiResponses().also { operation.responses = it }
            if (hasInput && !responses.containsKey("400")) {
                responses.addApiResponse("400", CommonSchemas.errorResponseOf("입력값 오류"))
            }
            if (!isPublic(handlerMethod) && !responses.containsKey("401")) {
                responses.addApiResponse("401", CommonSchemas.errorResponseOf("인증 필요"))
            }
            if (!responses.containsKey("403")) {
                responses.addApiResponse("403", CommonSchemas.errorResponseOf("권한 없음"))
            }
            if (!responses.containsKey("500")) {
                responses.addApiResponse("500", CommonSchemas.errorResponseOf("서버 오류"))
            }
            responses.values.forEach {
                it.addHeaderObject(
                    REQUEST_ID_HEADER,
                    CommonSchemas.requestIdHeader(),
                )
            }
            operation
        }
}

private const val REQUEST_ID_HEADER = "X-Request-Id"
private const val API_DESCRIPTION =
    "삼식이 백엔드 API. 인증은 Authorization: Bearer 헤더의 Access Token을 쓰고, " +
        "오류는 RFC 9457 Problem Details 형식이며 code로 구분한다."
private const val BEARER_AUTH = "bearerAuth"

/** 빈 @SecurityRequirements를 메서드나 클래스에 붙인 API는 인증 없이 부르므로 공통 401을 붙이지 않는다. */
private fun isPublic(handlerMethod: HandlerMethod): Boolean {
    val declared =
        handlerMethod.getMethodAnnotation(SecurityRequirements::class.java)
            ?: AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.beanType,
                SecurityRequirements::class.java,
            )
    return declared != null && declared.value.isEmpty()
}

internal fun domainTag(packageName: String): String? {
    val segments = packageName.split('.')
    val index = segments.indexOf("domain")
    return segments.getOrNull(index + 1)?.takeIf { index >= 0 }
}
