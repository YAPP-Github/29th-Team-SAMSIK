package com.samsik.global.exception

import org.apache.catalina.Context
import org.apache.catalina.connector.Request
import org.apache.catalina.connector.Response
import org.apache.catalina.core.StandardHost
import org.apache.catalina.valves.ErrorReportValve
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory
import org.springframework.boot.web.server.WebServerFactoryCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.json.ProblemDetailJacksonMixin
import tools.jackson.databind.json.JsonMapper
import java.io.IOException

@Configuration
class TomcatErrorReportConfig {
    @Bean
    fun errorReportValveCustomizer() =
        WebServerFactoryCustomizer<TomcatServletWebServerFactory> { factory ->
            factory.addContextCustomizers(
                { context: Context ->
                    (context.parent as? StandardHost)?.errorReportValveClass =
                        ProblemErrorReportValve::class.java.name
                },
            )
        }
}

class ProblemErrorReportValve : ErrorReportValve() {
    override fun report(
        request: Request,
        response: Response,
        throwable: Throwable?,
    ) {
        val status = response.status
        if (status < HTTP_ERROR_MIN || response.contentWritten > 0) return
        if (!response.setErrorReported()) return
        val body = containerProblem(status, request.requestURI)
        try {
            response.contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
            response.characterEncoding = Charsets.UTF_8.name()
            response.reporter?.let {
                it.write(MAPPER.writeValueAsString(body))
                response.finishResponse()
            }
        } catch (_: IOException) {
        } catch (_: IllegalStateException) {
        }
    }

    private companion object {
        const val HTTP_ERROR_MIN = 400
        val MAPPER: JsonMapper =
            JsonMapper
                .builder()
                .addMixIn(ProblemDetail::class.java, ProblemDetailJacksonMixin::class.java)
                .build()
    }
}
