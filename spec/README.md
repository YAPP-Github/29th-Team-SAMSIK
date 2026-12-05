# 명세 작성 규칙

FE와 BE가 구현 전에 합의하는 문서다. PRD를 바탕으로 Epic과 Feature 단위의 결정을 남긴다.

## 위치와 이름

```
spec/
├─ _templates/           epic.md, feature.md
└─ SAM-6-dev-env/        Epic 하나 = 폴더 하나 (Jira Epic key + 짧은 영문 이름)
   ├─ epic.md            Epic 명세
   └─ SAM-12-login.md    Feature 명세 (Jira Spec 티켓 key + 짧은 영문 이름)
```

- Epic 폴더와 Feature 파일 이름은 Jira key로 시작한다.
- Feature 명세는 파일 하나에 쓴다. 화면, API 계약, 예외, 완료 조건을 함께 둔다.
- API 계약의 형식(표, `openapi.yaml` 등)은 BE가 정한다.

## 흐름

1. Jira에 Spec 티켓을 만든다. Epic 명세는 Epic 티켓 key를 쓴다.
2. `_templates/`를 복사해 명세를 쓰고 PR을 올린다.
3. FE 1명과 BE 1명이 승인해야 병합된다 (필수 체크 `spec-approval`).
4. 병합되면 Spec 티켓은 Done이 된다.

## 쓰는 법

- 결정은 이유와 함께 쓴다. 버린 안이 중요하면 한 줄로 남긴다.
- 정하지 못한 것은 "열린 질문"에 남기고, 정해지면 "결정"으로 옮긴다.
- 완료 조건은 확인할 수 있게 쓴다. Ready To Deploy 전환 전 검증의 기준이 된다.
