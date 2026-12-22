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

- Tailwind 클래스만 쓴다. 색은 `src/app/globals.css`의 `@theme`에 있는 토큰만 쓸 수 있고, 없는 클래스는 lint 에러다.
- 팔레트 이름(`grey-500`)을 그대로 쓰고, 용도가 정해진 색은 별칭(`primary`, `danger`)을 쓴다.
- 임의 값(`bg-[#123456]`)은 lint 에러다. 토큰이 필요하면 PD와 정해서 `@theme`에 추가한다.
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

## 작업을 마치기 전에

- 기능 작업은 `spec/`의 명세(시나리오, 비즈니스 규칙, 완료 조건)를 먼저 읽고 시작한다.
- `pnpm check`(lint + 포맷 + 타입 + 테스트)가 통과해야 한다. PR에서는 CI가 build까지 확인한다.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
