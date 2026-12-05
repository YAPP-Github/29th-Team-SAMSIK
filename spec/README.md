# spec

FE와 BE가 합의하는 명세를 둔다. **명세 PR이 병합되면 합의가 끝난 것**으로 본다.

## 구조

```
spec/
  _templates/          # epic.md, feature.md
  SAM-10-onboarding/   # Epic 하나 = 폴더 하나 (Jira Epic key)
    epic.md
    login.md           # Feature 명세
  decisions/           # 여러 Epic에 걸치는 결정 (인증 방식, 에러 형식 등)
```

## 흐름

1. PM이 PRD를 작성한다.
2. FE 또는 BE가 `_templates/`를 복사해 명세 PR을 올리고, 양쪽이 리뷰한다.
3. 병합 후 `[FE]`·`[BE]` Dev 티켓을 만들고 명세 링크를 건다.
4. 구현 중 상대방 코드가 바뀌어야 하면 명세를 고치는 PR을 먼저 올린다.

## 규칙

- PRD는 복사하지 않고 링크한다.
- 결정은 맥락과 함께 명세 안의 "결정" 섹션에 남긴다. 여러 Epic에 걸치는 결정만 `decisions/`에 둔다.
- 명세만 고치는 브랜치는 티켓 key 없이 `spec/onboarding`처럼 만든다. Epic key를 넣으면 Jira 자동화가 Epic 상태를 옮긴다.
