# BE

Kotlin + Spring Boot 싱글 모듈 앱

- 저장소 공통 규칙(브랜치, 커밋, PR): 루트 [AGENTS.md](../AGENTS.md)
- 코드 작성 규칙: [AGENTS.md](AGENTS.md)
- BE 전용 스킬: `be/.claude/skills/`

## 스택

- 언어, 런타임: Kotlin 2.4, Java 25
- 프레임워크: Spring Boot 4.2
- 빌드, 포맷: Gradle 9.9, Spotless(ktlint)
- DB: PostgreSQL 18, Flyway

- 버전은 Spring Boot BOM 관리값 기준, Kotlin은 BOM과 동일 버전
- 패키지 `com.samsik`, 도메인 코드는 `com.samsik.domain.<도메인>`
  - 도메인 이름은 명세 기준, FE의 `domains/<도메인>`과 동일

## 준비

- JDK 25(Temurin)
  - [mise](https://mise.jdx.dev) 사용 시 `be/`에서 `mise install`로 `mise.toml`의 JDK 설치
  - mise 선택 사항, 동일 JDK 직접 설치 허용
- IntelliJ: Project SDK와 Gradle JVM을 JDK 25로 통일
- Docker: 로컬 DB와 테스트용 Testcontainers

## 실행

앱은 IDE나 Gradle로 직접 실행, DB만 컨테이너로 실행

접속 정보는 저장소에 두지 않고 `be/.env`(Git 추적 안 함)에 각자 작성

- `compose.yaml`: 자동 로드
- `local` 프로파일: `spring.config.import`로 `be/.env` 로드

```bash
# be/.env
DB_URL=jdbc:postgresql://localhost:5432/<DB 이름>
DB_USERNAME=<사용자>
DB_PASSWORD=<비밀번호>
```

```bash
docker compose up -d                       # 로컬 PostgreSQL (.env 자동 로드)
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
curl localhost:8080/actuator/health
```

- `.env` 작성 규칙
  - `KEY=value` 한 줄씩, `export`와 따옴표 미사용
  - 실행 위치 기준 파일이라 `be/`에서 실행
  - IntelliJ는 실행 설정의 작업 디렉터리를 `be/`로 지정
- `local` 외 프로파일(`dev`, `prod`)은 `.env` 미로드, 환경변수로 주입
- `compose.yaml`의 DB 이름 `samsik`, `DB_URL`의 DB 이름과 동일하게 지정
- 호스트 포트 충돌 시 `DB_PORT=15432 docker compose up -d`로 변경, `DB_URL` 포트도 동일하게 변경

## 환경변수

| 이름 | 설명 | 기본값 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local`, `dev`, `prod` (DEV를 DB 없이 띄울 때 `dev,nodb`) | 미설정 |
| `DB_URL` | JDBC URL | 미설정 |
| `DB_USERNAME` | DB 사용자 | 미설정 |
| `DB_PASSWORD` | DB 비밀번호 | 미설정 |
| `SERVER_PORT` | 서버 포트 | `8080` |
| `DB_PORT` | `compose.yaml`의 호스트 포트 | `5432` |

- 모든 프로파일에서 `DB_*` 기본값 미설정
  -> 미주입 시 기동 실패
  - 예외: `dev,nodb` 조합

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

## 배포

DEV는 ECS(EC2 `t4g` 1대)에 배포한다. Actions → **BE Deploy Dev** → Run workflow에서 브랜치를 골라 수동 실행한다.

| 파일 | 역할 |
|---|---|
| `.github/workflows/be-deploy-dev.yml` | 빌드, ECR push, Task Definition 등록, Service 갱신, 롤아웃 확인, 디스코드 알림. 단계 요약은 파일 맨 위 주석 |
| `deploy/task-definition.dev.json` | Task Definition 템플릿. 배포 때 `${AWS_ACCOUNT_ID}`, `${IMAGE}`(digest 고정), `${AWS_REGION}`을 채운다 |

- 무중단 배포가 아니다. `hostPort` 8080 고정이라 기존 Task를 내린 뒤 새 Task를 띄운다.
- 새 Task가 헬스체크를 계속 실패하면 Circuit Breaker가 이전 리비전으로 되돌리고 워크플로는 실패한다. 되돌릴 리비전이 없으면 수동 복구가 필요하다.
- 같은 커밋을 다시 배포하면 빌드하지 않고 ECR의 기존 이미지를 쓴다.

미리 있어야 하는 것

- GitHub secret: `AWS_DEPLOY_ROLE_ARN`(배포 Role, OIDC), `DISCORD_WEBHOOK_DEPLOY`(없으면 알림 생략)
- AWS: ECR `samsik-be-dev`(태그 immutable), ECS 클러스터 `samsik-dev`, 실행 Role `samsik-dev-ecs-task-exec`, 로그 그룹 `/ecs/samsik-be-dev`, EC2 보안 그룹의 8080 인바운드
- ECS Service `samsik-be-dev`는 없으면 첫 배포 때 만든다

바꿀 때

- 프로파일·환경변수: Task Definition의 `environment`. 지금은 `dev,nodb`. DEV DB가 생기면 `dev`로 바꾸고 `DB_*`는 `secrets`(Parameter Store)로 넣는다
- EC2에서 받는 포트: `hostPort`만 바꾸고 보안 그룹을 맞춘다. 컨테이너 포트는 8080 그대로 둔다
- 메모리: `memory`(MiB). JVM 힙은 그 75%
- 리전·리소스 이름: 워크플로의 `env`

실패하면 워크플로 로그의 에러 메시지, ECS 콘솔의 중지된 Task 사유, CloudWatch `/ecs/samsik-be-dev` 로그 순으로 본다.

## 검증

```bash
./gradlew spotlessApply   # 포맷 적용
./gradlew spotlessCheck   # 포맷 확인
./gradlew build           # 컴파일 + 테스트 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL 실행, Docker 실행 필수
- DB 스키마 변경은 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 수행, Hibernate는 `validate`만
