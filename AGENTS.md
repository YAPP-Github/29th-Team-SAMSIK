# 삼식이 저장소 규칙

FE와 BE가 함께 쓰는 저장소다. 사람과 AI 에이전트 모두 이 규칙을 따른다.

## 구조

| 위치 | 내용 | 리뷰 |
|---|---|---|
| `spec/` | FE·BE가 합의하는 명세. 작성 규칙은 `spec/README.md` | FE 1명 + BE 1명 승인 |
| `fe/` | FE 앱. 내부 구조는 FE가 정한다 | FE 1명 승인 |
| `be/` | BE 앱. 내부 구조는 BE가 정한다 | BE 1명 승인 |
| `.claude/skills/` | 공통 스킬 | 작성자가 지정한 1명 승인 |
| `fe/.claude/skills/`, `be/.claude/skills/` | FE·BE 전용 스킬 | 각 파트 1명 승인 |
| `.github/` | CI, 자동화, 코드 오너 | 작성자가 지정한 1명 승인 |

## 작업 흐름

1. Jira 티켓을 만든다. 담당자와 진행 중 스프린트는 자동으로 들어간다.
2. main에서 `SAM-n-짧은-이름` 브랜치를 만든다. 예: `SAM-30-login`
3. 커밋하고 main으로 PR을 올린다. 함께 출시할 기능은 `epic/SAM-n-...` 브랜치로 모았다가 main으로 올린다.
4. 코드 오너 승인 뒤 merge commit으로 병합한다.

공통 파일(`fe/`·`be/`·`spec/` 밖)은 코드 오너가 없어 리뷰 요청이 자동으로 가지 않는다. 이런 PR은 Draft로 열고 리뷰어를 지정한 뒤 Ready for review로 바꾼다. 디스코드 멘션은 Ready로 바꿀 때 지정된 리뷰어에게 간다.

개발 서버 확인은 `int` 브랜치에 언제든 병합한다. `int`는 main으로 병합하지 않는다.

## 형식

- 브랜치: `SAM-n-짧은-이름`. 작업 종류(feat, fix)는 브랜치가 아니라 커밋에 쓴다. `epic/`과 `int`만 역할을 나타내는 접두어로 쓴다.
- 커밋: `SAM-n 종류: 내용`. 예: `SAM-30 feat: 로그인 화면 추가`
- PR 제목: `SAM-n 제목`. 예: `SAM-30 로그인 화면`
- PR 본문: 템플릿(`.github/pull_request_template.md`)을 채운다.

커밋 key는 hook이 브랜치 이름에서 찾아 자동으로 붙인다. 클론한 뒤 한 번 켠다.

```
git config core.hooksPath .githooks
```

## 명세 우선 (Spec-Driven Development)

Spec-Driven Development(SDD) 중 spec-anchored 방식을 따른다. 명세를 버리지 않고 저장소에 남겨, 기능이 바뀌면 명세도 함께 고친다.

1. 기능 개발 전에 `spec/`에 명세(무엇·왜, 비즈니스 규칙, 완료 조건)를 쓰고 FE·BE가 합의한다.
2. 구현은 명세를 기준으로 한다. 구현 중 명세와 달라져야 하면 명세를 먼저 고친다.
3. Ready To Deploy 전환 전에 명세의 완료 조건으로 검증한다.

참고: [Understanding Spec-Driven-Development](https://martinfowler.com/articles/exploring-gen-ai/sdd-3-tools.html), [GitHub Spec Kit](https://github.github.com/spec-kit/)

## 스킬

| 스킬 | 하는 일 |
|---|---|
| `spec` | `spec/`에 Epic·Feature 명세 작성 |
| `jira` | 티켓 생성, 작업 시작(브랜치), 상태 전환, 검증 후 Ready To Deploy 전환 |
| `commit` | 커밋 메시지 규칙에 맞춰 커밋 |
| `pr` | PR 제목·본문을 규칙에 맞춰 PR 생성 |
| `fe-verify`, `be-verify` | Ready To Deploy 전 검증. 검증 방법은 FE·BE가 각자 채운다 |
