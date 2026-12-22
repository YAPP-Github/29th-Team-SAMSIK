import assert from "node:assert/strict";
import { afterEach, beforeEach, mock, test } from "node:test";
import { ApiError, fetcher } from "./fetcher.ts";

const respond = (body: string | null, init: ResponseInit) =>
  mock.method(globalThis, "fetch", async () => new Response(body, init));

/** 응답하지 않고, 취소되면 그 이유로 실패하는 서버 */
const hang = () =>
  mock.method(
    globalThis,
    "fetch",
    (_url: string, init: RequestInit) =>
      new Promise((_, reject) => {
        const signal = init.signal!;
        if (signal.aborted) reject(signal.reason);
        signal.addEventListener("abort", () => reject(signal.reason));
      }),
  );

beforeEach(() => {
  process.env.NEXT_PUBLIC_API_BASE_URL = "http://api.test";
});
afterEach(() => {
  mock.timers.reset();
  mock.restoreAll();
});

test("2xx는 JSON 본문을, 본문이 없으면 undefined를 돌려준다", async () => {
  const { mock: call } = respond('{"id":1}', { headers: { "Content-Type": "application/json" } });
  assert.deepEqual(await fetcher("/members"), { id: 1 });
  assert.equal(call.calls[0].arguments[0], "http://api.test/members");

  respond(null, { status: 204 });
  assert.equal(await fetcher("/members"), undefined);
});

test("problem+json 오류는 code와 요청 ID를 담은 ApiError가 된다", async () => {
  respond('{"code":"ACCESS_DENIED","detail":"권한이 없습니다."}', {
    status: 403,
    headers: { "Content-Type": "application/problem+json", "X-Request-Id": "req-12345" },
  });
  await assert.rejects(fetcher("/members"), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 403);
    assert.equal(e.code, "ACCESS_DENIED");
    assert.equal(e.message, "권한이 없습니다.");
    assert.equal(e.requestId, "req-12345");
    return true;
  });
});

test("JSON이 아니거나 깨진 오류 본문도 ApiError가 된다", async () => {
  for (const type of ["text/html", "application/json"]) {
    respond("<html>", { status: 502, headers: { "Content-Type": type } });
    await assert.rejects(fetcher("/members"), { name: "ApiError", status: 502, problem: null });
  }
});

test("네트워크 실패는 status 0인 ApiError가 된다", async () => {
  const cause = new TypeError("Failed to fetch");
  mock.method(globalThis, "fetch", () => Promise.reject(cause));
  await assert.rejects(fetcher("/members"), { name: "ApiError", status: 0, cause });
});

test("응답이 없으면 15초 뒤 status 0인 ApiError가 된다", async () => {
  mock.timers.enable({ apis: ["setTimeout"] });
  hang();
  const request = fetcher("/members");
  mock.timers.tick(15_000);
  await assert.rejects(request, (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 0);
    assert.equal((e.cause as DOMException).name, "TimeoutError");
    return true;
  });
});

test("호출한 쪽이 취소하면 ApiError로 바꾸지 않고 AbortError를 그대로 던진다", async () => {
  hang();
  const during = new AbortController();
  const request = fetcher("/members", { signal: during.signal });
  during.abort();
  await assert.rejects(request, { name: "AbortError" });

  await assert.rejects(fetcher("/members", { signal: AbortSignal.abort() }), {
    name: "AbortError",
  });
});
