# FE

Next.js 정적 내보내기로 빌드해 S3 + CloudFront에 배포하는 FE 앱이다. 브랜치, 커밋, PR 규칙은 루트 [AGENTS.md](../AGENTS.md)를 따른다.

## 시작하기

1. [mise](https://mise.jdx.dev)를 설치한다(권장). Node와 pnpm 버전은 `mise.toml`이 정한다. mise를 쓰지 않으면 같은 버전(Node 26, pnpm 12)을 직접 맞추고 2번에서 `mise install`을 건너뛴다.

   ```sh
   brew install mise
   echo 'eval "$(mise activate zsh)"' >> ~/.zshrc   # 새 터미널부터 적용
   ```

2. `fe/`에서 의존성을 설치하고 개발 서버를 띄운다.

   ```sh
   cd fe
   mise install
   pnpm install
   pnpm dev
   ```

   http://localhost:3000 에서 확인한다.

3. API를 호출하려면 `fe/.env.local`에 BE 주소와 카카오 REST API 키(BE의 `KAKAO_CLIENT_ID`와 같은 값)를 넣고 개발 서버를 다시 띄운다. 주소 끝에 `/`를 붙이지 않는다.

   ```sh
   NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
   NEXT_PUBLIC_KAKAO_CLIENT_ID=<카카오 REST API 키>
   ```

   이 값은 빌드할 때 코드에 박히고 브라우저에 공개된다. 비밀값을 넣지 않는다.

## 명령어

| 명령                | 하는 일                                                    |
| ------------------- | ---------------------------------------------------------- |
| `pnpm dev`          | 개발 서버                                                  |
| `pnpm build`        | 정적 빌드. 결과는 `out/`                                   |
| `pnpm lint`         | ESLint (토큰에 없는 Tailwind 클래스 포함)                  |
| `pnpm format`       | Prettier로 포맷 (Tailwind 클래스 정렬 포함)                |
| `pnpm typecheck`    | 타입 검사                                                  |
| `pnpm test`         | 단위 테스트 (`*.test.ts`, Node 내장 테스트)                |
| `pnpm api:generate` | `be/spec/openapi.yaml`로 API 타입과 훅 생성                |
| `pnpm check`        | lint + 포맷 확인 + 타입 검사 + 테스트. PR 올리기 전에 실행 |

## 코드 작성 규칙

[AGENTS.md](./AGENTS.md)에 있다. Codex, Cursor, Copilot은 이 파일을, Claude Code는 `CLAUDE.md`를 통해 같은 파일을 읽는다.

FE 전용 스킬은 `.claude/skills/`에 둔다.
