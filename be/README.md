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
| `SPRING_PROFILES_ACTIVE` | `local`, `dev`, `prod` | 미설정 |
| `DB_URL` | JDBC URL | 미설정 |
| `DB_USERNAME` | DB 사용자 | 미설정 |
| `DB_PASSWORD` | DB 비밀번호 | 미설정 |
| `SERVER_PORT` | 서버 포트 | `8080` |
| `DB_PORT` | `compose.yaml`의 호스트 포트 | `5432` |

- 모든 프로파일에서 `DB_*` 기본값 미설정
  -> 미주입 시 기동 실패

## 검증

```bash
./gradlew spotlessApply   # 포맷 적용
./gradlew spotlessCheck   # 포맷 확인
./gradlew build           # 컴파일 + 테스트 (Docker 필요)
```

- 테스트는 Testcontainers로 PostgreSQL 실행, Docker 실행 필수
- DB 스키마 변경은 Flyway 마이그레이션(`src/main/resources/db/migration`)으로만 수행, Hibernate는 `validate`만
