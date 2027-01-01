import type { ErrorEvent, EventHint } from "@sentry/nextjs";

import { ApiError } from "../api/fetcher.ts";

/** 정상적인 API 실패 및 사용자가 취소한 요청은 FE 장애로 기록하지 않는다. */
export function filterSentryEvent(event: ErrorEvent, hint: EventHint): ErrorEvent | null {
  const error = hint.originalException;
  if (error instanceof Error && error.name === "AbortError") return null;
  if (error instanceof ApiError) {
    if (error.status >= 400 && error.status < 500) return null;
    if (error.problem) return null;
  }

  // 로그인 code 등 URL 쿼리·해시가 Sentry에 전달되지 않도록 한다.
  if (event.request?.url) event.request.url = event.request.url.split(/[?#]/)[0];
  return event;
}
