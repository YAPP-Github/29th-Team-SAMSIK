package com.samsik.global.exception

data class FieldErrorDetail(
    val field: String,
    val code: String,
    val message: String,
)
