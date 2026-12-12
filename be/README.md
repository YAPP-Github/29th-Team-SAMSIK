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
| `CORS_ALLOWED_ORIGINS` | 허용할 FE origin, 쉼표 구분 (예: `https://app.example.com`) | `local`은 `http://localhost:3000`, 그 밖은 빈 값 |

- 모든 프로파일에서 `DB_*` 기본값 미설정
  -> 미주입 시 기동 실패
  - 예외: `dev,nodb` 조합
- `CORS_ALLOWED_ORIGINS`: 정확한 origin만 허용 (`scheme://host[:port]`, 소문자, 끝 `/` 없음)
  - `*`, 패턴, 경로가 있으면 기동 실패, 빈 값은 CORS 비활성(브라우저 호출 불가)
  - `dev`, `prod`는 FE 배포 origin을 주입해야 브라우저에서 호출 가능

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

## API 명세와 FE 연동

`be/spec/openapi.yaml`이 FE와 공유하는 API 계약, 생성 방법과 규칙은 [AGENTS.md](AGENTS.md)의 "API 명세"

### 오류 응답

- 모든 오류는 `application/problem+json`
  - 항상 포함: `status` `title` `detail` `instance` `code`
- 분기 기준: 공통 처리는 HTTP 상태, 업무 처리는 `code`
- 화면 표시 문구: `detail`, `fieldErrors[].message` 그대로 사용
- `fieldErrors`: `code`가 `VALIDATION_FAILED`인 응답에만 포함
  - JSON 형식 오류와 본문 누락은 빈 배열이므로 `detail`로 대체 표시
  - `field`: 점 표기(`items.0.name`), React Hook Form 경로와 동일
  - 쿼리 파라미터 오류: 대응하는 폼 필드 부재
- `fieldErrors[].code`
  - `Required`: 누락, null
  - `InvalidFormat`: 본문의 타입, 형식 오류
  - `TypeMismatch`: 경로, 쿼리 변수 오류
  - 검증 어노테이션 이름: `NotBlank`, `Min` 등
- `@NotBlank` 필드
  - 공백만 입력해도 FE의 `minLength: 1` 검증 통과
  -> BE의 `NotBlank` 오류를 해당 필드에 표시

### 인증과 CORS

- 인증 방식은 미확정, 인증 없는 호출은 `/actuator/health` 외 모두 401 (없는 경로도 404가 아니라 401)
  - 예외: 명세 노출이 켜진 `local`, `dev`의 `/v3/api-docs*`, `/swagger-ui*`
- 고정 `code`
  - 401 `AUTHENTICATION_REQUIRED`: 로그인 필요
  - 403 `ACCESS_DENIED`: 로그인했지만 권한 부족
  - 401은 로그인 화면 이동, 403은 권한 안내 화면 등 `code`로 분기
- 브라우저의 `Content-Type: application/json` 요청은 preflight(OPTIONS)가 먼저 감
  - preflight는 인증 없이 응답, 결과는 1시간까지 브라우저가 캐시 (브라우저별 상한 적용)
  - 허용 헤더는 `Content-Type`, `Authorization`만, 다른 커스텀 헤더는 preflight 거절
  - 허용 메서드는 GET, POST만
- 허용된 origin의 401, 403 응답에도 CORS 헤더가 붙어 본문 읽기 가능
- 허용되지 않은 origin은 응답을 읽을 수 없고 fetch는 `TypeError`
  -> 새 FE 도메인(프리뷰 포함)은 BE의 `CORS_ALLOWED_ORIGINS`에 추가해야 호출 가능
- 지금은 쿠키를 쓰지 않으므로 `credentials: "include"` 금지
  - BE가 `Access-Control-Allow-Credentials`를 응답하지 않아 CORS로 거절
  - refresh token HttpOnly 쿠키 도입 PR에서 BE가 `true`로 바꾸고 FE가 `include`로 전환
- 기본 URL과 경로를 이어 붙일 때 `//` 금지 (끝 `/`가 있는 `baseUrl`과 `/`로 시작하는 경로)
  - 보안 필터가 `//`와 `;`가 든 경로를 400으로 거절, 이 응답은 CORS 헤더가 없어 브라우저의 본문 읽기 불가

### 요청 값

- 명세 타입 그대로만 수용
  - 정수 필드에 `2.5`, `"2"` 불가, enum은 이름 문자열만 (`@JsonValue`가 있으면 그 값)
  - 날짜, 시각, 숫자, enum에 빈 문자열은 400
    -> RHF의 `""`는 `undefined`나 `null`로 바꿔서 전송
- 알 수 없는 필드는 무시, 경로 끝에 `/`를 붙이면 404

### Orval 설정

- 생성 클라이언트는 기본적으로 4xx에서 throw하지 않고 `{ status, data }` 유니온 반환
  -> `isError`, `onError` 미동작, 아래 중 하나를 선택
  - 커스텀 mutator가 4xx와 5xx를 `ApiError(status, problem)`로 throw, `override.fetch.includeHttpResponseReturnType: false`
  - 유니온 유지, `res.status`로 좁히기
- 네트워크와 CORS 실패: `TypeError`, mutator가 별도 분기
- 기본 URL: 명세에서 `servers` 제거
  -> `NEXT_PUBLIC_API_BASE_URL`을 빌드 때 주입, 값이 없으면 mutator가 실패하도록 구성
- 쿼리 키는 URL 문자열, 모든 변경이 POST라서 변경 뒤 상세와 목록 키를 직접 무효화
- MSW 목은 2xx만 생성, 오류 목은 FE가 직접 작성

### 타입

- 응답 필드: 항상 포함, nullable은 `T | null`
- 요청의 선택 필드: `T | null`, 생략 허용
- 시각은 ISO-8601 UTC 문자열 (`new Date(str)`)
- 날짜만 있는 값(생일 등)은 `YYYY-MM-DD` 문자열 (`format: date`), `Date`로 변환하지 않고 그대로 사용
- `Long`은 JS `number`, ID는 2^53 미만 유지 (자동 증가 ID는 안전)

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
./gradlew generateOpenApi # API 명세 재생성 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL 실행, Docker 실행 필수
- DB 스키마 변경은 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 수행, Hibernate는 `validate`만
