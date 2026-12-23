package com.samsik.global.openapi

import io.swagger.v3.core.jackson.ModelResolver
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.responses.ApiResponses
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springdoc.core.customizers.OperationCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {
    init {
        ModelResolver.enumsAsRef = true
    }

    @Bean
    fun openApi(): OpenAPI = OpenAPI().info(Info().title("SAMSIK API").version("v1"))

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
        OperationCustomizer { operation, _ ->
            val hasInput = operation.requestBody != null || !operation.parameters.isNullOrEmpty()
            val responses = operation.responses ?: ApiResponses().also { operation.responses = it }
            if (hasInput && !responses.containsKey("400")) {
                responses.addApiResponse("400", CommonSchemas.errorResponseOf("입력값 오류"))
            }
            if (!responses.containsKey("401")) {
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

internal fun domainTag(packageName: String): String? {
    val segments = packageName.split('.')
    val index = segments.indexOf("domain")
    return segments.getOrNull(index + 1)?.takeIf { index >= 0 }
}
