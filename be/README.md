# BE

Kotlin + Spring Boot 싱글 모듈 앱이다. 브랜치, 커밋, PR 같은 저장소 공통 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다.

코드 작성 규칙은 [AGENTS.md](AGENTS.md)에 있다. BE 전용 스킬은 `be/.claude/skills/`에 둔다.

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
| `SPRING_PROFILES_ACTIVE` | `local`, `dev`, `prod` | 없음 |
| `DB_URL` | JDBC URL | 없음 |
| `DB_USERNAME` | DB 사용자 | 없음 |
| `DB_PASSWORD` | DB 비밀번호 | 없음 |
| `SERVER_PORT` | 서버 포트 | `8080` |
| `DB_PORT` | `compose.yaml`의 호스트 포트 | `5432` |

모든 프로파일에서 `DB_*`는 기본값이 없다. 값을 주입하지 않으면 기동에 실패한다.

## 검증

```bash
./gradlew spotlessApply   # 포맷 적용
./gradlew spotlessCheck   # 포맷 확인
./gradlew build           # 컴파일 + 테스트 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL을 띄운다. Docker가 켜져 있어야 한다.
- DB 스키마는 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 바꾼다. Hibernate는 `validate`만 한다.
