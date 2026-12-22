import assert from "node:assert/strict";
import { afterEach, beforeEach, mock, test } from "node:test";
import { ApiError, fetcher, refreshSession } from "./fetcher.ts";
import { getAccessToken, getSession, signIn, signOut } from "./session.ts";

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

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
const member = { id: "1", provider: "KAKAO", nickname: "a", profileImageUrl: null } as const;
const auth = (accessToken: string) => json({ accessToken, expiresIn: 1800, member });
const problem = (status: number, code: string) => json({ code, detail: code }, status);

/** 경로별로 응답을 정하는 서버. 받은 요청을 기록한다 */
function server(routes: Record<string, () => Response | Promise<Response>>) {
  return mock.method(globalThis, "fetch", async (url: string) => routes[new URL(url).pathname]!())
    .mock;
}
const headerOf = (call: { arguments: unknown[] }, name: string) =>
  (call.arguments[1] as RequestInit).headers instanceof Headers
    ? ((call.arguments[1] as RequestInit).headers as Headers).get(name)
    : null;

test("API 요청에는 Bearer를, /auth/ 요청에는 쿠키와 CSRF 헤더를 붙인다", async () => {
  signIn({ accessToken: "a1", expiresIn: 1800, member });
  const calls = server({
    "/members": () => json({}),
    "/auth/logout": () => new Response(null, { status: 204 }),
  });
  await fetcher("/members");
  await fetcher("/auth/logout", { method: "POST" });

  assert.equal(headerOf(calls.calls[0], "Authorization"), "Bearer a1");
  assert.equal(headerOf(calls.calls[1], "Authorization"), null);
  assert.equal(headerOf(calls.calls[1], "X-Requested-With"), "nugett");
  assert.equal((calls.calls[1].arguments[1] as RequestInit).credentials, "include");
});

test("만료된 토큰은 refresh 한 번으로 새로 받아 각 요청을 다시 보낸다", async () => {
  signIn({ accessToken: "old", expiresIn: 1800, member });
  let refreshes = 0;
  // 실제 서버처럼 요청에 실린 Authorization 값으로 만료를 판단한다
  mock.method(globalThis, "fetch", async (url: string, init: RequestInit) => {
    if (new URL(url).pathname === "/auth/refresh") return (refreshes++, auth("new"));
    return new Headers(init.headers).get("Authorization") === "Bearer new"
      ? json({ ok: true })
      : problem(401, "AUTH_TOKEN_EXPIRED");
  });

  const results = await Promise.all([fetcher("/members"), fetcher("/members")]);
  assert.deepEqual(results, [{ ok: true }, { ok: true }]);
  assert.equal(refreshes, 1);
  assert.equal(getAccessToken(), "new");
});

test("refresh가 401이면 비회원이 되고, 503이면 로그인 상태를 지킨다", async () => {
  signIn({ accessToken: "t", expiresIn: 1800, member });
  server({ "/auth/refresh": () => problem(503, "SERVICE_UNAVAILABLE") });
  await assert.rejects(refreshSession(), { status: 503 });
  assert.equal(getSession().status, "member");

  server({ "/auth/refresh": () => problem(401, "AUTH_REFRESH_REUSED") });
  await assert.rejects(refreshSession(), { code: "AUTH_REFRESH_REUSED" });
  assert.equal(getSession().status, "guest");
  assert.equal(getAccessToken(), null);
});

test("위조·폐기된 토큰(AUTH_TOKEN_INVALID)은 refresh 없이 비회원이 된다", async () => {
  signIn({ accessToken: "bad", expiresIn: 1800, member });
  const calls = server({ "/members": () => problem(401, "AUTH_TOKEN_INVALID") });
  await assert.rejects(fetcher("/members"), { code: "AUTH_TOKEN_INVALID" });
  assert.equal(calls.callCount(), 1);
  assert.equal(getSession().status, "guest");
  signOut();
});
