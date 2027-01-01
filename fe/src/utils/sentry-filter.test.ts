import assert from "node:assert/strict";
import test from "node:test";

import type { ErrorEvent } from "@sentry/nextjs";

import { ApiError } from "../api/fetcher.ts";
import { filterSentryEvent } from "./sentry-filter.ts";

function event(): ErrorEvent {
  return {
    type: undefined,
    request: { url: "https://example.com/oauth/kakao/callback?code=sensitive#fragment" },
  };
}

test("인증 코드와 해시가 오류 보고에 포함되지 않는다", () => {
  assert.equal(
    filterSentryEvent(event(), { originalException: new Error("render") })?.request?.url,
    "https://example.com/oauth/kakao/callback",
  );
});

test("사용자가 취소한 요청은 보고하지 않는다", () => {
  assert.equal(
    filterSentryEvent(event(), { originalException: new DOMException("cancelled", "AbortError") }),
    null,
  );
});

test("클라이언트 요청 오류는 보고하지 않는다", () => {
  assert.equal(
    filterSentryEvent(event(), { originalException: new ApiError(401, null, null) }),
    null,
  );
});

test("백엔드에서 이미 수집하는 오류는 보고하지 않는다", () => {
  const error = new ApiError(
    500,
    {
      code: "INTERNAL_ERROR",
      detail: "failed",
      instance: "/test",
      status: 500,
      title: "Internal Server Error",
    },
    null,
  );
  assert.equal(filterSentryEvent(event(), { originalException: error }), null);
});

test("서버에서 오류 본문을 보내지 못한 경우는 보고한다", () => {
  assert.notEqual(
    filterSentryEvent(event(), { originalException: new ApiError(502, null, null) }),
    null,
  );
});

test("서버에 연결하지 못한 경우는 보고한다", () => {
  assert.notEqual(
    filterSentryEvent(event(), { originalException: new ApiError(0, null, null) }),
    null,
  );
});
