package com.samsik.global.openapi

import io.swagger.v3.oas.models.headers.Header
import io.swagger.v3.oas.models.media.ArraySchema
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.IntegerSchema
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.oas.models.media.ObjectSchema
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.responses.ApiResponse

internal object CommonSchemas {
    const val ERROR_RESPONSE = "ErrorResponse"
    const val FIELD_ERROR = "FieldError"
    private const val PROBLEM_JSON = "application/problem+json"

    fun all(): Map<String, Schema<*>> =
        mapOf(
            FIELD_ERROR to fieldError(),
            ERROR_RESPONSE to errorResponse(),
        )

    fun errorResponseOf(description: String): ApiResponse =
        ApiResponse().description(description).content(
            Content().addMediaType(PROBLEM_JSON, MediaType().schema(ref(ERROR_RESPONSE))),
        )

    fun requestIdHeader(): Header =
        Header()
            .description("요청 ID. 문의나 로그 조회 시 함께 전달한다.")
            .schema(StringSchema())

    private fun ref(name: String): Schema<*> = Schema<Any>().`$ref`("#/components/schemas/$name")

    private fun fieldError(): Schema<*> =
        ObjectSchema()
            .addProperty("field", StringSchema().description("점 표기 경로 (items.0.name)"))
            .addProperty("code", StringSchema().description("제약 이름 또는 Required 등"))
            .addProperty("message", StringSchema())
            .required(listOf("field", "code", "message"))

    private fun errorResponse(): Schema<*> =
        ObjectSchema()
            .description("RFC 9457 Problem Details")
            .addProperty("status", IntegerSchema().description("HTTP 상태 코드"))
            .addProperty("title", StringSchema().description("HTTP 상태 문구"))
            .addProperty("detail", StringSchema().description("화면에 그대로 보여 줘도 되는 안내 문구"))
            .addProperty("instance", StringSchema().description("요청 경로"))
            .addProperty("code", StringSchema().description("오류 분기 기준이 되는 업무 오류 코드"))
            .addProperty(
                "fieldErrors",
                ArraySchema()
                    .items(ref(FIELD_ERROR))
                    .description("code가 VALIDATION_FAILED인 응답에만 있다. 입력 필드를 특정할 수 없으면 빈 배열"),
            ).required(listOf("status", "title", "detail", "instance", "code"))
}
