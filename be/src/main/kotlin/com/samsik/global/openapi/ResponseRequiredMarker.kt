package com.samsik.global.openapi

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.media.Schema

internal object ResponseRequiredMarker {
    fun mark(openApi: OpenAPI) {
        val schemas = openApi.components?.schemas ?: return
        val requestSide = reachable(openApi, requestRoots(openApi))
        val responseOnly = reachable(openApi, responseRoots(openApi)) - requestSide
        responseOnly
            .mapNotNull { schemas[it] }
            .forEach { schema ->
                val properties = schema.properties ?: return@forEach
                schema.required = properties.keys.toList()
            }
    }

    private fun operations(openApi: OpenAPI): List<Operation> =
        openApi.paths?.values.orEmpty().flatMap {
            it.readOperations()
        }

    private fun responseRoots(openApi: OpenAPI): List<Schema<*>> =
        operations(openApi).flatMap { operation ->
            operation.responses
                .orEmpty()
                .filterKeys { it.startsWith("2") }
                .values
                .flatMap { response ->
                    response.content
                        ?.values
                        .orEmpty()
                        .mapNotNull { it.schema }
                }
        }

    private fun requestRoots(openApi: OpenAPI): List<Schema<*>> =
        operations(openApi).flatMap { operation ->
            val body =
                operation.requestBody
                    ?.content
                    ?.values
                    .orEmpty()
                    .mapNotNull { it.schema }
            body + operation.parameters.orEmpty().mapNotNull { it.schema }
        }

    private fun reachable(
        openApi: OpenAPI,
        roots: List<Schema<*>>,
    ): Set<String> {
        val schemas = openApi.components?.schemas ?: return emptySet()
        val visited = linkedSetOf<String>()

        fun walk(schema: Schema<*>?) {
            if (schema == null) return
            schema.`$ref`?.substringAfterLast('/')?.let { name ->
                if (visited.add(name)) walk(schemas[name])
            }
            walk(schema.items)
            schema.properties?.values?.forEach { walk(it) }
            listOfNotNull(schema.allOf, schema.anyOf, schema.oneOf).flatten().forEach { walk(it) }
            walk(schema.additionalProperties as? Schema<*>)
        }
        roots.forEach { walk(it) }
        return visited
    }
}
