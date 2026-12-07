# 삼식이 웹(FE) · 코드 작성 규칙

`fe/`에서 AI 도구와 사람이 같이 따르는 기준이다. 브랜치, 커밋, PR, 명세 같은 저장소 공통 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다. 결정 배경은 기술 결정 문서(ADR)에 있다.
규칙은 놓칠 수 있지만 lint와 CI는 놓치지 않는다. 같은 실수가 반복되면 여기에 규칙을 추가한다.

## 스택

Next.js 16 (App Router) · React 19 · TypeScript · Tailwind v4 · Node 26 · pnpm

데이터 요청, 폼, 전역 상태 도구는 ADR에서 정했고, 처음 쓰는 기능 PR에서 코드와 규칙을 함께 추가한다.

## 렌더링

- 정적 내보내기(`output: "export"`)로 빌드해 S3 + CloudFront에 배포한다. 서버가 없으므로 요청이 올 때 서버에서 도는 코드는 쓸 수 없다.
- 사용자별 데이터와 처리는 클라이언트에서 한다.
- 빌드 때 정해지지 않는 동적 경로(`/posts/[id]`)는 만들지 않는다. 고정 경로와 쿼리(`/posts?id=1`)로 받아 클라이언트에서 처리한다.
- 어떤 기능이 되는지 헷갈리면 `node_modules/next/dist/docs/app/guides/static-exports.md`의 "Unsupported Features"를 보고, 최종 판단은 `pnpm build`에 맡긴다.

## 스타일

- Tailwind 클래스만 쓴다. 색은 `src/app/globals.css`의 `@theme`에 있는 토큰만 쓸 수 있고, 없는 클래스는 lint 에러다.
- 팔레트 이름(`grey-500`)을 그대로 쓰고, 용도가 정해진 색은 별칭(`primary`, `danger`)을 쓴다.
- 토큰이 필요하면 임의 값(`bg-[#123456]`)으로 우회하지 말고 PD와 정해서 `@theme`에 추가한다.
- Dialog, Select처럼 동작이 어려운 컴포넌트는 직접 만들지 말고 headless 라이브러리를 붙인다(팀과 먼저 상의).

## 폴더

```
src/
  app/             라우트, 레이아웃
  features/<기능>/ 기능별 컴포넌트, 스키마, 훅
  components/      여러 기능이 같이 쓰는 UI
  lib/             여러 기능이 같이 쓰는 코드
```

## 작업을 마치기 전에

- 기능 작업은 `spec/`의 명세(시나리오, 비즈니스 규칙, 완료 조건)를 먼저 읽고 시작한다.
- `pnpm check`(lint + 포맷 + 타입)가 통과해야 한다. PR에서는 CI가 build까지 확인한다.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->

<!-- BEGIN:nextjs-agent-upgrade -->

## Next.js upgrade reminders

Upgrade reminders emitted by this project's installed Next.js CLI during `next dev` or `next build` are part of the `experimental.agentUpgrade` workflow. Follow these reminders' instructions while respecting user instructions declining upgrades.

<!-- END:nextjs-agent-upgrade -->
