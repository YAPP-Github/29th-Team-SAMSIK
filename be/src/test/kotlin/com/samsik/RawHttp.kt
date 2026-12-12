package com.samsik

import java.net.InetSocketAddress
import java.net.Socket

internal data class RawResponse(
    val status: Int,
    val headers: Map<String, String>,
    val body: String,
) {
    val contentType: String? get() = headers["content-type"]
}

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
            runCatching { socket.getInputStream().readAllBytes() }.getOrDefault(ByteArray(0))
        }

    fun exchange(request: String): RawResponse = parse(send(request))

    fun request(
        method: String,
        path: String,
        vararg headers: String,
    ): String =
        buildString {
            append("$method $path HTTP/1.1\r\nHost: x\r\n")
            headers.forEach { append("$it\r\n") }
            append("Connection: close\r\n\r\n")
        }

    private fun parse(bytes: ByteArray): RawResponse {
        val text = bytes.toString(Charsets.ISO_8859_1)
        val lines = text.substringBefore("\r\n\r\n").split("\r\n")
        val headers =
            lines
                .drop(1)
                .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val rawBody = text.substringAfter("\r\n\r\n", "")
        val body =
            if (headers["transfer-encoding"] == "chunked") {
                rawBody.lines().drop(1).first()
            } else {
                rawBody
            }
        return RawResponse(
            lines.first().split(" ")[1].toInt(),
            headers,
            body.toByteArray(Charsets.ISO_8859_1).toString(Charsets.UTF_8),
        )
    }
}

private const val READ_TIMEOUT_MILLIS = 8000
