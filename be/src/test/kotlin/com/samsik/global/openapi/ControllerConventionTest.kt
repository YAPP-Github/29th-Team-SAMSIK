package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.core.DefaultParameterNameDiscoverer
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import kotlin.test.assertTrue

@SpringBootTest(properties = ["spring.profiles.active="])
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ControllerConventionTest(
    @Autowired private val handlerMappings: List<RequestMappingHandlerMapping>,
) {
    private val path = Regex("^(/([a-z0-9]+(-[a-z0-9]+)*|\\{[a-zA-Z0-9]+\\}))+$")
    private val versioned = Regex("^/(api|v[0-9]+)(/|$)")

    private val handlers =
        handlerMappings
            .flatMap { it.handlerMethods.entries }
            .filter {
                it.value.beanType.packageName
                    .startsWith("com.samsik") &&
                    !ErrorController::class.java.isAssignableFrom(it.value.beanType)
            }

    @Test
    fun `핸들러 파라미터 이름은 항상 해석되어 검증 오류 경로에 쓸 수 있다`() {
        val discoverer = DefaultParameterNameDiscoverer()
        val violations =
            handlers.flatMap { (_, handler) ->
                handler.methodParameters
                    .onEach { it.initParameterNameDiscovery(discoverer) }
                    .filter { it.parameterName == null }
                    .map {
                        "${handler.beanType.simpleName}.${handler.method.name}#${it.parameterIndex}"
                    }
            }
        assertTrue(
            violations.isEmpty(),
            "파라미터 이름이 해석되지 않습니다(kotlin-reflect, -parameters 확인): $violations",
        )
    }

    @Test
    fun `HTTP 메서드는 GET과 POST만 쓴다`() {
        val violations =
            handlers
                .filter { (info, _) ->
                    val methods = info.methodsCondition.methods
                    methods.isEmpty() ||
                        !methods.all { it == RequestMethod.GET || it == RequestMethod.POST }
                }.map { (info, handler) -> "${handler.method.name} ${info.methodsCondition}" }
        assertTrue(violations.isEmpty(), "GET과 POST만 명시해서 써야 합니다: $violations")
    }

    @Test
    fun `경로는 소문자 kebab-case이고 api 접두어와 URL 버전을 쓰지 않는다`() {
        val violations =
            handlers
                .flatMap { (info, _) -> info.pathPatternsCondition?.patternValues.orEmpty() }
                .filter { versioned.containsMatchIn(it) || !path.matches(it) }
        assertTrue(violations.isEmpty(), "경로 규칙 위반: $violations")
    }

    @Test
    fun `응답 상태는 ResponseEntity가 아니라 ResponseStatus로 선언한다`() {
        val violations =
            handlers
                .filter { (_, handler) ->
                    ResponseEntity::class.java.isAssignableFrom(handler.method.returnType)
                }.map { (_, handler) -> "${handler.beanType.simpleName}.${handler.method.name}" }
        assertTrue(
            violations.isEmpty(),
            "ResponseEntity의 상태는 명세에 반영되지 않아 FE가 성공 응답을 오류로 처리합니다: $violations",
        )
    }

    @Test
    fun `파일 파트를 받는 핸들러는 consumes로 multipart form-data를 선언한다`() {
        val violations =
            handlers
                .filter { (info, handler) ->
                    handler.methodParameters.any {
                        it.hasParameterAnnotation(RequestPart::class.java) ||
                            MultipartFile::class.java.isAssignableFrom(it.parameterType)
                    } &&
                        MediaType.MULTIPART_FORM_DATA !in
                        info.consumesCondition.consumableMediaTypes
                }.map { (_, handler) -> "${handler.beanType.simpleName}.${handler.method.name}" }
        assertTrue(
            violations.isEmpty(),
            "consumes가 없으면 springdoc이 요청 본문을 application/json으로 내보내 FE 클라이언트가 깨집니다: $violations",
        )
    }
}
