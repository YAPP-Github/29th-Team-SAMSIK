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

디자인 토큰은 Figma [DS CORE](https://www.figma.com/design/DeGDxmYBtoDw6Rx6xJxaVv)가 기준이다. Figma가 바뀌면 Claude Code에서 "디자인 시스템 동기화해줘"라고 요청한다(`ds-sync` 스킬, Figma 연결 필요).

## Google Analytics 4

개발·운영 데이터는 동일 계정(SAMSIK)의 서로 다른 GA4 속성으로 수집한다.

| 환경         | 브랜치 / 실행    | GA4 속성      | GitHub Actions 변수         |
| ------------ | ---------------- | ------------- | --------------------------- |
| 개발         | `int` 자동 배포  | SAMSIK-DEV    | `FE_DEV_GA_MEASUREMENT_ID`  |
| 운영         | `main` 운영 배포 | SAMSIK-PROD   | `FE_PROD_GA_MEASUREMENT_ID` |
| 로컬 / PR CI | 기본 비활성화    | 수집하지 않음 | 없음                        |

배포 시 `NEXT_PUBLIC_APP_ENV`와 `NEXT_PUBLIC_GA_MEASUREMENT_ID`를 주입한다. 두 측정 ID는 유효하고 서로 달라야 한다. 정적 빌드에 포함되므로 ID 변경 시 재빌드가 필요하다. `NODE_ENV`로 개발·운영을 판별하지 않는다.

- 최초 진입과 클라이언트 라우팅 변경 시 `page_view`를 한 번씩 전송한다.
- 쿼리 변경도 화면 이동으로 집계하되, URL의 쿼리·해시는 전송하지 않는다. 최초 referrer는 origin만, 이후에는 이전 경로만 전송한다. 페이지 제목은 고정 경로로 전송한다.
- 속성의 향상된 측정과 자동 페이지뷰는 중복·불필요한 수집을 방지하기 위해 비활성화한다.
- Google Signals 및 광고 개인화 전송은 비활성화한다.

기능 개발자가 별도 이벤트가 필요한 경우 공통 함수를 사용한다. 아래는 사용 예시이며 실제 이벤트 정의는 기능 개발 시 합의한다.

```ts
import { trackEvent } from "@/utils/analytics";

trackEvent("button_click", { button_type: "start" });
```

이벤트명은 소문자 snake_case로 작성하고, 파라미터는 사전 정의된 분류값 또는 수치만 사용한다. 이메일, 전화번호, 사용자 이름·ID, 인증 토큰, 사용자 입력값, 전체 URL 등 개인정보 또는 민감정보는 이벤트에 전달하지 않는다. 동적 경로에도 민감정보를 넣지 않는다. `page_view`는 공통 경로 추적에서만 전송하므로 개별 화면에서 직접 호출하지 않는다.

개발 서버에서 GA4 개발 속성 실시간 보고서에 이벤트가 수신되는지 확인한다. 운영 배포 이후에는 운영 속성에서도 동일하게 확인한다. 운영 사용자 대상 수집 전 개인정보 처리방침 및 필요한 동의 요건을 확인한다. Discord 오류 알림은 별도 작업이다.

## Microsoft Clarity

세션 녹화와 히트맵을 본다. GA4처럼 개발·운영 프로젝트를 나누고, 배포할 때 `NEXT_PUBLIC_CLARITY_PROJECT_ID`를 주입한다. 값이 없는 로컬과 PR CI에서는 켜지지 않는다.

| 환경 | GitHub Actions 변수          |
| ---- | ---------------------------- |
| 개발 | `FE_DEV_CLARITY_PROJECT_ID`  |
| 운영 | `FE_PROD_CLARITY_PROJECT_ID` |

- 글자는 모두 가려진 채 녹화된다(`layout.tsx`의 `data-clarity-mask`). 가리지 않아도 되는 고정 문구만 `data-clarity-unmask="true"`로 연다. 닉네임, 사용자가 쓴 글에는 쓰지 않는다.
- 카카오 콜백 화면은 주소에 인증 코드가 있어 녹화하지 않는다. 주소에 민감한 값이 들어가는 화면을 새로 만들면 `src/utils/clarity.ts`에서 함께 막는다.
- 운영 수집 전 개인정보 처리방침에 Clarity를 적는다. Clarity는 만 18세 미만을 대상으로 하는 서비스에 쓸 수 없다.

## Sentry 오류 모니터링 (SAM-43)

- 개발 배포에서만 브라우저 오류를 직접 Sentry로 전송한다. 로컬, PR CI, 운영 배포에서는 전송하지 않는다.
- `fe-deploy-dev.yml`에서 `FE_DEV_SENTRY_DSN`(Variable)과 `SENTRY_AUTH_TOKEN`(Secret)을 빌드에 주입한다. 토큰은 소스맵 업로드에만 쓰며 브라우저에 포함하지 않는다.
- 런타임·렌더링·처리되지 않은 비동기 오류를 수집한다. 정상적인 4xx, 취소된 요청 및 BE 오류 본문이 있는 응답은 제외한다(BE 5xx 수집은 별도 PR). TanStack Query가 처리한 오류는 필요할 때만 `Sentry.captureException`으로 보고한다.
- 오류 메시지나 사용자 정의 태그에 사용자 입력·인증 정보 등을 넣지 않는다. 성능 추적 및 세션 녹화는 Sentry에서 활성화하지 않는다.
- 운영 연동은 DEV 수집 및 원본 코드 위치 확인 후 결정한다.
