# SAM-43 FE 오류 모니터링

- Jira: [SAM-43](https://samsik.atlassian.net/browse/SAM-43)
- 상태: FE 기반 구현 / BE API 계약 **협의용 초안**. 엔드포인트나 채널은 아직 합의하지 않았다.
- 목표: GA4 사용자 행동 분석과 별개로, 심각한 FE 오류를 기존 Discord 봇으로 알린다. 신규 AWS 리소스, 유료 모니터링 도구, HTTP 라이브러리는 추가하지 않는다.

## 흐름과 범위

브라우저 전역 오류 리스너 / Next Error Boundary / 향후 공통 fetch 래퍼 → `reportError` → 허용 필드로 정제, 중복·빈도 제한 → `sendErrorReport` (raw fetch) → **향후 기존 BE 수신 API** → Discord 기존 봇.

- 실제 오류 보고는 기본 비활성. 공통 API 래퍼, BE API, Discord 및 AWS 설정은 이번 PR에서 변경하지 않는다.
- 로컬 및 PR CI에서 실서비스 전송 금지. 기존 GA와 PR/배포 알림도 변경하지 않는다.
- 기존 BE 전체에 장애가 있거나 사용자가 오프라인인 상황에서는 FE 알림을 전달하지 못한다. 이번 방식은 가용성 감시나 장애 발생 보장을 위한 별도 모니터링 서비스가 아니다.

## 수집 규칙

| 수집 경로                   | 보고 대상                                                  | 제외                                                        |
| --------------------------- | ---------------------------------------------------------- | ----------------------------------------------------------- |
| 브라우저 전역               | 스크립트 실행 오류, 처리되지 않은 Promise 오류             | 개별 리소스 로딩 실패, 의도적 요청 취소                     |
| Next Error Boundary         | 렌더링 오류                                                | 정상적으로 처리한 사용자 입력 및 비즈니스 오류              |
| 공통 fetch 래퍼 (추후 연동) | HTTP 500~599, 예기치 못한 네트워크 실패, 명시적인 타임아웃 | 4xx, AbortError, 자동 재시도 중간 실패, 오류 보고 요청 자체 |

- `fetch`의 5xx는 자동 reject되지 않는다. HTTP 상태와 요청 예외를 별도로 처리한다. 브라우저에서 네트워크 실패와 CORS 실패 원인을 확실하게 구분할 수 없으므로 `api_network`로 분류한다.
- 예약된 보고는 비동기로 실행하며 실패를 다시 수집하거나 재시도하지 않는다. 보고용 raw fetch는 향후 공통 래퍼를 우회한다.
- 한 브라우저 탭 기준 동일 fingerprint는 60초 동안 억제하고, 서로 다른 오류도 분당 최대 10건만 전송 시도한다. 이 값은 초기 안전 기준이며 분산 환경에서의 서버 제한을 대체하지 않는다.
- 수집 필드는 허용 목록으로 선정한다. 원본 메시지, 전체 stack, URL/query/hash, 사용자 ID, 요청 본문·응답 본문·헤더·인증 정보, 입력값 등은 **전송하지 않는다**. 원래 오류 값을 콘솔에도 별도로 출력하지 않는다.
- 라우트는 현재 실제 페이지인 `/`만 허용하고 나머지는 `other`로 분류한다. 페이지 추가 시 개발자가 고정된 라우트명 정책을 갱신한다. 오류 위치는 동일 origin의 Next 정적 JS 청크 파일명과 줄·열만 허용한다.
- fingerprint는 정제된 오류 범주·이름·라우트·상태·청크 위치로 계산한다. 동일한 위치를 알 수 없는 오류가 과도하게 그룹화될 수 있다. 원문 메시지를 포함하지 않으며 보안 키로 사용하지 않는다.

## FE 개발자가 연결하는 법

전역 오류는 RootLayout의 ErrorMonitor가 등록하고 해제한다. Next의 error.tsx/global-error.tsx에서 렌더링 오류를 보고한다. HTTP 래퍼의 구현 시점에 아래 수집 함수만 연결한다. 기존 요청의 반환/예외 처리 방식은 변경하지 않는다.

```ts
import { reportError } from "@/utils/error-report";

// 공통 fetch 래퍼가 확정된 뒤, 최종적으로 실패한 응답 분기에서 호출
if (response.status >= 500 && response.status <= 599) {
  reportError({ kind: "api_http", status: response.status });
}

// 네트워크 reject를 처리하는 catch 안에서 호출
reportError({ kind: "api_network", error }); // AbortError 제외, TimeoutError 별도 분류
```

`reportError`에는 URL, 사용자 입력, 요청/응답 본문 등을 추가하지 않는다. HTTP 오류를 다시 전역 오류로 보고하지 않도록 공통 래퍼는 이미 처리한 오류의 흐름을 관리해야 한다. 서버/빌드 단계 오류는 대상이 아니다.

기존 `NEXT_PUBLIC_APP_ENV`를 재사용한다. 개발 배포의 `development`는 `dev`, 운영 `production`은 `prod`가 된다. 실제 BE 연동 승인 후 `NEXT_PUBLIC_ERROR_REPORT_URL`에 환경별 HTTPS 엔드포인트를 주입하고 재빌드한다. 현재 배포 워크플로에는 추가하지 않았으며 값이 없으면 전송하지 않는다. 공개 변수에는 API 주소만 두며 Discord 인증 정보나 서비스 비밀 값은 절대 넣지 않는다.

## BE API 계약 초안 (미확정)

목표는 FE가 전달한 최소 정보만 검증한 후 기존 Discord 알림 체계로 전달하는 것. API 경로는 예시이며 BE 팀과 합의 후 확정한다.

- 요청: `POST /api/monitoring/fe-errors`
- Content-Type: `application/json`
- 최대 요청 본문: 2 KiB 제안 (BE에서 실제 바이트 수 검사)
- 응답: `202 Accepted` (수신·보고 처리 접수, 실제 Discord 도착 보장 아님), `204 No Content` (중복 제한으로 생략), `400` (스키마 위반), `413` (초과 크기), `429` (요청 제한), `5xx` (서버 장애). FE는 상태와 무관하게 재시도하지 않는다.
- 라우팅: 클라이언트 env는 검증용 힌트다. BE 배포 환경으로 실제 채널을 결정하고 서로 다른 env는 거부한다.

요청 예시 (가상 값):

```json
{
  "env": "dev",
  "kind": "runtime",
  "errorName": "TypeError",
  "route": "/",
  "source": {
    "file": "abc123.js",
    "line": 10,
    "column": 20
  },
  "fingerprint": "f2b5d90c",
  "occurredAt": "2026-12-23T03:00:00.000Z"
}
```

| 필드        | 규칙                                                                                                                                              |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| env         | 필수, dev 또는 prod                                                                                                                               |
| kind        | 필수, runtime / unhandled_rejection / render / api_http / api_network / api_timeout                                                               |
| errorName   | 필수, Error, TypeError, ReferenceError, SyntaxError, RangeError, URIError, EvalError, AggregateError, DOMException, TimeoutError, Unknown 중 하나 |
| route       | 필수, 현재 / 또는 other                                                                                                                           |
| status      | api_http에만 필수, 정수 500~599                                                                                                                   |
| source      | 선택 (JS 오류만), 정적 청크 상대 파일명 최대 120자+확장자, 줄·열 1~10,000,000 정수                                                                |
| fingerprint | 필수, 소문자 16진수 8자리; 신뢰된 서버 식별자가 아닌 그룹화 힌트                                                                                  |
| occurredAt  | 필수, ISO 8601 UTC 시각; 채널 라우팅·요청량 제한은 서버 수신 시각 사용                                                                            |

### BE 측 필수 검토 사항

1. 어떠한 경우에도 Discord Bot Token 또는 Webhook URL은 서버에만 저장한다. 기존 PR/배포 알림의 비밀 값을 재발급하거나 변경하지 않는다. 전용 채널(dev/prod)의 권한·전송 방식은 별도 확인한다.
2. 허용 목록 기반 스키마 검증, 브라우저의 임의 메시지 및 멘션 차단, 오류 본문 로그 금지. Discord 메시지는 서버에서 고정 템플릿으로 생성하고 멘션을 제한한다.
3. 서버 측 중복 억제와 요청량 제한 필수. 초기 제안: 동일 fingerprint당 60초 1건, 환경별 알림 분당 최대 20건, 요청량 제한은 실제 트래픽 및 기존 배포 방식에 맞춰 확정. 다중 인스턴스에서는 인메모리 제한만으로 글로벌 상한을 보장할 수 없다. 새 유료 리소스 없이 가능한 기존 정책을 활용할지 합의한다.
4. 로그인 전 발생하는 오류도 수집해야 하는지, 공개 API 호출 악용을 어떻게 제한할지 합의한다. CORS는 인증을 대체하지 않는다. 현재 어댑터는 인증 없이 요청하는 초안이며 보안 정책 확정 전 활성화하지 않는다.
5. Discord 전송 장애 및 429를 처리하되 다량 재시도하지 않고 정상 서비스 요청에 영향을 주지 않는다. 기존 BE의 가용성·비용에 영향을 주지 않도록 운영팀 리뷰를 받는다.

## 검증 방법

- `pnpm test:error-report`: Node 기본 테스트 러너, 의도적 이벤트 발행, 스크립트/렌더 오류 중복, 민감 정보 제외, 5xx/취소 필터, 보고 실패 및 반복 요청 제한, raw fetch Mock 검증.
- `pnpm check`, `pnpm build`: 타입·lint·포맷·정적 빌드.
- BE 합의 후, 개발 배포에서 실제 런타임 오류 및 5xx를 유도해 dev 채널 도착/중복 억제/마스킹/전송 실패 시 화면 영향 없음 확인. 이후 리뷰와 운영 반영을 진행한다. 현재 실제 Discord E2E는 범위 밖이다.
