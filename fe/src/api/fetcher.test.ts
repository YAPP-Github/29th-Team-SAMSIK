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

test("성공 응답의 내용을 그대로 돌려준다", async () => {
  const { mock: call } = respond('{"id":1}', { headers: { "Content-Type": "application/json" } });
  assert.deepEqual(await fetcher("/members"), { id: 1 });
  assert.equal(call.calls[0].arguments[0], "http://api.test/members");
});

test("내용 없는 성공 응답은 빈 값으로 끝난다", async () => {
  respond(null, { status: 204 });
  assert.equal(await fetcher("/members"), undefined);
});

test("서버가 알린 오류는 오류 코드와 문의 번호를 함께 전한다", async () => {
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

// 게이트웨이가 HTML을 주거나, JSON이라면서 본문이 깨진 경우
for (const contentType of ["text/html", "application/json"]) {
  test(`내용을 알 수 없는 오류 응답도 오류로 전한다: ${contentType}`, async () => {
    respond("<html>", { status: 502, headers: { "Content-Type": contentType } });
    await assert.rejects(fetcher("/members"), { name: "ApiError", status: 502, problem: null });
  });
}

test("서버에 닿지 못하면 연결 실패로 알린다", async () => {
  const cause = new TypeError("Failed to fetch");
  mock.method(globalThis, "fetch", () => Promise.reject(cause));
  await assert.rejects(fetcher("/members"), { name: "ApiError", status: 0, cause });
});

test("서버가 끝내 응답하지 않으면 연결 실패로 알린다", async () => {
  const timeoutMs = 15_000;
  mock.timers.enable({ apis: ["setTimeout"] });
  hang();
  const request = fetcher("/members");
  mock.timers.tick(timeoutMs);
  await assert.rejects(request, (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 0);
    assert.equal((e.cause as DOMException).name, "TimeoutError");
    return true;
  });
});

test("화면이 요청을 취소하면 오류가 아니라 취소로 끝난다", async () => {
  hang();
  const controller = new AbortController();
  const request = fetcher("/members", { signal: controller.signal });
  controller.abort();
  await assert.rejects(request, { name: "AbortError" });
});

test("이미 취소된 요청도 취소로 끝난다", async () => {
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

test("로그인한 사용자의 요청에는 인증 정보를 싣는다", async () => {
  signIn({ accessToken: "a1", expiresIn: 1800, member });
  const calls = server({ "/members": () => json({}) });
  await fetcher("/members");
  assert.equal(headerOf(calls.calls[0], "Authorization"), "Bearer a1");
});

test("로그인 연장 요청에는 연장용 쿠키와 위조 방지 표시를 싣는다", async () => {
  signIn({ accessToken: "a1", expiresIn: 1800, member });
  const calls = server({ "/auth/logout": () => new Response(null, { status: 204 }) });
  await fetcher("/auth/logout", { method: "POST" });

  const init = calls.calls[0].arguments[1] as RequestInit;
  assert.equal(init.credentials, "include");
  assert.equal(headerOf(calls.calls[0], "X-Requested-With"), "nugett");
  assert.equal(headerOf(calls.calls[0], "Authorization"), null);
});

test("로그인이 만료되면 한 번만 연장하고 막혔던 요청을 다시 보낸다", async () => {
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
});

test("로그인 연장이 거절되면 로그아웃된다", async () => {
  signIn({ accessToken: "t", expiresIn: 1800, member });
  server({ "/auth/refresh": () => problem(401, "AUTH_REFRESH_REUSED") });
  await assert.rejects(refreshSession(), { code: "AUTH_REFRESH_REUSED" });
  assert.equal(getSession().status, "guest");
  assert.equal(getAccessToken(), null);
});

test("서버 장애로 연장하지 못해도 로그인 상태는 지킨다", async () => {
  signIn({ accessToken: "t", expiresIn: 1800, member });
  server({ "/auth/refresh": () => problem(503, "SERVICE_UNAVAILABLE") });
  await assert.rejects(refreshSession(), { status: 503 });
  assert.equal(getSession().status, "member");
  assert.equal(getAccessToken(), "t");
});

test("인증 정보가 무효하면 연장을 시도하지 않고 로그아웃된다", async () => {
  signIn({ accessToken: "bad", expiresIn: 1800, member });
  const calls = server({ "/members": () => problem(401, "AUTH_TOKEN_INVALID") });
  await assert.rejects(fetcher("/members"), { code: "AUTH_TOKEN_INVALID" });
  assert.equal(calls.callCount(), 1);
  assert.equal(getSession().status, "guest");
});

/** 응답을 테스트가 정할 때까지 붙잡아 두는 서버. 경로별로 받은 요청을 기록한다 */
function heldServer() {
  const pending: { path: string; respond: (res: Response) => void }[] = [];
  mock.method(
    globalThis,
    "fetch",
    (url: string) =>
      new Promise<Response>((respond) => pending.push({ path: new URL(url).pathname, respond })),
  );
  const take = (path: string) => {
    const i = pending.findIndex((p) => p.path === path);
    assert.notEqual(i, -1, `${path} 요청이 아직 없다`);
    return pending.splice(i, 1)[0];
  };
  return { pending, take };
}
const settle = () => new Promise((r) => setTimeout(r, 10));

test("로그인이 끝나기 전에는 로그인 연장을 보내지 않는다", async () => {
  signOut();
  const server = heldServer();
  const login = fetcher("/auth/kakao/login", { method: "POST" });
  const refresh = refreshSession().catch(() => {});
  await settle();
  assert.deepEqual(
    server.pending.map((p) => p.path),
    ["/auth/kakao/login"],
  );

  server.take("/auth/kakao/login").respond(auth("logged-in"));
  await login;
  await settle();
  server.take("/auth/refresh").respond(auth("refreshed"));
  await refresh;
});

test("로그아웃한 뒤 도착한 연장 응답은 로그인 상태를 되살리지 않는다", async () => {
  signIn({ accessToken: "t", expiresIn: 1800, member });
  const server = heldServer();
  const refresh = refreshSession();
  await settle();
  signOut();
  server.take("/auth/refresh").respond(auth("late"));
  await refresh;
  assert.equal(getSession().status, "guest");
  assert.equal(getAccessToken(), null);
});

test("새로 로그인한 뒤 도착한 무효 응답은 새 로그인을 지우지 않는다", async () => {
  signIn({ accessToken: "old", expiresIn: 1800, member });
  const server = heldServer();
  const request = fetcher("/members");
  await settle();
  signIn({ accessToken: "new", expiresIn: 1800, member });
  server.take("/members").respond(problem(401, "AUTH_TOKEN_INVALID"));
  await assert.rejects(request, { code: "AUTH_TOKEN_INVALID" });
  assert.equal(getAccessToken(), "new");
});

test("다른 계정으로 바뀐 뒤 도착한 만료 응답은 새 계정으로 다시 보내지 않는다", async () => {
  signIn({ accessToken: "a-token", expiresIn: 1800, member: { ...member, id: "a" } });
  const server = heldServer();
  const rejected = assert.rejects(fetcher("/questions", { method: "POST" }), {
    code: "AUTH_TOKEN_EXPIRED",
  });
  await settle();
  signOut();
  signIn({ accessToken: "b-token", expiresIn: 1800, member: { ...member, id: "b" } });
  server.take("/questions").respond(problem(401, "AUTH_TOKEN_EXPIRED"));
  await settle();

  assert.deepEqual(
    server.pending.map((p) => p.path),
    [],
  );
  await rejected;
});
