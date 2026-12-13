# syntax=docker/dockerfile:1
# BE 실행 이미지. 빌드 컨텍스트는 be/ 이다. 실행 계약(포트·환경변수·헬스체크)은 README의 "컨테이너" 절을 따른다.
# 베이스 이미지는 태그와 멀티 아키텍처 digest로 고정한다. 올릴 때는 태그와 digest를 함께 바꾼다.
#   docker buildx imagetools inspect eclipse-temurin:25-jdk-noble

ARG JDK_IMAGE=eclipse-temurin:25-jdk-noble@sha256:e1a6ad3d4280bd8c0e501c240b51c85534caf2322a2ae9156fc64ed263f3892f
ARG JRE_IMAGE=eclipse-temurin:25-jre-noble@sha256:22979b66470fe2b26bfe2716793388ddcc131cc6965772f1d0383c8154138fdd

# 1) 빌드: bootJar만 만든다. 테스트·포맷 검사는 CI(be-ci)가 맡는다.
FROM --platform=$BUILDPLATFORM ${JDK_IMAGE} AS build
WORKDIR /workspace

# 의존성 캐시가 소스 변경에 깨지지 않도록 Gradle 설정을 먼저 복사한다.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew dependencies --no-daemon -q > /dev/null

COPY src ./src
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew bootJar --no-daemon -q \
 && cp "$(find build/libs -name '*.jar' ! -name '*-plain.jar')" app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# 2) 실행: JRE만 담고 root가 아닌 사용자로 실행한다.
FROM ${JRE_IMAGE}
WORKDIR /app

RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app

# 자주 바뀌지 않는 레이어부터 복사해 이미지 레이어 캐시를 살린다.
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
COPY --chmod=0755 docker/healthcheck.sh /app/healthcheck.sh

USER 10001:10001
EXPOSE 8080

# 컨테이너 메모리 한도 기준으로 힙을 잡는다. 바꿀 때는 JAVA_TOOL_OPTIONS를 덮어쓴다.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

# 로컬 docker run용. ECS는 이 설정을 쓰지 않고 Task Definition의 healthCheck를 쓴다.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=3 CMD ["/app/healthcheck.sh"]

# exec 형식이라 java가 PID 1로 SIGTERM을 직접 받아 graceful shutdown 한다.
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
