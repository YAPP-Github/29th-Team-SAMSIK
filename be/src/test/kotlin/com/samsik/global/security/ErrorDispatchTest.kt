package com.samsik.global.security

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["spring.profiles.active="],
)
@Import(TestcontainersConfiguration::class)
class ErrorDispatchTest(
    @LocalServerPort private val port: Int,
) {
    private fun get(path: String): HttpResponse<String> =
        HttpClient
            .newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )

    @Test
    fun `sendError로 시작한 ERROR 디스패치는 401로 덮이지 않고 원래 상태를 유지한다`() {
        assertEquals(503, get("/examples/send-error").statusCode())
    }

    @Test
    fun `error 경로를 직접 호출하면 인증이 필요하다`() {
        assertEquals(401, get("/error").statusCode())
    }
}
