# SAMSIK

YAPP 29기 삼식이 팀 저장소. FE와 BE를 한 저장소에서 관리하고, FE와 BE가 합의한 명세(`spec/`)를 기준으로 개발한다.

## 구조

| 경로 | 내용 |
|---|---|
| `spec/` | FE·BE가 합의하는 명세. PRD 근거, 사용자 흐름, 수용 기준, API 계약, 결정 |
| `fe/` | 프론트엔드. FE 내부 설계는 `fe/docs/` |
| `be/` | 백엔드. BE 내부 설계는 `be/docs/` |
| `.claude/skills/` | 공통 AI 스킬. FE·BE 전용은 각 폴더의 `.claude/skills/` |

상대방 코드가 바뀌어야 하는 내용은 `spec/`에, 한쪽만 알면 되는 내용은 각자 `docs/`에 둔다.

## 브랜치

- 기능: `feat/SAM-12-login` (Jira 티켓 key 필수) → main으로 PR
- 명세: `spec/SAM-15-onboarding` (Spec 티켓 key) → main으로 PR
- 여러 기능을 한 번에 출시: `epic/SAM-3-onboarding`에 모은 뒤 main으로 PR
- `int`: 개발 서버 확인용. 언제든 병합할 수 있고, main으로 병합하지 않으며 int에서 브랜치를 따지 않는다.
- 병합은 merge commit만 사용한다 (squash·rebase 비활성화).

## Jira (SAM 프로젝트)

- 티켓 제목은 `[FE]` 또는 `[BE]`로 시작한다. 라벨이 자동으로 붙는다.
- 티켓 유형: Dev, Bug, Spec(명세 합의), Epic
- 브랜치 생성 → In Dev, main·epic/*로 PR 생성 → Code Review, 병합 → Ready For QA (Spec은 Done)
