# BE 코드 작성 규칙

`be/`에서 AI 도구와 사람이 함께 따르는 기준

- 저장소 공통 규칙(브랜치, 커밋, PR, 명세): 루트 [AGENTS.md](../AGENTS.md)
- 실행 방법, 환경변수: [README](README.md)
- 문서에 없는 규칙 위반도 발생 가능, 테스트가 최종 방어선
  -> 같은 실수 반복 시 이 문서에 규칙 추가

## 용어

| 용어 | 뜻 |
|---|---|
| 기능 명세 | 루트 `spec/`의 Epic, Feature 문서 (시나리오, 비즈니스 규칙, 완료 조건) |
| API 명세 | `be/spec/openapi.yaml`, 코드에서 생성, 직접 수정 금지 |
| 도메인 | `com.samsik.domain.<이름>` 패키지 하나, 영문 소문자 단수, FE와 합의한 이름 (패키지 `member`, 경로 `/members`) |
| fixture | `src/test`의 `com.samsik.fixture`에 두는 규칙 검증용 가짜 컨트롤러와 설정, API 명세에서 제외 |

## 스택

- 언어, 런타임: Kotlin, Java 25
- 프레임워크: Spring Boot 4.2
- 빌드, 포맷: Gradle, Spotless(ktlint)
- DB: PostgreSQL, Flyway

- Spring Security: 기본 차단, CORS, 오류 형식, JWT 인증
  - 인증: 카카오 로그인(OIDC)과 JWT, 다른 소셜 로그인은 별도 작업으로 추가
  - 규칙은 "보안" 참고
- FQCN 금지: 클래스는 `import`로 가져오기
- `ObjectMapper`, `JsonMapper` 빈 직접 등록 금지, 설정은 `spring.jackson.*`와 `JsonMapperBuilderCustomizer`(`global/web/JacksonConfig`)
- 의존성은 처음 쓰는 기능 PR에서 추가
  - 예외: JPA, Flyway, Security, springdoc 등 기본 스택은 SAM-22부터 포함, 그 밖의 의존성에 적용
  - 쓰지 않는 의존성 선제 추가 금지
  - 공통 추상 클래스 선제 생성 금지
    - 예외: `global/entity/BaseTimeEntity`(생성, 수정 시각), 만든 뒤에도 값이 바뀌는 Entity만 상속

## 패키지

싱글 모듈, 기본 패키지 `com.samsik`, 도메인 단위로 묶고 안에서 계층 분리

```
com.samsik/
  global/entity/          생성, 수정 시각 공통 Entity
  global/exception/       공통 예외 처리
  global/security/        보안 체인, CORS, 401/403 응답
  global/web/             요청 ID 필터, Jackson 설정 등 웹 공통
  domain/<도메인>/
    controller/  service/  repository/  entity/  dto/
```

- 도메인 이름은 기능 명세의 기능 단위 기준 (용어 표 참고)
  -> 기능 삭제 시 도메인 폴더 하나 삭제로 종결
- 실제 코드 없는 패키지 생성 금지, 필요 시점에 생성
- Controller의 Repository 직접 접근 금지, 업무 처리는 Service 담당
- 다른 도메인 데이터는 해당 도메인 Service 경유
  - 다른 도메인의 Repository, Entity 직접 사용 금지
- 테스트 패키지는 본 코드 구조와 동일

## API

- GET: 조회 전용, 업무 상태 변경 금지
- POST: 생성, 수정, 삭제, 로그인 등 업무 동작
- PUT, PATCH, DELETE 미사용, 수정과 삭제는 경로로 구분
  - 이유: CORS 허용 메서드와 FE 호출 방식을 GET, POST로 단순화
- 경로: 소문자 복수형 kebab-case, `/api` 접두어와 URL 버전 미사용
- 성공 응답: Response DTO 직접 반환, 공통 성공 Wrapper 미사용
  - 목록 응답: 배열 대신 객체로 감싸기, 규칙은 "목록과 페이지네이션"
- 응답 상태는 `@ResponseStatus`로 선언, `ResponseEntity` 반환 금지
  - 이유: `ResponseEntity`의 상태가 명세에 미반영, FE가 201을 오류로 오인
  - 본문 없는 API: `@ResponseStatus(HttpStatus.NO_CONTENT)`
- 요청 값은 명세 타입 그대로만 수용
  - 정수 필드의 소수(`2.5`)와 숫자 문자열(`"2"`), enum의 숫자와 빈 문자열은 400 (`spring.jackson` 설정)
  - 문자열 필드의 숫자와 불리언, UUID와 숫자와 불리언 필드의 빈 문자열과 공백 문자열, 중복 JSON 키도 400
    - `JacksonConfig`의 coercion 설정과 `spring.jackson.read.strict-duplicate-detection`
    - 허용 유지: `Double`과 `BigDecimal`의 정수 리터럴, `@JsonValue` enum, 오프셋 포함 ISO 시각, 빈 배열과 객체
    - 미차단: `Instant`, `Duration`, `URI`의 숫자 입력
- 요청 본문 크기: 앞단(nginx `client_max_body_size`)과 WAF는 JSON 본문 크기 제한 불가
  - JSON 문서는 앱이 약 1MB(`spring.jackson.factory.constraints.read.max-document-length`)로 제한, 초과는 400 `VALIDATION_FAILED`
  - 큰 업로드는 multipart로 받고 `spring.servlet.multipart.max-file-size`, `max-request-size`를 업로드 API PR에서 명시
    - 지금은 Boot 기본값(파일 1MB, 요청 10MB), 초과는 413 `PAYLOAD_TOO_LARGE`
  - 폼 본문(`application/x-www-form-urlencoded`)은 받지 않는 API, 한도(2MB, 파라미터 1000개)를 넘기는 요청은 500
    -> 스캐너가 만드는 요청이라 서버에서 처리하지 않고 nginx, WAF에서 차단
- 목록 본문(`List<Item>`)은 최상위로 받지 않고 `@field:Valid val items: List<Item>`을 가진 래퍼 DTO로 수신
  - `List<@Valid Item>`은 원소가 검증되지 않고 조용히 통과
- 호환성을 깨는 변경은 FE와 사전 합의 후 명세 수정

| 동작 | Method | 경로 예시 | 성공 상태 |
|---|---|---|---|
| 목록 조회 | GET | `/members` | 200 |
| 상세 조회 | GET | `/members/{id}` | 200 |
| 생성 | POST | `/members` | 201 |
| 수정 | POST | `/members/{id}/update` | 200 (갱신된 Response 반환), 본문이 필요 없으면 204 |
| 삭제 | POST | `/members/{id}/delete` | 204 |

- POST는 중복 요청 안전성 미보장
  -> 중복이 문제 되는 기능은 DB 제약이나 상태 검증으로 방어

## 예외 처리

오류 응답은 RFC 9457 `application/problem+json` 하나로 통일, 작성 주체는 아래 예외 경로

- 예외 경로
  - MVC 안에서 발생: `GlobalExceptionHandler`
  - 필터 단계의 인증 거절: `SecurityProblemHandler` (보안 참고)
  - `sendError`와 필터 예외 등 ERROR 디스패치: `ContainerErrorController`가 `/error`에서 응답
  - Tomcat이 서블릿 호출 전에 거절한 요청: JSON이 아닌 Tomcat 자체 HTML 응답, 상세는 "보안"의 서블릿 컨테이너(Tomcat) 수준 오류
  - `code`와 `detail`의 상태별 고정 값은 `ProblemDetails.kt`의 `frameworkCode`, `frameworkDetail` 하나로 관리
  - `title`: HTTP 상태 문구(영어), 화면 표시용 아님 (RFC 9457)
  - `detail`: 사용자에게 보여 줘도 되는 한국어 문장

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "입력값을 확인해 주세요.",
  "instance": "/members",
  "code": "VALIDATION_FAILED",
  "fieldErrors": [{ "field": "email", "code": "NotBlank", "message": "이메일을 입력해 주세요." }]
}
```

- 업무 오류: `BusinessException(errorCode)` 발생
  - HTTP 상태와 `code`는 `ErrorCode`가 결정
- 도메인 `ErrorCode`: 도메인 루트 패키지의 enum (`domain/member/MemberErrorCode.kt`), 상수 이름은 `<도메인>_<사유>`
  - `CommonErrorCode`처럼 `ErrorCode`를 구현하고 `code`는 상수 이름, 상수 이름이 곧 API 값이라 변경 금지
  - 예: `MEMBER_NOT_FOUND`(404), `MEMBER_EMAIL_ALREADY_EXISTS`(409)
- 도메인 코드의 `ErrorResponseException`, `ResponseStatusException` 발생 금지, `BusinessException` 사용
  - 처리기가 `detail`, `code`, 속성을 버리고 상태에서 정한 값만 응답
  - `ResponseEntity.status(4xx)`, `response.status = 4xx`(`setStatus`)는 본문 없는 응답
- 클라이언트 입력 오류(본문 검증, JSON 형식, 쿼리 파라미터와 쿼리 DTO, 필수 헤더와 쿠키와 파트)
  - 400, `code`는 `VALIDATION_FAILED`, `fieldErrors` 포함
  - 필드를 특정할 수 없는 경우(JSON 구문 오류 등)는 빈 배열
- `fieldErrors`: 입력 검증 실패(400)에만 포함
  - 구성: `field`, `code`(제약 이름), `message`
  - `field` 경로는 점 표기: `address.city`, `items.0.name`, 맵 값은 `byKey.<키>`
    - 경로의 맵 키는 구조의 일부로 보고 포함, 값은 미포함
    - 헤더, 쿠키, 파트는 어노테이션에 쓴 이름
    - 목록과 맵 본문: 원소 위치를 앞에 부착 (`0.name`, `<키>.name`)
  - 정렬: `field`, `code` 순, 숫자 인덱스도 문자열 순서(`10`이 `2`보다 앞)
  - `field`가 빈 문자열: 폼 전체 오류 (클래스 수준 제약의 `globalErrors`, `code`는 제약 이름)
    - 클래스 수준 제약은 피하고 교차 필드 규칙은 `@AssertTrue` 프로퍼티로 선언해 필드 경로를 확보
  - 입력값과 예외 원문 미포함
  - `code` 값: 제약 이름, `Required`, `InvalidFormat`(본문), `TypeMismatch`(쿼리, 경로, 쿼리 DTO)
    - `Invalid`: 제약 이름을 알 수 없을 때의 안전망, 정상 경로에서는 미발생
  - `message`: 제약 위반은 검증 메시지, 그 밖은 `Required`와 `TypeMismatch` 고정 한국어 문구
- 화면 노출 기준
  - 그대로 표시 가능: `fieldErrors[].message`, 업무 오류의 `detail`
  - 프레임워크 오류(404, 405 등): `detail`은 한국어 고정 문구, 화면 문구는 FE가 `code`로 결정
- 분기 기준은 `code`, HTTP 상태는 보조
  - 고정 `code`: `VALIDATION_FAILED`, `AUTHENTICATION_REQUIRED`, `ACCESS_DENIED`, `DATA_CONFLICT`, `INTERNAL_SERVER_ERROR`, `SERVICE_UNAVAILABLE`
  - 프레임워크 `code`: 명시 표 (`NOT_FOUND`, `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `REQUEST_TIMEOUT`, `CONFLICT`, `PAYLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `TOO_MANY_REQUESTS`, `BAD_REQUEST`), 표 밖의 상태는 `HTTP_<상태>`
    - Spring 열거형 이름에서 유도하지 않음, 표는 `GlobalExceptionHandlerTest`가 고정
  - `BAD_REQUEST`: 입력 값 오류가 아닌 요청 형식 자체 오류 (비정상 URL, 헤더, Content-Length, 메서드)와 `ResponseStatusException(400)`
  - 입력 오류 400을 `BAD_REQUEST`로 내리는 핸들러 추가 금지, `VALIDATION_FAILED`와 `fieldErrors` 사용
  - 표는 [README](README.md)의 "오류 응답"
- 메시지 언어: `spring.web.locale=ko_KR`, `spring.web.locale-resolver=fixed`
  - `Accept-Language`와 JVM 기본 로케일 무시, 검증 어노테이션 기본 메시지가 한국어
  - 명시한 `message`가 우선
  - 요청 처리 밖에서 직접 호출한 `Validator`는 JVM 기본 로케일 사용
- 데이터 접근 예외
  - 낙관적 락 충돌, 비관적 락 실패(락 대기 초과, 교착): 409 `DATA_CONFLICT`, WARN 로그
  - DB 연결 실패와 풀 고갈, 쿼리와 트랜잭션 시간 초과, 일시적 자원 오류: 503 `SERVICE_UNAVAILABLE`, WARN 로그(가장 구체적인 원인 메시지 포함, 스택 없음)
  - FK, NOT NULL, 길이 제약 위반은 500, 업무 코드가 사전 검증
- 미처리 예외: 500과 일반 메시지만 응답, 상세는 로그
  - 프레임워크가 만든 5xx(`HttpMessageNotWritableException` 등)도 스택과 함께 ERROR 로그
  - `BusinessException`은 스택 트레이스를 수집하지 않음, 5xx `ErrorCode`로 던질 때는 원인 파악용 로그 별도 기록
  - 응답 노출 금지: 스택 트레이스, SQL, 토큰, 비밀번호
- 오류 수집(Sentry): 5xx만 전송, 4xx는 제외
  - Security로 다시 던지는 401, 403 예외는 `SentryEventScrubber`가 제외
  - 예외 없이 `sendError`로 만든 5xx는 `error.code`를 메시지로 전송
  - 컨트롤러 이전에 난 오류는 경로 템플릿이 없어 비움, `requestId`로 로그에서 조회
  - 예외를 응답으로 바꾸면 SDK가 잡지 못하므로 5xx를 만드는 처리기에서 `reportServerError(ex, code)` 호출
  - 새 5xx 처리기를 추가하면 같은 호출 추가, `SentryReportingTest`에 사례 추가
  - `sentry.exception-resolver-order`를 최우선으로 변경 금지
    -> 정상 4xx까지 수집
  - `SentryEventScrubber`가 전송 직전에 예외 메시지, 요청, 사용자, breadcrumb 제거, 타입과 스택과 `error.code`와 `requestId`만 전송
    -> 원인 메시지는 `requestId`로 CloudWatch 로그에서 조회
  - 자주 반복되는 정상 흐름은 5xx가 아닌 4xx `ErrorCode`로 정의
    -> 이벤트마다 월 할당량과 힙 사용
- 입력 검증: Request DTO에 `@field:NotBlank` 형태로 선언, Controller에서 `@Valid` 수신
  - `*Request`, `*Query`의 `@Pattern`과 상한 없는 `@Size`는 `message` 필수 (기본 메시지가 정규식과 `2147483647`을 노출)
  - Kotlin 2.4는 `@field:` 생략도 동작, 명시하면 버전과 무관하게 동일
- 필수 값: 비null 타입 선언, 기본값 미지정
  - 누락, JSON `null`: `Required`
  - 형식 오류, 숫자 범위 초과(`Int`에 `99999999999`): `InvalidFormat`, 경로 포함
  - 선택 값만 nullable
  - JSON 파싱 단계 오류라 한 번에 하나만 응답
  - 구문 오류(괄호 누락, 후행 쉼표 등)는 위치와 무관하게 빈 `fieldErrors`
- 알 수 없는 JSON 필드: 무시(Spring Boot 기본 동작)
  -> 엄격 거절 필요 시 FE와 합의 후 변경
- Controller 클래스에 `@Validated` 금지
  - 이유: Spring MVC 내장 검증 대신 AOP 검증 동작
  -> `ConstraintViolationException` 발생, `GlobalExceptionHandler`가 500 응답
- 사용자 입력값의 오류 응답 포함 금지
  - 타입 변환 실패도 값 없이 일반 메시지만 응답

## 보안

기본 차단 구조, 설정은 `global/security`의 `SecurityConfig`

- 기본 차단: `anyRequest().authenticated()`
  - 전역 `permitAll`, `/**` 허용, 무제한 CORS 금지
  - 공개 경로 추가는 경로 단위로 명시, 이유를 PR에 기재 (수정 위치와 테스트는 "첫 도메인 추가 순서")
  - 인증 없는 호출은 없는 경로도 404가 아니라 401 (명세 노출이 켜진 환경(현재 `local`, `dev`)의 문서 경로 제외)
- 공개 경로
  - `POST /auth/kakao/login`, `/auth/refresh`, `/auth/logout`: 로그인 전이나 Access 만료 뒤에 호출
  - `/actuator/health`: 사람용 확인, 인증 없이 200 유지
  - `GET /actuator/health/liveness`: 컨테이너 헬스체크(`healthcheck.sh`) 경로, 인증 없이 200 (DB 상태를 보지 않는 얕은 검사)
  - 그 밖의 health 하위 경로(`readiness`, 끝 `/` 포함)와 actuator는 `denyAll`: 인증 없으면 401, 인증돼도 403
    - 이유: 인증 도입 뒤 노출 설정이 바뀌어도 로그인 사용자에게 `env`, `heapdump`가 열리지 않게 함
    - 공개 경로 추가는 정확한 경로와 메서드 단위, 테스트는 `SecurityChainTest`
  - 명세와 Swagger UI: `springdoc.api-docs.enabled`, `springdoc.swagger-ui.enabled`가 켜진 환경에서만 GET, HEAD 허용
    - 프로파일 이름으로 분기 금지, 새 프로파일은 닫힌 채 시작
    - `prod`는 `application-prod.yaml`에서 `false`로 고정, 켜면 기동 실패
- 오류 응답: 형식은 "예외 처리"와 동일
  - 인증 없음: 401 `AUTHENTICATION_REQUIRED`
  - 인증됨, 권한 부족: 403 `ACCESS_DENIED`
  - `SecurityProblemHandler`가 필터 단계에서 작성, `ErrorCode.toProblemDetail`을 `GlobalExceptionHandler`와 공용
  - `GlobalExceptionHandler`는 `AccessDeniedException`, `AuthenticationException`을 다시 던져 Security가 처리
    - 제거하면 메서드 보안의 거절이 `Exception` 처리기로 가서 500 응답
- 메서드 보안: `SecurityConfig`의 `@EnableMethodSecurity`로 활성, `@PreAuthorize` 사용 가능
  - 테스트 전용 설정에서 켜기 금지: 운영에서 조용히 무시되는 결함이 테스트에 가려짐
- 상태 비저장: 세션, form login, HTTP Basic, logout, 요청 캐시 미사용
- 응답 보안 헤더: Spring Security 기본(`X-Content-Type-Options`, `X-Frame-Options: DENY`, `Cache-Control`)에 `Referrer-Policy: no-referrer`, `Content-Security-Policy: frame-ancestors 'none'` 추가
  - CSP는 프레임 삽입만 제한해 Swagger UI 동작에 영향 없음, `script-src` 등 지시어를 추가하면 문서 경로 확인
- 인증: Access JWT는 `Authorization: Bearer` 헤더, Refresh는 HttpOnly 쿠키
  - 로그인 사용자는 `@AuthenticationPrincipal user: AuthUser`로 수신
  - 만료된 토큰은 401 `AUTH_TOKEN_EXPIRED`, 잘못된 토큰은 401 `AUTH_TOKEN_INVALID`, 공개 경로는 토큰이 잘못돼도 통과
- CSRF: Spring Security의 `csrf`는 비활성, 쿠키를 읽는 `/auth/**` POST는 `AuthCsrfFilter`가 방어
  - 요청 출처와 같은 `Origin`(Swagger UI, 같은 출처 도구)은 통과
  - 다른 출처는 `Origin`이 `app.cors.allowed-origins`에 있고 `X-Requested-With: nugett` 헤더가 있어야 통과, 아니면 403 `AUTH_CSRF_REJECTED`
  - CORS 설정과 독립적으로 검사, 허용 목록이 비어도 같은 출처는 통과하고 다른 출처는 모두 거절
  - 그 밖의 API는 브라우저가 자동 전송하는 인증 수단이 없어 대상 아님
  - 쿠키를 읽는 API는 `/auth/` 아래 POST로만 추가, Access Token을 쿠키로 옮기면 필터 범위를 모든 POST로 확대
  - SameSite만으로는 불충분: 같은 사이트의 다른 서브도메인이 탈취되면 우회
- CORS: `app.cors.allowed-origins`(환경변수 `CORS_ALLOWED_ORIGINS`, 쉼표 구분)의 정확한 origin만 허용
  - `local`은 `http://localhost:3000`, `dev`와 `prod`는 환경변수 주입
  - 코드에 기본 origin 없음, 빈 값은 CORS 비활성
  - 브라우저가 보내는 형태만 허용, 나머지는 기동 실패
    - `*`, 패턴, 경로, 끝 `/`, 대문자, userinfo, 끝 `.` 호스트
    - 기본 포트(`:443`, `:80`), 빈 포트, 범위 밖 포트: 브라우저 Origin과 일치하지 않아 조용히 동작하지 않기 때문
    - `http`는 `localhost`, `127.0.0.1`, `[::1]`만, 그 밖은 `https`
  - 메서드: GET, POST, OPTIONS
  - 헤더: `Content-Type`, `Authorization`, `X-Requested-With`
  - `allowCredentials=true`(Refresh 쿠키), `maxAge` 3600초
    - origin 정확 일치 유지, `allowedOriginPatterns` 금지
  - preflight는 인증 전에 응답, OPTIONS 허용 규칙 추가 금지
  - 거절된 origin은 `CorsFilter`가 403 평문 `Invalid CORS request` 응답, 공통 오류 형식 아님
  - 노출 헤더: `X-Request-Id`
  - `dev`, `prod`에서 허용 origin이 비면 기동 시 WARN 1회 (CORS 비활성 안내)
- 프록시(nginx) 뒤 동작: `server.request.header.forwarded.strategy=web-server`
  - 없으면 서버가 요청을 `http`로 보고 브라우저의 같은 출처 `Origin: https://...`를 CORS로 거절(403), HSTS도 미전송
  - 전제: 컨테이너는 nginx로만 접근(8080 비공개), nginx가 `X-Forwarded-*`를 직접 설정하는 구조
- 서블릿 컨테이너(Tomcat) 수준 오류: 상세는 이 항목에만 기술
  - ERROR 디스패치(`sendError`로 시작)는 `/error`에서 원래 상태 유지
    - 본문은 공통 오류 형식, `ContainerErrorController`가 `Accept`와 무관하게 `application/problem+json` 응답
    - `instance`는 원래 요청 경로, 경로를 알 수 없으면 `/`
    - `/error` 직접 호출은 401, ERROR 디스패치만 `permitAll`, 인증된 사용자의 직접 호출(상태 속성 없음)은 오류 로그 없이 404 `NOT_FOUND`
    - 보안 방화벽 거절(`//`, `;`, `..`)과 알 수 없는 메서드도 ERROR 디스패치를 거쳐 JSON 400 `BAD_REQUEST`
  - `GlobalExceptionHandler`의 모든 응답도 `Content-Type`을 `application/problem+json`으로 고정
    - 이유: 잘못된 `Accept`(`garbage`)를 받으면 Spring이 본문 없이 응답 (spring-framework #24539)
    - 406은 성공 응답의 협상 실패이며 그 오류 본문도 같은 형식
  - Tomcat이 서블릿 호출 전에 거절한 요청은 JSON이 아닌 Tomcat 자체 HTML 응답, 서버 가로채기 미적용
    - 대상: 잘못된 퍼센트 인코딩, 과도한 URI와 헤더, 잘못된 Content-Length, HTTP 버전 거절(505), 지원하지 않는 Transfer-Encoding(501)
    - 서블릿 필터 이전이라 `X-Request-Id`와 보안 헤더 없음, Tomcat 로그 줄의 요청 ID는 `[]`
    - 이 목록은 `ContainerErrorTest`가 고정, Tomcat 업그레이드 시 변동 확인
  - 공통 형식이 아닌 응답
    - Tomcat이 요청 줄이나 헤더 수신 중 시간 초과로 응답 없이 연결을 닫는 경우
    - 응답이 이미 커밋된 뒤의 오류
    - CORS 거절의 403 평문
    - nginx 등 앞단 인프라가 만든 응답
- `UserDetailsServiceAutoConfiguration` 제외: 기본 사용자 생성과 비밀번호 로그 방지
- 명세: 전역 `bearerAuth`, 모든 API에 401과 403 부착
  - 공개 API는 빈 `@SecurityRequirements`를 붙여 `bearerAuth`와 공통 401을 제외 (`SecurityConfig`의 `permitAll`과 함께 수정)

## 요청 ID

`RequestIdFilter`(`global/web`)가 모든 요청에 `X-Request-Id`를 부여

- 최우선 순위, REQUEST, ERROR, ASYNC 디스패치에 적용
- 수신 헤더는 `[A-Za-z0-9._-]{8,64}`일 때만 수용, 그 밖(CRLF, 과도한 길이, 비ASCII)은 버리고 UUID 생성
  - 브라우저 FE는 CORS 허용 헤더에 없어 보낼 수 없음, 게이트웨이와 서버 간 호출용
- 응답 헤더 `X-Request-Id`, MDC `requestId`, 종료 시 MDC 제거
- 로그의 요청 ID
  - `dev`, `prod`: ECS JSON 한 줄(`logging.structured.format.console=ecs`), MDC가 `requestId` 필드로 출력
  - `local`과 테스트: 텍스트 패턴, `logging.pattern.correlation`으로 `[<요청 ID>]` 출력, 요청 밖 로그는 `[]`
  - 로깅 시스템은 JVM 전역, `dev`와 `prod` 프로파일을 `@SpringBootTest`로 띄우면 로그 줄을 검증하는 다른 테스트가 깨지므로 "테스트 기준" 참고
  - 비동기 실행기 스레드는 `TaskDecorator`를 추가하기 전까지 MDC 소실 (텍스트 `[]`, JSON은 필드 부재)
  - Tomcat 단계 로그 줄도 요청 ID 부재
  - Micrometer Tracing 도입 시 `traceId`를 단일 ID로 통합하고 `logging.pattern.correlation` 재검토
- 401, 403, CORS preflight, ERROR 디스패치 응답에도 포함
  - Tomcat 단계 거절은 제외 (필터 이전)
- FE는 오류 화면에 요청 ID를 표시해 문의 접수에 사용

## 목록과 페이지네이션

목록 API의 공통 규칙, 공통 제네릭 클래스는 만들지 않고 도메인마다 DTO를 선언

- 방식: 오프셋 페이지네이션, 피드형 API만 커서 방식을 API마다 결정
- 쿼리 `page`(0부터), `size`(기본 20, 최대 100)
  - 최대 초과는 줄이지 않고 400 `VALIDATION_FAILED`
  - 반복된 파라미터(`size=1&size=2`)는 첫 값 사용, 파라미터 이름의 대소문자(`Page=1`)는 구분해 무시
  - `page`의 상한 없음 (`Int` 범위), 범위 밖은 빈 `items`
  - 빈 값(`page=`), 소수, 범위 초과는 `TypeMismatch` 400, 누락은 기본값
- 응답: 도메인별 `<도메인>ListResponse`
  - 필드: `items`, `page`, `size`, `totalElements`, `hasNext`
  - 빈 목록도 `items: []`
  - `page`는 0 기반 번호
  - 오프셋 방식은 목록마다 count 쿼리가 필요, 비용이 큰 목록과 피드는 커서 방식 예외로 API마다 결정
- 목록 쿼리 DTO(`<도메인>ListQuery`)는 아래 코드를 복사해 도메인마다 선언

```kotlin
data class MemberListQuery(
    @field:Min(0)
    val page: Int = 0,
    @field:Min(1)
    @field:Max(100)
    val size: Int = 20,
)
```

- 정렬은 API가 필요로 할 때만 `sort` 파라미터 추가
  - 형식: `field,asc|desc`, 허용 필드는 정규식 목록으로 고정
  - 예: `@field:Pattern(regexp = "(createdAt|name),(asc|desc)", message = "정렬 형식이 올바르지 않습니다.") val sort: String? = null`
  - 모르는 필드와 방향은 400 `VALIDATION_FAILED`, `fieldErrors[].code`는 `Pattern`
  - 사용자 입력 컬럼명의 쿼리 직접 조합 금지, 허용 필드를 Entity 필드로 매핑
- 공통 `PageResponse<T>` 미사용 이유
  - springdoc이 제네릭 스키마 이름을 `PageResponseMemberResponse`처럼 생성, Orval 타입 이름 불안정
  - 공통 클래스 선제 생성 금지 규칙과 DTO 상속 금지 규칙
  - 도메인마다 추가 필드(합계 등)가 다름
- 공통 쿼리 DTO 미도입 이유: 목록 API가 아직 없고, 도메인별 필터를 담는 `*Query`와 상속 없이 합쳐야 함
  -> 두 번째 목록 API 도입 시 중복이 확인되면 재검토
- Spring Data `Page<T>`, `Pageable` 직접 반환과 수신 금지
  - `Page` 직렬화 구조는 안정 계약이 아님, 변환은 Service에서 `<도메인>ListResponse`로
- `*ListQuery`의 `page`, `size` 제약과 `*ListResponse`의 필드는 `ApiConventionTest`가 선언을 검사

## API 명세

`be/spec/openapi.yaml`은 코드에서 생성하는 OpenAPI 명세이고 FE의 Orval 입력, 직접 수정 금지

```bash
./gradlew generateOpenApi   # be/spec/openapi.yaml 재생성 (Docker 필요)
```

- API를 추가하거나 바꾸면 같은 PR에서 재생성한 파일 커밋
  - `.githooks/pre-push`가 `be/src/main` 변경을 push할 때 재생성해 비교, 다르면 push 중단 (Docker가 꺼져 있으면 건너뛰고 CI가 검사)
  - 다른 PR이 먼저 병합되면 rebase 후 재생성, 충돌은 어느 쪽이든 고른 뒤 재생성
- Feature 명세(`spec/`)의 API 계약은 구현 전 합의용
  -> 구현 뒤 확정 스키마는 `be/spec/openapi.yaml`, 둘이 다르면 명세 수정
- Swagger UI와 명세 엔드포인트는 `springdoc.api-docs.enabled`가 true인 프로파일(현재 `local`, `dev`)에서만 열림, 그 밖은 닫힘
- 공통 오류 응답(`ErrorResponse`): 401(공개 API 제외), 403, 500은 모든 API에, 400은 입력이 있는 API에 자동 부착
  - `X-Request-Id` 응답 헤더(문자열)는 모든 operation의 모든 응답에 자동 선언
  - 404, 409 같은 업무 오류는 API별 `@ApiResponse`로 선언, 생략하면 명세에 미반영
    - 예: `@ApiResponse(responseCode = "409", description = "이메일 중복", content = [Content(mediaType = "application/problem+json", schema = Schema(ref = "#/components/schemas/ErrorResponse"))])`
- 응답 스키마는 `Schema(implementation = Foo::class)`로 클래스를 지정
  -> `Schema(ref = ...)`만 쓰면 springdoc이 `components.schemas`에 등록하지 않아 Orval이 정의 없는 참조로 실패
- CSRF 방어용 `X-Requested-With` 같은 API 입력이 아닌 헤더는 `@Parameters`로 선언하지 않고 설명과 403 응답에 기록
  -> 파라미터로 선언하면 공통 400 응답이 붙고 Orval이 쓰지 않는 인자가 생김

### 명세 규칙

- DTO 이름: 요청 본문 `*Request`, 응답 `*Response`, 쿼리 DTO `*Query`
  - `*Request`, `*Response`는 패키지가 달라도 유일해야 함
    -> 동명 DTO는 스키마 하나로 합쳐져 한쪽 응답이 다른 쪽 스키마를 가리킴
  - `ErrorResponse`, `FieldError`는 공통 스키마 이름이라 사용 금지
- Response
  - 응답에서만 쓰이는 스키마는 모든 필드가 `required` (`null`도 내려보내므로)
  - `@JsonInclude`로 null 생략 금지, DTO 상속과 다형성(`sealed`) 금지
  - Spring Data `Page` 직접 반환 금지, 자체 목록 응답 사용
- Request
  - 기본값이 있는 non-null 필드 금지
    -> springdoc 3.2.1이 `required`로 표시해 서버보다 엄격한 명세가 됨 (springdoc #3463)
  - 선택 필드는 `T?`
- 쿼리 DTO는 자동으로 펼쳐짐 (`@ParameterObject` 불필요), 기본값은 `*Query`에서만 허용
- 컨트롤러 메서드 이름은 전체에서 고유하게 (`createMember`)
  - 이름이 `operationId`가 되어 Orval 함수 이름이 되고, 중복 시 `generateOpenApi` 실패
- 파일 파트(`@RequestPart`, `MultipartFile`)를 받는 핸들러는 `consumes = [MediaType.MULTIPART_FORM_DATA_VALUE]` 선언
  -> 생략하면 springdoc이 본문을 `application/json`으로 내보냄, `ApiConventionTest`가 검사
- 태그는 `com.samsik.domain.<이름>` 패키지의 `<이름>`으로 고정
- 시각은 `Instant`(UTC)로 주고받음, `LocalDateTime` 등 오프셋 없는 타입 금지
  -> FE의 zod `date-time` 검증이 거부
- 날짜만 있는 값(생일, 기념일 등)은 `LocalDate`로 주고받음, `Instant`는 시간대 때문에 날짜가 밀림
  -> `YYYY-MM-DD` 문자열, 명세의 `format: date`
- `Long`(int64)과 `BigDecimal`은 JS `number`
  -> 2^53 초과 ID나 금액이 생기면 문자열 직렬화 결정
- 테스트 전용 컨트롤러는 `com.samsik.fixture` 패키지에 배치
  -> 그 밖에 두면 `generateOpenApi` 실패

## DTO와 Entity

- Request, Response DTO 분리, `data class`와 `val`로 불변 구성
- 도메인의 DTO는 `<도메인>Dto` 클래스 안에 중첩 (예: `AuthDto.SocialLoginRequest`)
  - OpenAPI 스키마 이름에는 안쪽 이름만 쓰이므로 `Login`처럼 줄이지 않고 "명세 규칙"의 이름 유지
- Controller: 검증한 Request DTO를 Service에 그대로 전달
- Service: 유스케이스, 트랜잭션, Entity와 DTO 변환 담당
- Entity의 API 직접 반환 금지
  -> 변환은 DTO `companion object`의 `of`, `from`
  - Entity의 `id`는 `Long?`, Response DTO의 `Long` id는 `requireNotNull(entity.id)`로 변환 (`!!` 금지)
- Repository의 API Request, Response DTO import 금지
- 단순 CRUD는 Entity와 ID 사용, 복잡한 조회 조건이나 Projection에만 조회용 DTO

## Entity와 JPA

- 클래스: 일반 `class` 사용, `data class` 금지
  - `plugin.jpa`, `allOpen` 적용 완료, 신규 어노테이션 추가 시 `build.gradle.kts` 확인
- 상태 변경: 외부 setter 금지, 생성 함수와 의미 있는 메서드 사용
- 식별자: DB 생성 ID 선언 `var id: Long? = null`, setter는 `protected set`
  - `0L` 같은 센티널 값 금지
- 동등성
  - `equals`: ID 기준
  - `hashCode`: 클래스 기준 상수
  - `toString`: 지연 로딩 연관 제외
  -> 필드 전체 기준 `equals`는 상태 변경과 프록시에서 `Set`, `Map` 오동작 유발
- 필수 컬럼은 비null, `lateinit`은 생명주기가 안전한 경우만
- 중복 방지: DB 유니크 제약 필수, Service의 사전 조회는 명확한 오류 응답용
  - 사전 조회 통과 후 경합으로 제약 위반 시 `GlobalExceptionHandler`가 409 `DATA_CONFLICT` 응답
  - 유니크 외 제약 위반은 500
- 조회 성능
  - N+1 판단 근거: SQL 로그와 쿼리 수, 어노테이션 추측 금지
  - 해결 수단: `@EntityGraph`, `JOIN FETCH`, 배치 페치, DTO Projection
  - `FetchType.EAGER` 일괄 적용 금지
  - 컬렉션 fetch join과 페이징 병행 시 트레이드오프 명시
- 지연 로딩: `open-in-view` 비활성, DTO 변환은 Service 트랜잭션 내부
- 연관관계
  - 양방향은 도메인 메서드에서 양쪽 동시 갱신
  - `orphanRemoval`과 cascade remove는 동작이 달라 구분해서 선택
- 벌크 update, delete는 영속성 컨텍스트와 콜백 우회
  -> 이후 조회에서 이전 값 잔존 위험
- 동시 수정이 문제 되는 엔티티는 `@Version` 적용

## 데이터베이스

- 스키마 변경은 `src/main/resources/db/migration`의 Flyway 파일로만 수행, Hibernate는 `validate`만
- 병합된 마이그레이션 파일 수정 금지, 새 파일 추가
- 파일명: `V<번호>__<설명>.sql` (예: `V1__create_member.sql`), 번호는 정수 순증가
  - 두 PR이 같은 번호를 잡으면 나중에 병합하는 PR이 rebase 후 다음 번호로 변경
- ERD: `be/docs/erd`는 마이그레이션에서 생성, 직접 수정 금지
  - 마이그레이션을 추가하면 `scripts/generate-erd.sh`(Docker 필요)로 재생성해 같은 PR에서 커밋
  - `.githooks/pre-push`가 마이그레이션 변경을 push할 때 재생성해 비교, 다르면 push 중단 (Docker가 꺼져 있으면 건너뛰고 CI가 검사)
  - 충돌은 어느 쪽이든 고른 뒤 재생성
  - 관계선은 FK 제약에서, 설명은 `COMMENT ON`에서 생성
- 컬럼 규칙
  - PK: `bigserial`, Entity는 `@GeneratedValue(strategy = GenerationType.IDENTITY)`
  - 시각: `timestamptz`, Entity는 `Instant`
  - 이름: Entity camelCase와 컬럼 snake_case는 Spring Boot 기본 전략이 자동 매핑 (`createdAt`과 `created_at`)
- 접속 정보는 환경변수로 주입, 저장소에 비밀값 미포함
- 쿼리와 트랜잭션 기본 제한 10초(`spring.transaction.default-timeout`), 초과는 503
  - 더 오래 걸리는 작업은 `@Transactional(timeout = ...)`로 명시
  - 연결 옵션(`connectTimeout` 등)은 `DB_URL`이 아니라 `application.yaml`의 `data-source-properties`에 둠
  - `logServerErrorDetail=false`로 제약 위반 로그에 컬럼 값 미포함, 끄지 않기
- 마이그레이션 파일명이 규칙에 어긋나거나 `db/migration`이 없으면 기동 실패

## 테스트 기준

테스트는 제품을 지키는 장치, 지키는 동작이 없는 테스트는 부담

### 원칙

- 테스트 하나는 누군가 깰 만한 동작 하나를 지킴, 지키는 동작을 한 줄로 못 쓰면 삭제
  - 이유: 의미 없는 테스트는 수정 비용과 CI 불신만 키움
- 검증 대상은 공개 동작(HTTP 응답, 설정 결과, 선언 규칙), 내부 구조와 호출 순서와 로그 문구는 제외
  - 예외: 계약인 값(요청 ID 형식, 5xx의 ERROR 수준)
  - 이유: 구현에 묶인 테스트는 동작이 같은 수정에도 깨짐
- 기대값은 문자열과 숫자로 직접 작성, 운영 코드의 상수와 함수로 만들기 금지(헤더 이름 같은 계약 상수는 예외)
  - 이유: 운영 코드가 틀리면 기대값도 같이 틀려 통과
- Spring, Jackson, Hibernate Validator 자체 동작 검증 금지
  - 예외: 우리가 설정으로 바꾼 동작(`spring.jackson.*`, `JacksonConfig`)과 Tomcat 카나리
- 같은 규칙은 가장 싼 한 계층에서만 검증
- 입력 표는 `@ParameterizedTest`(`@MethodSource`, `@CsvSource`), 반복문 금지
  - 이유: 반복문은 첫 실패 뒤 입력을 가려 틀린 입력 식별 불가
- 단언은 실패 원인을 말해야 함
  - 오류 응답은 `assertProblem`으로 `code`, `detail`, `instance`까지, 상태 코드만 비교 금지
  - 비밀 값 누출은 `assertNoLeak`, 조건부 단언(`if (x != null) assert...`) 금지
- 새 테스트는 변이 확인: 운영 코드를 일부러 깨 실패하는지 본 뒤 복구
  - 이유: 항상 통과하는 테스트는 보호가 아니라 착각
  - PIT는 Spring 컨텍스트 테스트에서 삭제한 `csrf`, `cors` 호출을 생존으로 보고해 신뢰 불가, 단위와 슬라이스 테스트에만 사용

### 종류

| 검증 대상 | 유형 | 도구 |
|---|---|---|
| 프로파일 파일 값, 설정 바인딩 | 단위 | `ApplicationContextRunner` + `ConfigDataApplicationContextInitializer` (`ProfileConfigTest`) |
| 보안 체인 배선, 기동 차단 | 단위 | `WebApplicationContextRunner` + `springSecurity()` (`DocsAccessTest`) |
| OpenAPI 커스터마이저, 필수 표시 | 단위 | 손으로 만든 `Operation`, `OpenAPI` (`OpenApiCustomizerTest`) |
| Jackson 입출력, 오류 응답, 검증 메시지 | 통합 | `@IntegrationTest` (MockMvc, `JacksonConventionTest`, `GlobalExceptionHandlerTest`) |
| 보안 체인, CORS, 요청 ID, ERROR 디스패치 | 통합 | `@IntegrationTest` (MockMvc) |
| Tomcat 수준 동작, 헤더 | 통합 | `@IntegrationTest` + `RawHttp` |
| OpenAPI 명세 | 통합 | `@OpenApiTest` |
| 코드 규칙(이름, 선언, 경로) | 스캔 | `ApiConventionTest` 방식 |
| 도메인 규칙 | 단위 | 순수 JUnit |
| Repository, 쿼리 | 통합 | `@DataJpaTest` + Testcontainers |

### 환경

- DB 사용 테스트: H2 대신 Testcontainers의 실제 PostgreSQL, Docker 실행 전제
  - `build.gradle.kts`가 Test 태스크 환경에서 `SPRING*`, `SENTRY_*`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 제거
  - `@Import(TestcontainersConfiguration::class)`를 빼면 접속 정보가 없어 기동 실패, 실제 DB 접속 차단
- 컨텍스트는 `@IntegrationTest`(운영 설정, RANDOM_PORT)와 `@OpenApiTest`(명세와 Swagger UI 켬) 두 개를 공유
  - 컨텍스트 캐시 키는 속성과 프로파일과 웹 환경과 `@Import`의 조합, 새 키마다 기동 시간과 DB 커넥션 풀 추가
  - 속성 하나만 다른 `@SpringBootTest` 추가 금지, 기존 애너테이션에 테스트로 추가하거나 단위 테스트로 대체
  - 슬라이스(`@WebMvcTest`, `@JsonTest`)도 컨텍스트를 하나 더 만들므로 공유 컨텍스트로 충분하면 사용 금지
  - `OpenApiExportTest`는 `generateOpenApi` 전용(`export` 태그), `test`에서 제외
  - Postgres 컨테이너는 `TestcontainersConfiguration`이 JVM당 하나를 공유, `withReuse` 미사용
    - 테스트가 남긴 데이터에 의존 금지, 고유 값(UUID가 든 이메일)이나 `@BeforeEach` 정리로 격리
    - `@Transactional` 롤백은 실서버 호출에 미적용
- fixture(`com.samsik.fixture`): 컨트롤러, 필터, 보안 체인, 산출물과 명세에서 제외, 밖에 두면 `generateOpenApi` 실패
  - `/examples/**`, `/fixtures/**`는 `FixtureSecurityConfig`가 허용, `@WebMvcTest`로 쓰려면 `@Import(FixtureSecurityConfig::class)` 필수
  - 운영 경로(`/members` 등): `@WebMvcTest`는 Boot 기본 체인이 CSRF로 403 응답, `@IntegrationTest`와 `with(user(...))` 또는 `@WithMockUser` 사용
  - 보호 경로와 권한은 `/secured/**`, 운영 체인에 테스트용 경로나 역할 규칙 추가 금지
  - Tomcat과 ERROR 디스패치는 MockMvc 재현 불가, `RawHttp`와 `fixture/Fixtures.kt`의 `FixtureFilters` 사용
  - Spring Boot 4의 테스트 보안 자동 구성은 `spring-boot-starter-security-test` 의존

### 제품을 해치는 테스트와 금지 패턴

- 운영 코드를 테스트에 맞춘 변형: 테스트 전용 메서드와 플래그, 가시성 완화, `if (test)` 분기, 테스트 설정에서만 켠 메서드 보안
- 운영과 다른 공유 설정: `@IntegrationTest`의 `server.tomcat.connection-timeout=1s`, 고정 CORS origin, 가짜 Sentry DSN과 메모리 전송(`SentryTestConfiguration`)이 유일한 예외, 새 차이 추가 금지
  - 1초 제한은 Tomcat 시간 초과 테스트용, 컨텍스트 분리를 피하려 전체에 적용
- `dev`, `prod` 프로파일의 `@SpringBootTest` 기동
  - 구조화 로그가 JVM 전역 로깅 시스템을 바꿔 로그 줄을 검증하는 다른 테스트가 실행 순서에 따라 깨짐
  - 프로파일 파일 값은 `ProfileConfigTest`, 속성 조합의 기동 차단은 `DocsAccessTest`의 `WebApplicationContextRunner`
- JVM 전역 부작용: `Locale.setDefault`(`finally` 복구와 `@ResourceLock(Resources.LOCALE)`), 시스템 속성
- 시간 의존: `Thread.sleep`, 1초보다 짧은 시간 가정 금지, 클라이언트 읽기 제한은 넉넉히(`RawHttp` 8초), 클라이언트 시간 초과를 "연결 종료"로 간주 금지
- 허위 보호: fixture가 만든 값 재검증, 컨텍스트 로드만 확인, 협력자 호출 순서 검증용 Mock, `@DirtiesContext`
- Tomcat 카나리: `ContainerErrorTest`의 HTML 응답 목록과 시간 초과 테스트
  - Tomcat 업그레이드로 실패하면 "보안"의 목록 갱신, 항상 실행해야 업그레이드를 잡으므로 태그 분리 미사용(합계 약 3초)

### 리뷰 체크리스트 (테스트 PR)

- 깨질 변경을 한 줄로 설명 가능한 테스트
- 구현만 바꾸고 동작이 같으면 통과하는 테스트
- 운영 코드에서 오지 않은 기대값
- 다른 계층에 같은 검증이 없는 테스트
- 새 `@SpringBootTest` 없이 기존 `@IntegrationTest`, `@OpenApiTest`, 단위 테스트로 해결
- 운영 코드를 깨서 실패를 확인한 변이 확인
- Testcontainers뿐인 DB 접속, 복구한 전역 상태

### 근거

- 공개 동작 검증, 취약한 테스트: [Software Engineering at Google ch.12](https://abseil.io/resources/swe-book/html/ch12.html), [Test Desiderata](https://testdesiderata.com/)
- 커버리지와 Mock: [Fowler, Test Coverage](https://martinfowler.com/bliki/TestCoverage.html), [Fowler, Mocks Aren't Stubs](https://www.martinfowler.com/articles/mocksArentStubs.html), [Khorikov, 리팩터링 내성](https://khorikov.org/posts/2020-03-26-private-methods-encapsulation)
- 국내 사례: [토스 서버 테스트 전략](https://toss.tech/article/test-strategy-server), [우아한형제들](https://techblog.woowahan.com/14874)
- 도구: [Spring 컨텍스트 캐시](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/ctx-management/caching.html), [Boot Testcontainers](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html), [JUnit 파라미터 테스트](https://docs.junit.org/current/user-guide/), [PIT](https://pitest.org/)

## 첫 도메인 추가 순서

1. 패키지: `domain/<도메인>/` 아래 필요한 계층만 생성, `<Domain>ErrorCode.kt`는 도메인 루트
2. 마이그레이션: `src/main/resources/db/migration/V1__create_<도메인>.sql`, 컬럼 규칙은 "데이터베이스"
3. Entity, Repository, Service, DTO: "DTO와 Entity", "Entity와 JPA"
   - Response DTO 변환은 `requireNotNull(entity.id)`
4. Controller: 메서드 이름은 전체에서 고유, 업무 오류는 `@ApiResponse` 선언 (404, 409 예시는 "API 명세")
5. 보안: 기본은 인증 필요, 가입 같은 공개 API만 `SecurityConfig.authorizeHttpRequests`의 `authorize(anyRequest, authenticated)` 앞에 경로와 메서드 단위로 `permitAll` 추가, Controller에 빈 `@SecurityRequirements` 선언
   - 이유를 PR에 기재, 인증 없는 호출이 성공하는지 확인하는 테스트 추가
6. 테스트
   - 운영 경로는 `@IntegrationTest` + `with(user(...))` 또는 `@WithMockUser`
   - 데이터는 고유 값이나 정리 코드로 격리 ("테스트 기준")
7. `./gradlew generateOpenApi`로 API 명세, `scripts/generate-erd.sh`로 ERD 재생성 후 커밋

## 작업을 마치기 전에

- 기능 작업은 `spec/`의 명세(시나리오, 비즈니스 규칙, 완료 조건) 선독
- `./gradlew spotlessCheck build` 통과 확인
- API를 바꿨다면 `./gradlew generateOpenApi`로 명세 재생성
  - 포맷 불일치 시 `./gradlew spotlessApply` 실행
- 마이그레이션을 바꿨다면 `scripts/generate-erd.sh`로 ERD 재생성
