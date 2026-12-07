# 명세 작성 규칙

FE와 BE가 구현 전에 합의하는 문서다. PRD를 바탕으로 Epic과 Feature 단위의 결정을 남긴다.

## 위치와 이름

```
spec/
├─ _templates/           epic.md, feature.md
└─ SAM-40-signup/        Epic 하나 = 폴더 하나 (Jira Epic key + 짧은 영문 이름)
   ├─ epic.md            Epic 명세
   └─ SAM-41-terms.md    Feature 명세 (Jira Spec 티켓 key + 짧은 영문 이름)
```

- Epic 폴더와 Feature 파일 이름은 Jira key로 시작한다.
- Feature 명세는 파일 하나에 쓴다. 화면, API 계약, 예외, 완료 조건을 함께 둔다.
- API 계약의 형식(표, `openapi.yaml` 등)은 BE가 정한다.

## 흐름

1. Jira에 Spec 티켓을 만든다. Epic 명세는 Epic 티켓 key를 쓴다.
2. `_templates/`를 복사해 명세를 쓰고 PR을 올린다.
3. FE 1명과 BE 1명이 승인한 뒤 병합한다. 시스템이 막지는 않으니 디스코드의 "합의 완료" 메시지를 확인하고 병합한다.
4. 병합되면 Spec 티켓은 Done이 된다.

## 쓰는 법

- 명세는 "무엇을, 왜"를 쓴다. 어떻게 만들지는 FE 화면, BE API 계약 섹션에만 둔다.
- 사용자 시나리오는 Given/When/Then으로, 비즈니스 규칙은 `BR-001`처럼 번호를 붙여 쓴다.
- 완료 조건(`AC-001`)은 시나리오나 규칙 번호와 연결하고, 통과·실패를 판단할 수 있게 쓴다. Ready To Deploy 전환 전 검증의 기준이 된다.
- 결정은 이유와 함께 쓴다. 버린 안이 중요하면 한 줄로 남긴다.
- 모르는 것은 추측으로 채우지 않는다. 본문에 `[확인 필요: 질문]`으로 표시하고 "열린 질문"에 모은다. 정해지면 "결정"으로 옮긴다.
- 자료가 없어서 기본값으로 정한 것은 "가정"에 남긴다.
