# FE 코드 작성 규칙

`fe/`에서 AI 도구와 사람이 같이 따르는 기준이다. 브랜치, 커밋, PR, 명세 같은 저장소 공통 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다. 결정 배경은 기술 결정 문서(ADR)에 있다.
규칙은 놓칠 수 있지만 lint와 CI는 놓치지 않는다. 같은 실수가 반복되면 여기에 규칙을 추가한다.

## 스택

Next.js 16 (App Router) · React 19 · TypeScript · Tailwind v4 · Node 26 · pnpm

서버 데이터는 TanStack Query로 가져온다.

아래 도구는 처음 쓰는 기능 PR에서 설치한다.

- 폼: React Hook Form + zod
- 여러 화면이 공유하는 클라이언트 상태: Zustand

## 렌더링

- 정적 내보내기(`output: "export"`)로 빌드해 S3 + CloudFront에 배포한다. 서버가 없으므로 요청이 올 때 서버에서 도는 코드는 쓸 수 없다.
- 사용자별 데이터와 처리는 클라이언트에서 한다.
- 빌드 때 정해지지 않는 동적 경로(`/posts/[id]`)는 만들지 않는다. 고정 경로와 쿼리(`/posts?id=1`)로 받아 클라이언트에서 처리한다.
- 어떤 기능이 되는지 헷갈리면 `node_modules/next/dist/docs/app/guides/static-exports.md`의 "Unsupported Features"를 보고, 최종 판단은 `pnpm build`에 맡긴다.

## 스타일

- Tailwind 클래스만 쓴다. 색, 글자 크기, 모서리는 토큰에 있는 것만 쓸 수 있고, 없는 클래스는 lint 에러다.
- `src/app/tokens.css`는 Figma DS CORE에서 만든 파일이다. 직접 고치지 않고 `ds-sync` 스킬로 다시 만든다. 이름은 Figma와 같다(`bg-gray-100`, `text-body-1`, `rounded-r4`).
- 용도가 정해진 색은 `src/app/globals.css`의 별칭(`foreground`, `danger`)을 쓴다. Figma에 아직 용도별 색이 없어 별칭은 FE가 정한 것이다.
- 글자 크기 클래스에 행간과 자간이 들어 있다. 두께는 Figma 스타일에 있는 것만 고른다. 예: `Heading 2/Semibold`는 `text-heading-2 font-semibold`, `Regular`는 `font-normal`.
- 간격은 Tailwind 기본 단위를 쓴다(1 = 4px). Figma `Spacing/16`은 `p-4`다. 이름을 맞추면 `p-4`가 4px로 바뀌므로 토큰을 만들지 않는다.
- 임의 값(`bg-[#123456]`)은 lint 에러다. 토큰이 필요하면 PD가 Figma에 추가한 뒤 `ds-sync`를 돌린다.
- Dialog, Select처럼 동작이 어려운 컴포넌트는 직접 만들지 말고 headless 라이브러리를 붙인다(팀과 먼저 상의).

## 코드 원칙

[Frontend Fundamentals](https://frontend-fundamentals.com/code-quality/code/)의 "변경하기 쉬운 코드"를 따른다. 이유와 예시는 링크에 있고, 여기에는 팀이 고른 것만 쓴다.

### 폴더: 함께 수정되는 코드는 같은 폴더에

```
src/
  app/                라우트. 여러 도메인을 조합한다
  domains/<도메인>/    그 도메인에서만 쓰는 코드 (components, hooks, utils …)
  api/                API 요청 함수(fetcher)와 생성된 코드(generated)
  components/         여러 도메인이 같이 쓰는 UI
  hooks/              여러 도메인이 같이 쓰는 hook
  utils/              여러 도메인이 같이 쓰는 함수
```

- 도메인 이름은 명세의 도메인을 따른다. 기능을 지울 때 도메인 폴더 하나를 지우면 끝나야 한다.
- 도메인은 다른 도메인을 import하지 않는다. 공통 폴더는 도메인을 import하지 않는다. 둘 다 lint가 막는다.
- 처음에는 도메인 안에 둔다. 두 번째 도메인이 같은 코드를 필요로 할 때 공통화를 검토한다(아래 공통화 기준).
- 처음부터 여러 도메인이 쓸 것이 분명한 코드는 바로 공통 폴더에 둔다: 디자인 시스템 컴포넌트(Button, Input), 도메인 지식이 없는 함수(날짜·숫자 포맷).

### 공통화: 앞으로도 같을 때만 묶는다

- 지금 같아 보여도 화면마다 달라질 수 있으면 중복을 둔다. 공통 코드에 옵션이 늘기 시작하면 다시 나눈다.
- hook은 책임 하나만 진다. 쿼리 파라미터 전부, API 전부처럼 종류로 묶지 않는다.

### 폼: 검증을 어디에 둘지 폼마다 고른다

- 필드가 서로 독립적이면 필드 단위로 검증한다.
- 필드끼리 의존하거나(비밀번호 확인), 하나의 기능이거나(결제), 단계별 폼이면 zod 스키마 하나로 모은다.

### 상태와 값 전달: 상태는 종류마다 한 곳에

- 서버 데이터는 TanStack Query가 관리한다. 다른 상태로 복사하지 않는다.
- 여러 화면이 공유하는 클라이언트 상태는 Zustand로 둔다. store는 모듈 전역이 아니라 Provider 안에서 만든다(정적 빌드에서 페이지 사이에 상태가 섞이지 않게).
- 한 영역 안에서 값을 내려줄 때는 `children` 조합으로 먼저 풀고, 그래도 안 되면 Context를 쓴다. 자주 바뀌는 값을 여러 컴포넌트가 나눠 읽으면 Context에 Zustand store를 실어 보낸다.
- `items`, `onConfirm`처럼 컴포넌트의 역할을 드러내는 props는 그대로 전달한다.

### API 호출: 생성된 훅만 쓴다

- `src/api/generated/`의 훅과 타입을 쓴다. 화면에서 `fetch`를 직접 부르거나 axios를 추가하지 않는다.
- `generated/`는 직접 고치지 않는다. `be/spec/openapi.yaml`이 바뀌면 `pnpm api:generate`로 다시 만들고 함께 커밋한다.
- 모든 요청이 지나는 공통 처리(기본 URL, 타임아웃, 오류 변환)는 `src/api/fetcher.ts`에만 둔다.
- 오류는 `ApiError`로 온다. HTTP 상태보다 `code`로 먼저 분기하고, 오류 화면에는 `requestId`를 함께 보여준다. `code` 목록은 `be/README.md`의 "오류 응답"에 있다.

## 테스트 기준

테스트는 누군가 깰 만한 동작을 지키는 장치다. 지키는 동작이 없는 테스트는 고칠 거리만 늘린다. 이름과 범위 규칙은 [Khorikov, Unit Testing Principles, Practices, and Patterns](https://www.manning.com/books/unit-testing)(3장 테스트 이름, 4장 리팩터링 내성)를 따르고, 코드값을 Arrange에 두는 것과 깨졌을 때의 판단 순서는 팀이 덧붙였다.

### 이름: 동작으로 쓴다

- 이름만 보고 명세가 바뀐 건지 구현이 깨진 건지 알 수 있게, 사용자와 기획자가 쓰는 말로 쓴다.
  - 좋음: `로그인 연장이 거절되면 로그아웃된다`
  - 나쁨: `refresh가 401이면 signOut한다`
- 함수·변수 이름, HTTP 상태, 오류 코드, 시간 같은 값은 이름에 넣지 않고 Arrange와 단언에 둔다. 괄호로 덧붙이지도 않는다.
- 함수가 하지 않는 일은 이름에 넣지 않는다. 예: 화면 이동은 화면 컴포넌트가 하므로, 콜백 값을 판단하는 함수의 테스트 이름에 "로그인 화면으로 간다"를 쓰지 않는다.
- 테스트가 깨지면 이름의 동작을 바꾸라는 요청이 있었는지부터 본다. 없었다면 테스트가 아니라 코드를 고친다.

### 범위: 동작 하나씩

- 테스트 하나는 동작 하나를 지킨다. 이름에 "~하고", "~이면 …, ~이면 …"이 들어가면 나눈다.
- 본질이 같은 입력은 이름 하나로 묶되 입력마다 테스트를 따로 만든다: ``for (const x of 입력들) test(`이름: ${x}`, …)``. 테스트 안에서 반복문을 돌리면 첫 실패 뒤의 입력이 가려진다.
- 공개 동작(돌려주는 값, 던지는 오류, 보내는 요청, 바뀐 로그인 상태)을 검증하고, 내부 함수의 호출 순서는 검증하지 않는다.
- 기대값은 글자와 숫자로 직접 쓴다. 운영 코드의 상수나 함수로 기대값을 만들면 운영 코드가 틀릴 때 같이 틀려 통과한다.

### 확인

- 새 테스트는 운영 코드를 일부러 깨서 실패하는지 본 뒤 되돌린다. 항상 통과하는 테스트는 보호가 아니다.
- `pnpm test`로 실행한다(Node 내장 test runner, `src/**/*.test.ts`).

## 작업을 마치기 전에

- 기능 작업은 `spec/`의 명세(시나리오, 비즈니스 규칙, 완료 조건)를 먼저 읽고 시작한다.
- `pnpm check`(lint + 포맷 + 타입 + 테스트)가 통과해야 한다. PR에서는 CI가 build까지 확인한다.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
