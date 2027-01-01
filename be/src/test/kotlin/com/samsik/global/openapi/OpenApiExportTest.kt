package com.samsik.global.openapi

import com.samsik.TestcontainersConfiguration
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import java.io.File

@Tag("export")
@SpringBootTest(
    properties = [
        "spring.profiles.active=",
        "app.auth.jwt.secret=test-jwt-secret-0123456789abcdef0123456789",
        "springdoc.api-docs.enabled=true",
        "springdoc.api-docs.version=openapi_3_1",
        "springdoc.packages-to-exclude=com.samsik.fixture",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiExportTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val handlerMappings: List<RequestMappingHandlerMapping>,
) {
    @Test
    fun `OpenAPI 명세를 파일로 생성한다`() {
        val output = System.getProperty("openapi.output") ?: error("openapi.output 속성이 없습니다.")
        val strayControllers =
            handlerMappings
                .flatMap { it.handlerMethods.values }
                .map { it.beanType }
                .filter { type ->
                    val location =
                        type.protectionDomain.codeSource
                            ?.location
                            ?.path
                            .orEmpty()
                    location.contains("/classes/kotlin/test/") &&
                        type.packageName != "com.samsik.fixture"
                }.map { it.name }
                .distinct()
        check(strayControllers.isEmpty()) {
            "테스트 전용 컨트롤러는 com.samsik.fixture 패키지에 두어야 명세에서 제외됩니다: $strayControllers"
        }

        val yaml =
            mockMvc
                .get("/v3/api-docs.yaml")
                .andExpect { status { isOk() } }
                .andReturn()
                .response
                .contentAsByteArray
                .toString(Charsets.UTF_8)
        check(yaml.startsWith("openapi: 3.")) { "OpenAPI 명세가 아닙니다: ${yaml.take(80)}" }

        check(!Regex("(?m)^servers:").containsMatchIn(yaml)) {
            "명세에 서버 주소가 들어갔습니다. 배포 환경마다 달라지는 값이라 FE 클라이언트가 잘못된 주소를 씁니다."
        }

        val duplicated =
            Regex("(?m)^\\s+operationId: (\\S+_\\d+)$")
                .findAll(yaml)
                .map { it.groupValues[1] }
                .toList()
        check(duplicated.isEmpty()) { "operationId가 중복되었습니다. 메서드 이름을 고유하게 지어 주세요: $duplicated" }

        File(output).apply { parentFile.mkdirs() }.writeText(yaml)
    }
}
