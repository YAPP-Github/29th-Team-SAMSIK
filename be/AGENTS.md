# BE 코드 작성 규칙

`be/`에서 AI 도구와 사람이 같이 따르는 기준이다. 브랜치, 커밋, PR, 명세 같은 저장소 공통 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다. 실행 방법과 환경변수는 [README](README.md)에 있다.
규칙은 놓칠 수 있지만 테스트와 CI는 놓치지 않는다. 같은 실수가 반복되면 여기에 규칙을 추가한다.

## 스택

Kotlin · Spring Boot 4.2 · Java 25 · Gradle · PostgreSQL · Flyway · Spotless(ktlint)

- 인증(Spring Security)은 아직 도입하지 않았다. 정해지면 별도 작업으로 추가한다.
- 의존성은 처음 쓰는 기능 PR에서 추가한다. 쓰지 않는 의존성과 공통 추상 클래스를 미리 만들지 않는다.

## 패키지

싱글 모듈이고 기본 패키지는 `com.samsik`이다. 도메인 단위로 묶고 안에서 계층을 나눈다.

```
com.samsik/
  global/exception/       공통 예외 처리
  domain/<도메인>/
    controller/  service/  repository/  entity/  dto/
```

- 도메인 이름은 명세의 도메인을 따른다. 기능을 지울 때 도메인 폴더 하나를 지우면 끝나야 한다.
- 실제 코드가 없는 패키지는 만들지 않는다. 필요할 때 만든다.
- Controller는 Repository에 직접 접근하지 않는다. 업무 처리는 Service가 한다.
- 다른 도메인의 데이터는 그 도메인의 Service를 통해서만 쓴다. 다른 도메인의 Repository나 Entity를 직접 쓰지 않는다.
- 테스트는 본 코드와 같은 패키지 구조를 따른다.

## API

- GET은 조회만 한다. 업무 상태를 바꾸지 않는다.
- POST는 생성, 수정, 삭제, 로그인 같은 업무 동작에 쓴다.
- PUT, PATCH, DELETE는 쓰지 않는다. 수정과 삭제는 경로로 구분한다.
- 경로는 소문자 복수형 kebab-case이고 `/api` 접두어와 URL 버전을 쓰지 않는다.
- 성공 응답은 Response DTO를 그대로 반환한다. 공통 성공 Wrapper를 쓰지 않는다.
- 호환성을 깨는 변경은 FE와 먼저 합의하고 명세를 고친다.

| 동작 | Method | 경로 예시 | 성공 상태 |
|---|---|---|---|
| 목록 조회 | GET | `/members` | 200 |
| 상세 조회 | GET | `/members/{id}` | 200 |
| 생성 | POST | `/members` | 201 |
| 수정 | POST | `/members/{id}/update` | 200 또는 204 |
| 삭제 | POST | `/members/{id}/delete` | 204 |

POST는 중복 요청에 안전하지 않다. 중복이 문제 되는 기능은 DB 제약이나 상태 검증으로 막는다.

## 예외 처리

오류 응답은 RFC 9457 `application/problem+json` 하나로 통일한다. `GlobalExceptionHandler`가 처리한다.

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

- 업무 오류는 `BusinessException(errorCode)`를 던진다. HTTP 상태와 `code`는 `ErrorCode`가 정한다.
- 도메인의 `ErrorCode`는 그 도메인 패키지에 enum으로 둔다. 이름은 `<도메인>_<사유>`다. 예: `MEMBER_NOT_FOUND`(404), `MEMBER_EMAIL_ALREADY_EXISTS`(409)
- `fieldErrors`는 입력 검증 실패(400)에만 넣는다. `field`, `code`(제약 이름), `message`로 구성하고 입력한 값은 담지 않는다.
- 처리하지 못한 예외는 500과 일반 메시지만 응답하고 상세는 로그에 남긴다. 스택 트레이스, SQL, 토큰, 비밀번호를 응답에 담지 않는다.
- 입력 검증은 Request DTO에 `@field:NotBlank`처럼 `@field:`를 붙이고 Controller에서 `@Valid`로 받는다.
- Controller 클래스에 `@Validated`를 붙이지 않는다. 붙이면 Spring MVC 내장 검증 대신 AOP 검증이 동작해 `ConstraintViolationException`이 나고 공통 처리기가 500으로 응답한다.
- 사용자가 보낸 값을 오류 응답에 담지 않는다. 타입 변환 실패도 값 없이 일반 메시지만 응답한다.

## DTO와 Entity

- Request와 Response DTO를 나눈다. `data class`와 `val`로 불변하게 만든다.
- Controller는 검증한 Request DTO를 Service에 그대로 넘긴다.
- Service가 유스케이스, 트랜잭션, Entity와 DTO 변환을 맡는다.
- Entity를 API로 반환하지 않는다. 변환은 DTO의 `companion object`에 `of`나 `from`으로 둔다.
- Entity는 `data class`로 만들지 않는다. 외부 setter를 열지 않고 생성 함수와 의미 있는 메서드로 상태를 바꾼다.
- Repository는 API Request와 Response DTO를 import하지 않는다.
- 단순 CRUD는 Entity와 ID를 쓰고, 복잡한 조회 조건이나 Projection이 필요할 때만 조회용 DTO를 둔다.

## 데이터베이스

- 스키마는 `src/main/resources/db/migration`의 Flyway 파일로만 바꾼다. Hibernate는 `validate`만 한다.
- 이미 병합된 마이그레이션 파일은 고치지 않고 새 파일을 추가한다.
- 접속 정보는 환경변수로 받는다. 저장소에 비밀값을 두지 않는다.

## 테스트

- DB가 필요한 테스트는 H2 대신 Testcontainers의 실제 PostgreSQL을 쓴다. Docker가 필요하다.
- Controller 계약은 `@WebMvcTest`로 확인한다. 예시는 `global/exception`의 테스트에 있다.
- 실제 DEV, PROD DB나 개인 비밀값에 의존하는 테스트를 만들지 않는다.

## 작업을 마치기 전에

- 기능 작업은 `spec/`의 명세(시나리오, 비즈니스 규칙, 완료 조건)를 먼저 읽고 시작한다.
- `./gradlew spotlessCheck build`가 통과해야 한다. 포맷이 어긋나면 `./gradlew spotlessApply`로 고친다.
