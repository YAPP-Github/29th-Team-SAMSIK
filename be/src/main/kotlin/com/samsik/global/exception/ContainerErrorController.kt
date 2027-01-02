package com.samsik.global.exception

import com.samsik.global.monitoring.reportServerError
import jakarta.servlet.RequestDispatcher
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.RequestMapping
import tools.jackson.databind.json.JsonMapper

@Controller
class ContainerErrorController(
    private val jsonMapper: JsonMapper,
) : ErrorController {
    private val log = LoggerFactory.getLogger(javaClass)

    @RequestMapping("/error")
    fun error(
        request: HttpServletRequest,
        response: HttpServletResponse,
    ) {
        if (response.isCommitted) return
        val status =
            when (
                val attribute =
                    request.getAttribute(
                        RequestDispatcher.ERROR_STATUS_CODE,
                    ) as? Int
            ) {
                null -> 404
                in HTTP_ERROR_RANGE -> attribute
                else -> 500
            }
        val requestUri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) as? String
        if (status >= 500) {
            val cause = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) as? Throwable
            log.error("컨테이너 수준 오류: status={}, uri={}", status, requestUri, cause)
            val code = frameworkCode(status)
            if (cause != null) reportServerError(cause, code) else reportServerError(code)
        }
        response.writeProblem(jsonMapper, containerProblem(status, requestUri))
    }
}

private val HTTP_ERROR_RANGE = 400..599
