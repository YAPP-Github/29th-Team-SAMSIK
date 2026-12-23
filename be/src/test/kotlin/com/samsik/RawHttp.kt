package com.samsik

import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketException

internal data class RawResponse(
    val status: Int,
    val headers: Map<String, String>,
    val body: String,
) {
    val contentType: String? get() = headers["content-type"]
}

internal fun httpRequest(
    method: String,
    path: String,
    vararg headers: String,
): String =
    buildString {
        append("$method $path HTTP/1.1\r\n")
        if (headers.none { it.startsWith("Host:") }) append("Host: x\r\n")
        headers.forEach { append("$it\r\n") }
        append("Connection: close\r\n\r\n")
    }

/** MockMvc가 재현하지 못하는 Tomcat 수준 동작을 소켓으로 직접 확인한다. */
internal class RawHttp(
    private val port: Int,
) {
    fun send(request: String): ByteArray =
        Socket().use { socket ->
            socket.soTimeout = READ_TIMEOUT_MILLIS
            socket.connect(InetSocketAddress("localhost", port))
            socket.getOutputStream().apply {
                write(request.toByteArray(Charsets.ISO_8859_1))
                flush()
            }
            try {
                socket.getInputStream().readAllBytes()
            } catch (_: SocketException) {
                ByteArray(0)
            }
        }

    fun exchange(request: String): RawResponse {
        val text = send(request).toString(Charsets.ISO_8859_1)
        val lines = text.substringBefore("\r\n\r\n").split("\r\n")
        val headers =
            lines.drop(1).associate {
                it.substringBefore(':').lowercase() to
                    it.substringAfter(':').trim()
            }
        val rawBody = text.substringAfter("\r\n\r\n", "")
        val body =
            if (headers["transfer-encoding"] == "chunked") rawBody.lines()[1] else rawBody
        val utf8 = body.toByteArray(Charsets.ISO_8859_1).toString(Charsets.UTF_8)
        return RawResponse(lines.first().split(" ")[1].toInt(), headers, utf8)
    }
}

private const val READ_TIMEOUT_MILLIS = 8000
