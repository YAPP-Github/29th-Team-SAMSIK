---
name: jira
description: 삼식이 Jira(SAM 프로젝트)에서 티켓을 만들고, 작업을 시작하고(담당자 지정과 브랜치 생성), 상태를 옮기고, QA가 끝난 티켓을 검증해 Ready To Deploy로 넘긴다. "티켓 만들어", "지라 이슈 생성", "SAM-30 작업 시작", "브랜치 따줘", "이거 RTD로", "QA 끝난 거 배포 대기로", "상태 바꿔" 같은 요청이나, 티켓 key 없이 작업을 시작하려는 상황이면 이 스킬을 쓴다.
---

# Jira 작업

삼식이 팀 Jira를 다룬다. Atlassian 연결(MCP)이 필요하다. 연결이 없으면 사용자에게 Claude에 Atlassian을 연결해 달라고 안내하고 멈춘다.

| 항목 | 값 |
|---|---|
| 사이트 | samsik.atlassian.net (cloudId `c11f1c58-d012-4aa1-81d4-013ba6034f83`) |
| 프로젝트 | SAM |
| 유형 | Dev(기능), Bug(버그), Spec(명세), Epic(기능 묶음), Subtask |
| 상태 | Backlog → Todo → In Dev → Code Review → Ready For QA → Ready To Deploy → Done |

티켓 생성, 상태 전환, 댓글은 팀 보드에 바로 보이는 작업이다. 실행 전에 무엇을 할지 한 번 보여주고 확인을 받는다.

## 1. 티켓 만들기

- **제목**: FE 작업이면 `[FE] `, BE 작업이면 `[BE] `로 시작한다. Jira 규칙이 같은 이름의 라벨을 붙인다. 공통 작업은 접두어 없이 쓴다.
- **유형**: 기능은 Dev, 버그는 Bug, 명세는 Spec. Epic은 사용자가 명시할 때만 만든다.
- **상위 Epic**: 어느 Epic 아래인지 묻거나 대화에서 찾는다. 모르면 비워 두지 말고 물어본다.
- **설명**: 개요식으로 짧게. 팀원이 티켓만 보고 무엇을 하는지 알 수 있어야 한다.
  ```
  ## 목표
  - 무엇을 왜
  ## 작업 내용
  - 
  ## 완료 조건
  - 확인할 수 있는 문장으로
  ```
  Bug는 `증상 / 원인(알면) / 재현 방법 / 완료 조건`으로 쓴다.
- **담당자와 스프린트는 넣지 않는다.** Jira 규칙이 담당자(비어 있으면 만든 사람)와 진행 중 스프린트를 자동으로 채운다. 다른 사람에게 맡길 때만 담당자를 지정한다.

## 2. 작업 시작

1. 티켓 담당자를 현재 사용자로 지정한다 (이미 본인이면 건너뜀).
2. 최신 main에서 `SAM-n-짧은-영문-이름` 브랜치를 만든다. key가 있어야 Jira가 In Dev로 옮긴다. 작업 종류(feat, fix)는 브랜치가 아니라 커밋에 쓴다.
   ```
   git fetch origin && git switch -c SAM-30-login origin/main
   git push -u origin HEAD
   ```
   함께 출시할 기능이면 `epic/SAM-n-...` 브랜치에서 딴다.
3. 원격에 push된 뒤 티켓이 In Dev로 바뀌었는지 확인한다.

## 3. 상태 옮기기

자동으로 옮겨지는 단계는 직접 옮기지 않는다. 자동화가 실패했을 때만 이유를 확인한 뒤 옮긴다.

| 전환 | 누가 |
|---|---|
| → In Dev | 브랜치 생성 시 자동 |
| → Code Review | PR 등록 시 자동 |
| → Ready For QA | PR 병합 시 자동. `fe/`·`be/` 앱 코드를 바꾸지 않은 PR(명세, CI, 스킬, 문서)은 바로 Done |
| Ready For QA → Ready To Deploy | **검증 후 이 스킬** (아래 4번) |
| Ready To Deploy → Done | 배포 시 (배포 자동화 전까지는 수동) |

## 4. Ready To Deploy 전환 (검증 후)

QA가 끝난 티켓을 AI가 검증하고 통과한 것만 넘긴다. 자세한 순서는 `references/rtd.md`를 읽고 따른다.
