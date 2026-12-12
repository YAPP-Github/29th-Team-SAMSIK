package com.samsik.global.security

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import java.net.Socket
import kotlin.test.assertEquals

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["spring.profiles.active=", "app.cors.allowed-origins=https://app.example.com"],
)
@Import(TestcontainersConfiguration::class)
class ForwardedHeadersTest(
    @LocalServerPort private val port: Int,
) {
    private fun statusOf(vararg headers: String): Int =
        Socket("localhost", port).use { socket ->
            val request =
                (
                    listOf(
                        "POST /secured/member HTTP/1.1",
                        "Connection: close",
                        "Content-Length: 0",
                    ) +
                        headers
                ).joinToString("\r\n", postfix = "\r\n\r\n")
            socket.getOutputStream().write(request.toByteArray())
            socket.getOutputStream().flush()
            socket
                .getInputStream()
                .bufferedReader()
                .readLine()
                .split(" ")[1]
                .toInt()
        }

    @Test
    fun `TLS를 종단하는 ALB 뒤에서 같은 출처 POST가 CORS로 거절되지 않는다`() {
        val status =
            statusOf(
                "Host: api.example.com",
                "X-Forwarded-Proto: https",
                "Origin: https://api.example.com",
            )
        assertEquals(401, status)
    }

    @Test
    fun `허용 목록에 없는 다른 출처는 여전히 거절된다`() {
        val status =
            statusOf(
                "Host: api.example.com",
                "X-Forwarded-Proto: https",
                "Origin: https://evil.example.com",
            )
        assertEquals(403, status)
    }
}
