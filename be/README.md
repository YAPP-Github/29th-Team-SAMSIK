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
  - 도메인 이름은 FE와 합의한 영문 소문자 단수 이름 (패키지 `member`, 경로 `/members`), 용어는 [AGENTS.md](AGENTS.md)의 "용어"

## 준비

- JDK 25(Temurin)
  - [mise](https://mise.jdx.dev) 사용 시 `be/`에서 `mise install`로 `mise.toml`의 JDK 설치
  - mise 선택 사항, 동일 JDK 직접 설치 허용
- IntelliJ: Project SDK와 Gradle JVM을 JDK 25로 통일
- Docker: 로컬 DB와 테스트용 Testcontainers

## 실행

앱은 IDE나 Gradle로 직접 실행, DB와 Redis만 컨테이너로 실행

접속 정보는 저장소에 두지 않고 `be/.env`(Git 추적 안 함)에 각자 작성

- `compose.yaml`: 자동 로드
- `local` 프로파일: `spring.config.import`로 `be/.env` 로드

```bash
# be/.env
DB_URL=jdbc:postgresql://localhost:5432/<DB 이름>
DB_USERNAME=<사용자>
DB_PASSWORD=<비밀번호>
REDIS_PASSWORD=<비밀번호>
JWT_SECRET=<openssl rand -base64 48 결과>
KAKAO_CLIENT_ID=<카카오 REST API 키>
KAKAO_CLIENT_SECRET=<카카오 Client Secret>
```

```bash
docker compose up -d                       # 로컬 PostgreSQL, Redis (.env 자동 로드)
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
curl localhost:8080/actuator/health
```

- `.env` 작성 규칙
  - `KEY=value` 한 줄씩, `export`와 따옴표 미사용
  - 실행 위치 기준 파일이라 `be/`에서 실행
  - IDE 실행 설정: `SPRING_PROFILES_ACTIVE=local`과 작업 디렉터리 `be/` 필수
    - 프로파일이 없으면 `DB_URL` 미주입으로 기동 실패, 테스트는 Testcontainers라 DB 환경변수 불필요
- `local` 외 프로파일(`dev`, `prod`)은 `.env` 미로드, 환경변수로 주입
- `compose.yaml`의 DB 이름 `samsik`, `DB_URL`의 DB 이름과 동일하게 지정
- 호스트 포트 충돌 시 `DB_PORT=15432 docker compose up -d`로 변경, `DB_URL` 포트도 동일하게 변경
- DB 포트는 `127.0.0.1`에만 공개, 같은 네트워크의 다른 PC에서 접속 불가

## 환경변수

| 이름 | 설명 | 기본값 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local`, `dev`, `prod` (DEV를 DB 없이 띄울 때 `dev,nodb`) | 미설정 |
| `DB_URL` | JDBC URL, 연결 옵션 제외 (아래 "운영") | 미설정 |
| `DB_USERNAME` | DB 사용자 | 미설정 |
| `DB_PASSWORD` | DB 비밀번호 | 미설정 |
| `REDIS_HOST`, `REDIS_PORT` | Redis 접속 주소 (Refresh Token 저장) | `localhost`, `6379` |
| `REDIS_PASSWORD` | Redis 비밀번호, `compose.yaml`과 공용 | 빈 값 (`compose.yaml`은 필수) |
| `JWT_SECRET` | Access Token 서명 키, 32바이트 이상, 환경마다 다른 값 | 미설정 (기동 실패) |
| `KAKAO_CLIENT_ID` | 카카오 REST API 키 | 빈 값 (로그인만 502) |
| `KAKAO_CLIENT_SECRET` | 카카오 Client Secret | 빈 값 |
| `KAKAO_ALLOWED_REDIRECT_URIS` | 허용할 카카오 Redirect URI, 쉼표 구분, 콘솔 등록 값과 동일 | `local`은 `http://localhost:3000/oauth/kakao/callback`, 그 밖은 빈 값 |
| `CORS_ALLOWED_ORIGINS` | 허용할 FE origin, 쉼표 구분 (예: `https://app.example.com`) | `local`은 `http://localhost:3000`, 그 밖은 빈 값 |
| `SENTRY_DSN` | 오류 수집 주소, 없으면 전송 안 함 (`local`은 비움) | 미설정 |
| `SENTRY_ENVIRONMENT`, `SENTRY_RELEASE` | 오류의 환경(`dev`, `prod`)과 배포 커밋 | 미설정 |
| `SERVER_PORT` | 서버 포트 (Spring Boot 기본 바인딩) | `8080` |
| `JAVA_TOOL_OPTIONS` | JVM 옵션, 바꿀 때만 지정 (아래 "컨테이너") | 이미지 기본값 |
| `DB_PORT` | `compose.yaml`의 호스트 포트 (로컬 전용) | `5432` |

- 모든 프로파일에서 `DB_*` 기본값 미설정
  -> 미주입 시 기동 실패
  - 예외: `dev,nodb` 조합
- `CORS_ALLOWED_ORIGINS`: 정확한 origin만 허용 (`scheme://host[:port]`, 소문자, 끝 `/` 없음)
  - `*`, 패턴, 경로가 있으면 기동 실패, 빈 값은 CORS 비활성(브라우저 호출 불가)
  - 끝 쉼표(`https://a.example.com,`)나 빈 항목도 기동 실패, 잘못된 값이 조용히 무시되지 않게 하려는 의도
  - `dev`, `prod`는 FE 배포 origin을 주입해야 브라우저에서 호출 가능
  - `dev`, `prod`에서 값이 비면 기동 로그에 WARN 1회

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
| 헬스체크 | `GET /actuator/health` → `200`, `status`가 `UP`. 상세 정보는 노출하지 않는다. 컨테이너 헬스체크는 이 경로가 아니라 `/actuator/health/liveness`를 쓴다 (아래 "운영") |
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

## 운영

"컨테이너" 절의 실행 계약(JVM 옵션, 종료 대기, `stopTimeout`)에 더해 앞단 프록시(nginx)와 앱 설정이 지켜야 하는 값, 앱 설정은 `application.yaml`

| 항목 | 값 | 이유 |
|---|---|---|
| 컨테이너 헬스체크(`healthcheck.sh`) | `GET /actuator/health/liveness` | 앞단 헬스체크가 없어 이 검사가 태스크 교체의 유일한 기준, DB를 보면 DB 장애가 모든 태스크를 동시에 교체함. DB 없이 기동되지 않으면 Flyway 실패로 배포 실패 감지(Circuit Breaker)는 유지됨 |
| 사람이 보는 상태 확인 | `GET /actuator/health` | 본문은 `status`와 `groups`만, `readiness`는 비공개 |
| nginx upstream 유휴 시간 | `keepalive_timeout` 60초(기본) < Tomcat keep-alive 65초 | nginx가 먼저 끊어야 재사용 중인 연결에서 502가 나지 않음, nginx 값을 올리면 Tomcat(`server.tomcat.keep-alive-timeout`)도 올림 |
| 요청 헤더 상한 | Tomcat 16KB (`server.max-http-request-header-size`) | nginx 기본 `large_client_header_buffers` 8k가 먼저 적용되어 초과는 JSON이 아닌 nginx HTML 400, Tomcat 값을 쓰려면 nginx를 16k로 맞춤 |
| JSON 본문 | 문서 약 1MB | 초과는 400 `VALIDATION_FAILED`, nginx `client_max_body_size` 기본 1m와 같아 경계에서는 nginx HTML 413이 먼저 나올 수 있음 |
| 멀티파트 업로드 | 파일 1MB, 요청 10MB (Boot 기본값) | 업로드 API 도입 PR에서 `spring.servlet.multipart.*`를 명시, nginx `client_max_body_size`도 10m 이상으로 맞춤(기본 1m는 그 전에 nginx HTML 413) |
| DB 연결 획득 | 2초 (`hikari.connection-timeout`), 초과는 503 | DB 장애 시 요청이 쌓이지 않게 함 |
| DB 연결, 소켓 | 연결 3초, 소켓 30초, TCP keep-alive | `DB_URL`이 아니라 `application.yaml`의 `data-source-properties`로 고정, 운영자의 누락 불가 |
| 트랜잭션 | 기본 10초, 초과는 503 | 쿼리도 같은 시간에 취소 |
| 로그 | `dev`, `prod`는 ECS JSON(stdout), `requestId` 필드 | CloudWatch Logs Insights에서 필드로 검색 |
| 오류 수집 | `SENTRY_DSN`이 있으면 5xx를 Sentry로 전송, 현재 DEV만 주입 | DB 장애처럼 5xx가 몰리면 월 할당량 소진, 운영 적용 전에 DSN의 시간당 제한 설정 |
| 프록시 신뢰 | `X-Forwarded-*` 신뢰 | nginx가 `proxy_set_header`로 `X-Forwarded-For/Proto/Host`를 직접 넣어야 하고(클라이언트 값은 덮어씀), 보안 그룹은 80, 443만 열고 8080은 닫아야 함 |

### 의도적으로 두지 않은 것

- 접근 로그: 앱은 남기지 않음, nginx 접근 로그와 `X-Request-Id`로 상관 분석
  - Micrometer 도입 때 재검토
- DB 접속 보안: 코드 변경 없이 운영에서 결정
  - `DB_URL`에 `sslmode=verify-full`과 RDS CA 지정 권장 (pgjdbc 기본 `prefer`는 검증 안 함)
  - Flyway가 앱 계정으로 DDL을 실행하므로 앱 계정은 DDL 권한 보유, 분리하려면 `spring.flyway.user` 등으로 별도 계정 구성
- `WWW-Authenticate` 헤더: 401에 없음, FE는 `code`로 분기
- 잘못된 `CORS_ALLOWED_ORIGINS`(끝 쉼표 포함): 기동 실패 (fail-closed), 조용한 개방과 차단 방지

## API 명세와 FE 연동

`be/spec/openapi.yaml`이 FE와 공유하는 API 계약, 생성 방법과 규칙은 [AGENTS.md](AGENTS.md)의 "API 명세"

### 오류 응답

- 서버가 만드는 오류는 `application/problem+json`
  - 항상 포함: `status` `title` `detail` `instance` `code`
  - 공통 형식이 아닌 응답: FE는 본문 파싱 실패를 항상 대비
    - CORS 거절: 403 평문 `Invalid CORS request`, 브라우저는 본문을 읽을 수 없고 fetch가 `TypeError`
    - 요청 줄이나 헤더 수신 중 시간 초과: Tomcat이 응답 없이 연결을 닫음, fetch가 `TypeError`
    - nginx 등 앞단 인프라의 502, 503, 504: HTML 등 JSON이 아닌 본문
  - 서블릿 컨테이너(Tomcat)가 서블릿 호출 전에 거절한 요청(잘못된 퍼센트 인코딩, 과도한 URI와 헤더 등): Tomcat 자체 HTML 본문, JSON 기대 금지
    - 대상 목록은 [AGENTS.md](AGENTS.md)의 "보안"
    - `X-Request-Id` 부재, 본문 파싱 실패 시 상태 코드로만 처리
    - `Content-Type`은 `includes('json')`으로 판별
  - 오류 본문 형식은 요청 `Accept`와 무관, 잘못된 `Accept` 헤더에도 problem+json 유지
  - `title`: HTTP 상태 문구(영어), 화면 표시 금지
  - `detail`: 한국어 안내 문장
- 분기 기준은 `code`, HTTP 상태는 보조 (업무 처리는 `code`, 인증 처리 같은 공통 처리는 `code`와 상태 모두 사용)
- 화면 표시 문구: `fieldErrors[].message`와 업무 오류의 `detail`은 그대로 표시
  - 프레임워크 오류(404, 405 등)의 문구는 FE가 `code`로 결정
  - 메시지는 항상 한국어, 요청의 `Accept-Language`와 무관
  - 사용자 입력값 응답 미포함
- 오류 화면에는 `X-Request-Id`를 함께 표시, 문의 접수 시 서버 로그 검색 키로 사용

| `code` | HTTP | 의미 | `fieldErrors` |
|---|---|---|---|
| `VALIDATION_FAILED` | 400 | 입력 오류 (본문, 쿼리, 헤더, 쿠키, 파트, JSON 형식) | 포함, 필드를 특정할 수 없으면 빈 배열 |
| `BAD_REQUEST` | 400 | 입력 값이 아닌 요청 형식 오류 (비정상 URL, 헤더, Content-Length, 메서드) | 미포함 |
| `AUTHENTICATION_REQUIRED` | 401 | 로그인 필요 | 미포함 |
| `AUTH_TOKEN_EXPIRED` | 401 | Access Token 만료, 재발급 후 재시도 | 미포함 |
| `AUTH_TOKEN_INVALID` | 401 | 잘못된 Access Token | 미포함 |
| `ACCESS_DENIED` | 403 | 권한 부족 | 미포함 |
| `AUTH_CSRF_REJECTED` | 403 | `/auth/**`의 `Origin`이나 `X-Requested-With` 헤더 오류 | 미포함 |
| `NOT_FOUND` | 404 | 없는 경로 (인증 후에만 도달, 인증 전에는 401) | 미포함 |
| `METHOD_NOT_ALLOWED` | 405 | GET, POST 외 메서드나 경로에 맞지 않는 메서드 | 미포함 |
| `NOT_ACCEPTABLE` | 406 | 지원하지 않는 응답 형식 요청 | 미포함 |
| `REQUEST_TIMEOUT` | 408 | 요청 본문 수신 시간 초과 | 미포함 |
| `DATA_CONFLICT` | 409 | 중복 제약 위반, 동시 수정 충돌(재조회 후 재시도 안내) | 미포함 |
| `PAYLOAD_TOO_LARGE` | 413 | 업로드 크기 초과 | 미포함 |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | 지원하지 않는 요청 본문 형식 | 미포함 |
| `INTERNAL_SERVER_ERROR` | 500 | 서버 오류 | 미포함 |
| `SERVICE_UNAVAILABLE` | 503 | 일시적 이용 불가 (DB 연결 실패, 쿼리 시간 초과 포함) | 미포함 |
| `<도메인>_<사유>` | 업무별 | 업무 오류 (예: `MEMBER_NOT_FOUND`) | 미포함 |

- 위 표 밖의 프레임워크 상태는 `HTTP_<상태>` (예: `HTTP_418`), 서버는 `CONFLICT`(409), `TOO_MANY_REQUESTS`(429)도 예약
- `fieldErrors`: `code`가 `VALIDATION_FAILED`인 응답에만 포함
  - JSON 구문 오류와 본문 누락은 빈 배열이므로 `detail`로 대체 표시
  - `field`: 점 표기(`items.0.name`, 맵 값은 `byKey.<키>`), React Hook Form 경로와 동일
  - 배열 순서는 `field`, `code` 순 정렬, 표시 순서는 FE가 폼 필드 순서로 결정
  - `field`가 빈 문자열: 폼 전체 오류 (클래스 수준 제약), 폼 상단에 표시
  - 헤더, 쿠키, 파트 오류: `field`는 어노테이션에 쓴 이름, 대응하는 폼 필드 부재
  - 쿼리 파라미터 오류: `field`에 파라미터 이름 (예: `size`), 폼 필드와 직접 매핑 불가한 경우 존재
- `fieldErrors[].code`
  - `Required`: 누락, JSON `null`
  - `InvalidFormat`: 본문의 타입, 형식 오류, 숫자 범위 초과
  - `TypeMismatch`: 경로, 쿼리, 쿼리 객체의 형식 오류
  - 검증 어노테이션 이름: `NotBlank`, `Min`, `Max`, `Size`, `Email`, `Pattern`, `Positive` 등
  - `Invalid`: 제약 이름을 알 수 없을 때의 안전망
- `@NotBlank` 필드
  - 공백만 입력해도 FE의 `minLength: 1` 검증 통과
  -> BE의 `NotBlank` 오류를 해당 필드에 표시

### 요청 ID

- 모든 응답(401, 403, preflight 포함)의 `X-Request-Id` 헤더, 서버 로그의 `[<요청 ID>]`와 동일 값
- 브라우저 JS도 읽도록 CORS 노출 헤더로 지정, FE의 요청 헤더 지정 불필요
  - 수신 형식 `[A-Za-z0-9._-]{8,64}`만 수용, 그 밖의 값은 무시하고 서버가 생성
- 오류 화면 예: "문제가 계속되면 요청 ID `3f2a...`를 알려 주세요"
- 아래 mutator의 `ApiError.requestId`로 접근

### 목록 API

- 쿼리: `page`(0부터), `size`(기본 20, 최대 100)
  - 최대 초과와 `size=0`, 음수 `page`는 줄이지 않고 400 `VALIDATION_FAILED` (`fieldErrors[].code`는 `Max`, `Min`)
  - 생략하면 기본값, 같은 파라미터를 반복하면 첫 값 사용, 파라미터 이름은 대소문자 구분 (`Page=1`은 무시)
  - `page` 상한 없음, 마지막 페이지 너머는 빈 `items`
- 응답: `{ "items": [...], "page": 0, "size": 20, "totalElements": 45, "hasNext": true }`
  - 도메인마다 `<도메인>ListResponse` 이름의 별도 타입 (Orval이 도메인별 타입을 생성)
  - 다음 페이지 존재 여부는 `hasNext`, 전체 페이지 수는 `Math.ceil(totalElements / size)`
- 정렬은 필요한 API만 `sort=필드,asc|desc`, 허용 목록 밖의 필드는 400
- 피드형 목록의 커서 방식은 API별로 명세에 별도 기재

### 인증과 CORS

- 인증: Access Token은 응답 본문으로 받아 `Authorization: Bearer` 헤더로 전송, Refresh Token은 HttpOnly 쿠키
- 인증 없는 호출은 `/actuator/health`, `/actuator/health/liveness`, `/auth/kakao/login`, `/auth/refresh`, `/auth/logout` 외 모두 401 (없는 경로도 404가 아니라 401)
  - 예외: 명세 노출이 켜진 환경(현재 `local`, `dev`)의 `/v3/api-docs*`, `/swagger-ui*`
- 고정 `code`
  - 401 `AUTHENTICATION_REQUIRED`: 로그인 필요
  - 403 `ACCESS_DENIED`: 로그인했지만 권한 부족
  - 401 `AUTH_TOKEN_EXPIRED`: `/auth/refresh`로 재발급 후 재시도
  - 재발급은 한 번에 하나만 전송, 응답을 못 받았으면 30초 안에 한 번만 재시도 (그 밖에는 재사용으로 판정해 로그아웃)
  - 그 밖의 401과 재발급 실패는 로그인 화면 이동, 403은 권한 안내 화면 등 `code`로 분기
- 브라우저의 `Content-Type: application/json` 요청은 preflight(OPTIONS)가 먼저 감
  - preflight는 인증 없이 응답, 결과는 1시간까지 브라우저가 캐시 (브라우저별 상한 적용)
  - 허용 헤더는 `Content-Type`, `Authorization`, `X-Requested-With`만
    - 서버는 preflight에 허용 목록의 헤더만 응답, 그 밖의 헤더가 든 요청은 브라우저가 차단 (서버가 오류 본문을 돌려주지 않음)
  - 허용 메서드는 GET, POST만
- 허용된 origin의 401, 403 응답에도 CORS 헤더가 붙어 본문 읽기 가능
- 응답 헤더 `X-Request-Id`는 `Access-Control-Expose-Headers`로 노출되어 JS에서 읽기 가능
- 허용되지 않은 origin은 403 평문(`Invalid CORS request`)이며 응답을 읽을 수 없고 fetch는 `TypeError`
  -> 새 FE 도메인(프리뷰 포함)은 BE의 `CORS_ALLOWED_ORIGINS`에 추가해야 호출 가능
- `/auth/**` 요청에는 `credentials: "include"` 필수, 다른 출처의 FE 요청은 `X-Requested-With: nugett` 헤더도 필수
  - 헤더가 없거나 허용 origin이 아니면 403 `AUTH_CSRF_REJECTED`
  - 같은 출처의 요청(Swagger UI)은 `Origin`이 요청 출처와 같아 헤더 없이 통과
  - Refresh 쿠키는 `refresh_token`, `HttpOnly; Secure; SameSite=Lax; Path=/auth`
- Swagger UI(`local`, `dev`)는 같은 출처라 `/auth/**` 호출 가능, Authorize 버튼의 Access Token으로 인증 API 시험
  - 토큰은 브라우저 새로고침 뒤에도 유지(`persistAuthorization`)
  - `Set-Cookie` 응답 헤더는 명세에 선언, `X-Requested-With` 요구 사항은 설명과 403 응답에 기록
- 기본 URL과 경로를 이어 붙일 때 `//` 금지 (끝 `/`가 있는 `baseUrl`과 `/`로 시작하는 경로)
  - 보안 필터가 `//`와 `;`가 든 경로를 400으로 거절, 이 응답은 CORS 헤더가 없어 브라우저의 본문 읽기 불가

### 요청 값

- 명세 타입 그대로만 수용
  - 정수 필드에 `2.5`, `"2"` 불가, 문자열 필드에 `2`, `true` 불가, enum은 이름 문자열만 (`@JsonValue`가 있으면 그 값)
  - 날짜, 시각, 숫자, 불리언, UUID, enum에 빈 문자열은 400
    -> RHF의 `""`는 `undefined`나 `null`로 바꿔서 전송
  - 같은 키를 두 번 보낸 JSON은 400
- JSON 본문은 약 1MB까지, 초과는 400 `VALIDATION_FAILED`(`fieldErrors` 빈 배열)
- 알 수 없는 필드는 무시, 경로 끝에 `/`를 붙이면 404

### Orval 설정

- 생성 클라이언트는 기본적으로 4xx에서 throw하지 않고 `{ status, data }` 유니온 반환
  -> `isError`, `onError` 미동작, 아래 중 택일
  - 커스텀 mutator가 4xx와 5xx를 `ApiError`로 throw, `override.fetch.includeHttpResponseReturnType: false` (아래 템플릿)
  - 유니온 유지, `res.status`로 좁히기
- 네트워크와 CORS 실패: `fetch`가 `TypeError`, 아래 mutator가 `ApiError(0, ...)`로 변환
- 기본 URL: 명세에서 `servers` 제거
  -> `NEXT_PUBLIC_API_BASE_URL`을 빌드 때 주입, 값이 없으면 mutator가 실패하도록 구성
- 쿼리 키는 URL 문자열, 모든 변경이 POST라서 변경 뒤 상세와 목록 키를 직접 무효화
- MSW 목은 2xx만 생성, 오류 목은 FE가 직접 작성

### mutator 템플릿

`fe/orval.config.ts`와 `fe/src/api/fetcher.ts`에 복사해서 사용

- 아래 `useCreateFixture`, `FixtureRequest` 등은 설명용 이름
  - 실제 `operationId`는 컨트롤러 메서드 이름 (`createMember`는 `useCreateMember`)
- `includeHttpResponseReturnType: false`가 없으면 성공 타입이 `{ data, status }` 유니온으로 바뀜
- `ErrorType` 내보내기: 생성된 훅의 `error` 타입이 `ErrorResponse` 대신 `ApiError`

```ts
import { defineConfig } from 'orval';

export default defineConfig({
  api: {
    input: '../be/spec/openapi.yaml',
    output: {
      target: 'src/api/generated/client.ts',
      schemas: 'src/api/generated/model',
      client: 'react-query',
      httpClient: 'fetch',
      override: {
        mutator: { path: 'src/api/fetcher.ts', name: 'fetcher' },
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
});
```

```ts
import type { ErrorResponse } from './generated/model';

export class ApiError extends Error {
  constructor(
    /** HTTP 상태, 0은 네트워크 또는 CORS 실패 */
    readonly status: number,
    /** problem+json 본문, 그 밖의 응답은 null */
    readonly problem: ErrorResponse | null,
    /** 응답 헤더 X-Request-Id, 문의 접수에 표시 */
    readonly requestId: string | null,
    options?: ErrorOptions,
  ) {
    super(problem?.detail ?? (status === 0 ? '서버에 연결할 수 없습니다.' : `HTTP ${status}`), options);
    this.name = 'ApiError';
  }

  get code(): string | null {
    return this.problem?.code ?? null;
  }
}

export type ErrorType<E> = E extends ErrorResponse ? ApiError : never;

const baseUrl = process.env.NEXT_PUBLIC_API_BASE_URL;

const parseBody = (text: string, contentType: string | null): unknown => {
  if (text === '' || !contentType?.includes('json')) return undefined;
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
};

export const fetcher = async <T>(url: string, init?: RequestInit): Promise<T> => {
  if (!baseUrl) throw new Error('NEXT_PUBLIC_API_BASE_URL이 설정되지 않았습니다.');

  let res: Response;
  try {
    res = await fetch(baseUrl + url, init);
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError') throw e;
    throw new ApiError(0, null, null, { cause: e });
  }

  const requestId = res.headers.get('X-Request-Id');
  const body = parseBody(await res.text(), res.headers.get('Content-Type'));

  if (!res.ok) {
    throw new ApiError(res.status, (body as ErrorResponse | undefined) ?? null, requestId);
  }
  return body as T;
};
```

- 동작
  - 2xx: 본문 JSON 반환, 본문이 없으면(204) `undefined`
  - 4xx, 5xx: `ApiError(status, problem, requestId)` throw
    - `problem`: problem+json 본문, JSON이 아닌 응답(HTML 502 등)이나 파싱 실패는 `null`
    - `requestId`: `X-Request-Id` 응답 헤더 (CORS 노출 헤더)
  - 네트워크, CORS 실패와 연결 종료: `ApiError(0, null, null)`, 원인은 `cause`
  - 요청 취소(`AbortError`)는 그대로 throw
- `NEXT_PUBLIC_API_BASE_URL` 미설정 시 호출 때 즉시 실패
- 인증: `Authorization` 헤더, `/auth/**`의 `credentials: "include"`와 `X-Requested-With: nugett`은 `fetch` 호출부에 추가

React Hook Form 연동 예시

```ts
import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ApiError } from './api/fetcher';
import { useCreateFixture } from './api/generated/client';
import type { FixtureRequest } from './api/generated/model';

export const applyFieldErrors = <T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
): boolean => {
  if (!(error instanceof ApiError) || error.code !== 'VALIDATION_FAILED') return false;
  for (const { field, message } of error.problem?.fieldErrors ?? []) {
    setError(field as Path<T>, { type: 'server', message });
  }
  return true;
};

export const useCreate = (setError: UseFormSetError<FixtureRequest>) =>
  useCreateFixture({
    mutation: {
      onError: (error) => {
        if (applyFieldErrors(error, setError)) return;
        console.error(error.status, error.requestId);
      },
    },
  });
```

- 분기 예: `error.status === 0` 연결 안내, `error.code === 'AUTHENTICATION_REQUIRED'` 로그인 이동, 그 밖은 `error.message`와 `error.requestId` 표시

### 타입

- 응답 필드: 항상 포함, nullable은 `T | null`
- 요청의 선택 필드: `T | null`, 생략 허용
- 시각은 ISO-8601 UTC 문자열 (`new Date(str)`)
- 날짜만 있는 값(생일 등)은 `YYYY-MM-DD` 문자열 (`format: date`), `Date`로 변환하지 않고 그대로 사용
- `Long`은 JS `number`, ID는 2^53 미만 유지 (자동 증가 ID는 안전)

## 배포

앞단에 nginx(80번, `CERT_DOMAIN`이 있으면 443번도. 아래 "HTTPS")를 두고 앱은 그 뒤에서 받는다. DEV는 ECS(EC2 `t4g.small` 1대), PRD는 ECS(EC2 `t4g.medium` 1대)에 배포한다. Actions에서 **BE Deploy Dev** 또는 **BE Deploy Prd**를 Run workflow로 수동 실행한다. DEV는 브랜치를 고르고, PRD는 main에서만 실행된다.

| 파일 | 역할 |
|---|---|
| `.github/workflows/be-deploy-dev.yml` | DEV: 앱 빌드·ECR push, nginx 이미지(바뀐 경우만), Task Definition 등록, Service 갱신, 롤아웃 확인, 디스코드 알림. 단계 요약은 파일 맨 위 주석 |
| `.github/workflows/be-deploy-prd.yml` | PRD: nginx(바뀐 경우만) → blue → green 순서 배포 |
| `deploy/task-definition.{dev,prd}.json` | 앱 Task Definition 템플릿. 배포 때 `${AWS_ACCOUNT_ID}`, `${IMAGE}`(digest 고정), `${AWS_REGION}` 등을 채운다 |
| `deploy/task-definition.redis.json` | DEV Redis Task Definition 템플릿 |
| `deploy/task-definition.nginx.json` | nginx Task Definition 템플릿. DEV와 PRD가 함께 쓴다 |
| `deploy/nginx/` | nginx 이미지. 설정은 `conf/`, 기동 준비는 `entrypoint.sh`, 인증서는 `cert.sh`, 검사는 `test.sh`. 환경 차이는 기동 때 `NGINX_ENV`, `UPSTREAM_PORTS`, `CERT_DOMAIN`으로 정한다 |

- DEV는 무중단이 아니다. 앱 Task가 1개라 기존 Task를 내린 뒤 새 Task를 띄우는 동안 잠깐 끊긴다.
- DEV Redis는 앱과 별도 Task로 뜨고, 설정이 바뀔 때만 다시 배포한다. 데이터는 서버 디스크(`/opt/samsik-redis`)에 남는다.
- PRD는 앱 Task 2개(blue 8080, green 8081)를 하나씩 갱신한다. blue를 갱신하는 동안 nginx가 요청을 green으로 보내고, blue가 성공해야 green을 갱신한다. blue가 실패하면 green은 이전 버전으로 계속 응답한다.
- nginx를 재배포하는 동안은 DEV와 PRD 모두 80, 443번 포트가 잠깐 끊긴다. nginx 폴더가 바뀌지 않은 커밋은 nginx 배포를 건너뛴다.
- 새 Task가 헬스체크를 계속 실패하면 Circuit Breaker가 이전 리비전으로 되돌리고 워크플로는 실패한다. 되돌릴 리비전이 없으면 수동 복구가 필요하다.
- 같은 커밋을 다시 배포하면 빌드하지 않고 ECR의 기존 이미지를 쓴다.

미리 있어야 하는 것

- GitHub secret: `AWS_DEV_DEPLOY_ROLE_ARN`, `AWS_PRD_DEPLOY_ROLE_ARN`(배포 Role, OIDC), `DISCORD_WEBHOOK_DEPLOY`(없으면 알림 생략), `BE_DEV_SENTRY_DSN`(없으면 오류 수집 생략)
  - DSN은 전송만 가능한 공개용 주소라 Parameter Store 대신 배포 때 `environment`로 주입
- AWS 공통: ECS 클러스터 `samsik-dev`·`samsik-prd`, 실행 Role `samsik-{dev,prd}-ecs-task-exec`
- SSM Parameter Store(SecureString, DEV): `/samsik/dev/be/` 아래 `JWT_SECRET`, `REDIS_PASSWORD`, `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`
- 실행 Role `samsik-dev-ecs-task-exec`에 위 파라미터의 `ssm:GetParameters` 권한
- ECR(태그 immutable): 앱 `samsik-be-dev`, `samsik-be-prd`, nginx `samsik-nginx-dev`, `samsik-nginx-prd`
- 로그 그룹: `/ecs/samsik-be-dev`, `/ecs/samsik-be-prd`, `/ecs/samsik-nginx-dev`, `/ecs/samsik-nginx-prd`. 태스크 정의에 `awslogs-create-group`이 없어 미리 만들어야 한다
- EC2 보안 그룹: 80, 443 인바운드만 연다(80은 HTTPS 리다이렉트와 인증서 검증에도 쓴다). 8080, 8081은 같은 호스트의 nginx만 접근하므로 닫는다
- ECS Service(`samsik-be-dev`, `samsik-redis-dev`, `samsik-nginx-dev`, `samsik-be-prd-blue`, `samsik-be-prd-green`, `samsik-nginx-prd`)는 없으면 첫 배포 때 만든다

바꿀 때

- 프로파일·환경변수: 앱 Task Definition의 `environment`. 지금은 `dev,nodb`. DEV DB가 생기면 `dev`로 바꾸고 `DB_*`는 `secrets`(Parameter Store)로 넣는다
- 앱이 받는 호스트 포트: 앱 Task Definition의 `hostPort`와 nginx의 `UPSTREAM_PORTS`를 함께 바꾼다. 컨테이너 포트는 8080 그대로 둔다
- 메모리: `memory`(MiB). JVM 힙은 그 75%
- 리전·리소스 이름: 워크플로의 `env`

### HTTPS

nginx가 Let's Encrypt 인증서로 443에서 TLS를 종단한다. 저장소 변수 `BE_DEV_CERT_DOMAIN`, `BE_PRD_CERT_DOMAIN`이 켜고 끈다.

| `CERT_DOMAIN` | 동작 |
|---|---|
| 비어 있음 | HTTP만. 80번에서 앱으로 프록시한다 (도메인이 생기기 전) |
| 있음 | 80번은 `https://`로 301 리다이렉트, 443에서 TLS 종단. `/nginx-health`(ECS 헬스체크)와 `/.well-known/acme-challenge/`는 80번에서 그대로 답한다 |

- 발급과 갱신: nginx 컨테이너 안의 certbot(HTTP-01, webroot). 기동 직후 한 번, 이후 crond가 매일 03:17, 15:17(UTC)에 돌린다(`deploy/nginx/cert.sh`). 인증서가 없으면 발급, 있으면 만료 30일 전부터 갱신하고 nginx를 reload한다
- 인증서가 없을 때: 임시 자체 서명 인증서로 nginx를 먼저 띄우고, 발급되면 reload한다. 첫 발급이 실패해도 다음 cron에서 다시 시도한다
- 인증서 위치: 호스트 `/opt/letsencrypt` → 컨테이너 `/etc/letsencrypt`. 재배포해도 남는다. EC2를 새로 만들면 비어 있어 다시 발급한다
- 발급 한도: 같은 도메인에 주 5회. 처음 확인은 `BE_*_CERT_STAGING=1`(staging, 브라우저가 신뢰하지 않음)로 하고(빈 값과 `1`만 받는다. `true` 같은 값은 기동 실패), 값을 지우고 재배포하면 실서버 인증서로 다시 받는다
- 로그: 발급·갱신 결과는 `/ecs/samsik-nginx-*`에 `cert:`로 시작하는 줄로 남는다. Let's Encrypt는 만료 알림 메일을 보내지 않으므로 실패 줄(`cert: 발급 실패`)을 감시한다
- 이메일은 등록하지 않는다(`--register-unsafely-without-email`)

켜는 순서

1. EC2에 EIP를 붙이고, 보안 그룹에 443을 연다 (도메인 전에 해도 된다)
2. DNS A 레코드(`api.`, `api-dev.` 등)를 EIP로 연결하고 `dig`로 확인한다
3. DEV: 변수 `BE_DEV_CERT_DOMAIN`, `BE_DEV_CERT_STAGING=1`을 넣고 배포해 로그에서 `cert: 발급 완료`를 확인한다
4. DEV: `BE_DEV_CERT_STAGING`을 지우고 재배포한다. 브라우저에서 `https://<도메인>/actuator/health`
5. PRD도 같은 순서로 하고, FE의 API 주소와 `CORS_ALLOWED_ORIGINS`(https origin)를 맞춘다

수동 발급·갱신: EC2에서 `docker exec <nginx 컨테이너> cert.sh renew`

실패하면 워크플로 로그의 에러 메시지, ECS 콘솔의 중지된 Task 사유, CloudWatch `/ecs/samsik-be-*`, `/ecs/samsik-nginx-*` 로그 순으로 본다.

## 검증

```bash
./gradlew spotlessApply   # 포맷 적용
./gradlew spotlessCheck   # 포맷 확인
./gradlew build           # 컴파일 + 테스트 (Docker 필요)
./gradlew generateOpenApi # API 명세 재생성 (Docker 필요)
scripts/generate-erd.sh   # ERD(docs/erd) 재생성 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL 실행, Docker 실행 필수
- DB 스키마 변경은 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 수행, Hibernate는 `validate`만
