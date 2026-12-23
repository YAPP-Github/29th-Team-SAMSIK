package com.samsik.global.web

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.cfg.CoercionAction
import tools.jackson.databind.cfg.CoercionInputShape
import tools.jackson.databind.type.LogicalType

@Configuration
class JacksonConfig {
    @Bean
    fun strictScalarCoercion() =
        JsonMapperBuilderCustomizer { builder ->
            builder.withCoercionConfig(LogicalType.Textual) {
                it
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail)
            }
            listOf(
                LogicalType.OtherScalar,
                LogicalType.Integer,
                LogicalType.Float,
                LogicalType.Boolean,
            ).forEach { type ->
                builder.withCoercionConfig(type) {
                    it.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail)
                }
            }
        }
}
