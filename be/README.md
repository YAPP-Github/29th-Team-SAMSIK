# BE

Kotlin + Spring Boot 싱글 모듈 앱이다. 브랜치, 커밋, PR 같은 저장소 공통 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다.

BE 전용 스킬은 `be/.claude/skills/`에 둔다.

## 스택

Kotlin 2.4 · Spring Boot 4.2 · Java 25 · Gradle 9.9 · PostgreSQL 18 · Flyway · Spotless(ktlint)

- 버전은 Spring Boot BOM이 관리하는 것을 따른다. Kotlin은 BOM과 같은 버전으로 맞춘다.
- 패키지는 `com.samsik`이다. 도메인 코드는 `com.samsik.domain.<도메인>`에 두고, 도메인 이름은 명세의 도메인을 따른다(FE의 `domains/<도메인>`과 같다).

## 준비

- JDK 25 (Temurin). [mise](https://mise.jdx.dev)를 쓰면 `be/`에서 `mise install`로 `mise.toml`의 JDK가 설치된다. mise는 필수가 아니고, 같은 JDK를 직접 설치해도 된다.
- IntelliJ는 Project SDK와 Gradle JVM을 같은 JDK 25로 맞춘다.
- Docker (로컬 DB와 테스트용 Testcontainers)

## 실행

앱은 IDE나 Gradle로 직접 실행하고, DB만 컨테이너로 띄운다.

접속 정보는 저장소에 두지 않는다. `be/.env`(Git 추적 안 함)에 각자 값을 적는다. `compose.yaml`이 자동으로 읽고, `local` 프로파일은 `spring.config.import`로 `be/.env`를 읽는다.

```bash
# be/.env
DB_URL=jdbc:postgresql://localhost:5432/<DB 이름>
DB_USERNAME=<사용자>
DB_PASSWORD=<비밀번호>
```

```bash
docker compose up -d                       # 로컬 PostgreSQL (.env를 자동으로 읽는다)
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
curl localhost:8080/actuator/health
```

- `.env`는 `KEY=value` 한 줄씩만 쓴다(`export`나 따옴표 없이). 파일은 실행 위치 기준이라 `be/`에서 실행한다. IntelliJ는 실행 설정의 작업 디렉터리를 `be/`로 맞춘다.
- `local` 외 프로파일(`dev`, `prod`)은 `.env`를 읽지 않는다. 환경변수로 주입한다.
- `compose.yaml`의 DB 이름은 `samsik`이다. `DB_URL`의 DB 이름을 맞춘다.
- 호스트 포트가 겹치면 `DB_PORT=15432 docker compose up -d`로 바꾸고 `DB_URL`의 포트도 같게 한다.

## 환경변수

| 이름 | 설명 | 기본값 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local`, `dev`, `prod` (DEV를 DB 없이 띄울 때 `dev,nodb`) | 없음 |
| `DB_URL` | JDBC URL | 없음 |
| `DB_USERNAME` | DB 사용자 | 없음 |
| `DB_PASSWORD` | DB 비밀번호 | 없음 |
| `SERVER_PORT` | 서버 포트 | `8080` |
| `DB_PORT` | `compose.yaml`의 호스트 포트 | `5432` |

모든 프로파일에서 `DB_*`는 기본값이 없다. 값을 주입하지 않으면 기동에 실패한다. 예외는 `dev,nodb` 조합이다.

`.env.example`을 복사해 `.env`를 만든다: `cp .env.example .env`

## 컨테이너

배포 이미지는 `be/Dockerfile`로 만든다. 인프라(ECS)와 앱 사이의 실행 계약은 아래와 같다. 바꿀 때는 Task Definition과 함께 바꾼다.

| 항목 | 값 |
|---|---|
| 빌드 컨텍스트 | `be/` (`docker build be/`) |
| CPU 아키텍처 | `linux/arm64` (DEV EC2 `t4g`). 다른 아키텍처는 `--platform`으로 빌드한다 |
| 베이스 이미지 | 빌드 `eclipse-temurin:25-jdk-noble`, 실행 `eclipse-temurin:25-jre-noble` (digest 고정) |
| 실행 사용자 | `app` (UID·GID `10001`, root 아님) |
| 포트 | `8080/tcp` (`SERVER_PORT`로 변경) |
| 환경변수 | 위 표와 같다. `dev`·`prod`는 `DB_*`를 반드시 주입한다. 비밀값은 Parameter Store에서 주입한다 |
| JVM 옵션 | 기본 `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError`. 바꿀 때는 이 변수를 덮어쓴다 |
| 헬스체크 | `GET /actuator/health` → `200`, `{"status":"UP"}`. 상세 정보는 노출하지 않는다 |
| 헬스체크 명령 | `["CMD", "/app/healthcheck.sh"]` (이미지에 curl이 없다) |
| 종료 | SIGTERM을 받으면 graceful shutdown, 최대 20초. ECS `stopTimeout`은 30초 이상으로 둔다 |
| 테스트 | 이미지 빌드는 테스트를 돌리지 않는다. 테스트는 CI가 맡는다 |

```bash
docker build --platform linux/arm64 -t samsik-be:local .

# DB 없이 확인 (임시 nodb 프로파일)
docker run --rm -p 8080:8080 -e SPRING_PROFILES_ACTIVE=dev,nodb samsik-be:local

# 로컬 PostgreSQL에 붙여 확인 (docker compose up -d 뒤, .env 값을 넘긴다)
docker run --rm -p 8080:8080 --env-file .env -e SPRING_PROFILES_ACTIVE=dev \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/samsik samsik-be:local

curl localhost:8080/actuator/health
```

- `nodb`는 `application.yaml`의 `dev & nodb` 문서로 DB 자동 설정을 끈다. `dev`와 함께 켤 때만 적용되고 `prod,nodb`나 `nodb` 단독은 DB 없이 뜨지 않는다. JPA 엔티티나 리포지토리가 생기면 이 조합으로도 뜨지 않는다. DEV DB가 준비되면 이 문서를 지운다.
- 베이스 이미지를 올릴 때는 `docker buildx imagetools inspect <이미지:태그>`로 digest를 확인해 Dockerfile의 태그와 digest를 함께 바꾼다.

## 검증

```bash
./gradlew spotlessApply   # 포맷 적용
./gradlew spotlessCheck   # 포맷 확인
./gradlew build           # 컴파일 + 테스트 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL을 띄운다. Docker가 켜져 있어야 한다.
- DB 스키마는 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 바꾼다. Hibernate는 `validate`만 한다.
