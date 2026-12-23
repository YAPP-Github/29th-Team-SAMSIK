import assert from "node:assert/strict";
import test from "node:test";

import {
  createErrorReporter,
  installGlobalErrorListeners,
  sendErrorReport,
} from "../src/utils/error-report.ts";

const context = { origin: "https://dev.example.test", pathname: "/" };
function harness(options = {}) {
  const reports = [];
  let time = 1_000;
  const report = createErrorReporter({
    env: "dev",
    getContext: () => context,
    send: (payload) => reports.push(payload),
    now: () => time,
    ...options,
  });
  return { report, reports, advance: (ms) => (time += ms) };
}

test("runtime listener + render boundary deduplicate by sanitized fingerprint within 60s", async () => {
  const { report, reports, advance } = harness();
  const error = new TypeError("private@example.test");
  error.stack =
    "TypeError: private@example.test\n    at render (https://dev.example.test/_next/static/chunks/abc123.js?token=secret:10:20)";
  await Promise.all([
    report({ kind: "runtime", error }),
    report({ kind: "render", error }),
    report({ kind: "unhandled_rejection", error }),
  ]);
  assert.equal(reports.length, 1);
  assert.deepEqual(reports[0].source, { file: "abc123.js", line: 10, column: 20 });
  assert.equal(reports[0].errorName, "TypeError");
  assert.doesNotMatch(JSON.stringify(reports), /private@example|token|secret|https:\/\//);
  advance(60_000);
  await report({ kind: "runtime", error });
  assert.equal(reports.length, 2);
});

test("unknown routes, third-party stack and custom error details are never sent", async () => {
  const { report, reports } = harness({
    getContext: () => ({ ...context, pathname: "/users/private@example.test" }),
  });
  const error = new Error("token=secret");
  error.name = "PrivateUserName";
  error.stack =
    "PrivateUserName: secret\n    at run (https://third-party.example/_next/static/chunks/private.js:1:2)";
  await report({ kind: "runtime", error });
  assert.equal(reports[0].route, "other");
  assert.equal(reports[0].errorName, "Unknown");
  assert.equal(reports[0].source, undefined);
  assert.doesNotMatch(JSON.stringify(reports), /private|secret|third-party|PrivateUserName/);
});

test("only HTTP 5xx, network failures and explicit timeouts report; cancellation and 4xx do not", async () => {
  const { report, reports } = harness();
  for (const status of [400, 401, 403, 404, 429, 499, 600, 500.5]) {
    await report({ kind: "api_http", status });
  }
  await report({ kind: "api_network", error: new DOMException("cancelled", "AbortError") });
  await report({ kind: "unhandled_rejection", error: new DOMException("cancelled", "AbortError") });
  assert.equal(reports.length, 0);
  await report({ kind: "api_http", status: 503 });
  await report({ kind: "api_network", error: new TypeError("failed to fetch") });
  await report({ kind: "api_network", error: new DOMException("timed out", "TimeoutError") });
  assert.deepEqual(
    reports.map((payload) => payload.kind),
    ["api_http", "api_network", "api_timeout"],
  );
  assert.equal(reports[0].status, 503);
});

test("disabled without build env or transport; producer failure is swallowed without retry", async () => {
  const disabledEnv = harness({ env: undefined });
  await disabledEnv.report({ kind: "api_http", status: 500 });
  assert.equal(disabledEnv.reports.length, 0);
  await harness({ send: undefined }).report({ kind: "api_http", status: 500 });
  let calls = 0;
  const failing = harness({
    send: async () => {
      calls += 1;
      throw new Error("network");
    },
  });
  await assert.doesNotReject(failing.report({ kind: "api_http", status: 500 }));
  await failing.report({ kind: "api_http", status: 500 });
  assert.equal(calls, 1);
});

test("client limits different fingerprints to 10 per rolling minute", async () => {
  const { report, reports, advance } = harness();
  await Promise.all(
    Array.from({ length: 20 }, (_, i) => report({ kind: "api_http", status: 500 + i })),
  );
  assert.equal(reports.length, 10);
  advance(60_000);
  await report({ kind: "api_http", status: 503 });
  assert.equal(reports.length, 11);
});

test("global listeners capture script and promise errors, not resource events, and clean up", () => {
  const target = new EventTarget();
  const inputs = [];
  const clean = installGlobalErrorListeners(target, (input) => inputs.push(input));
  const error = new TypeError("runtime");
  target.dispatchEvent(
    Object.assign(new Event("error"), {
      error,
      filename: "https://dev.example.test/_next/static/chunks/a.js",
      lineno: 9,
      colno: 3,
    }),
  );
  target.dispatchEvent(new Event("error"));
  target.dispatchEvent(Object.assign(new Event("unhandledrejection"), { reason: error }));
  clean();
  target.dispatchEvent(Object.assign(new Event("unhandledrejection"), { reason: error }));
  assert.deepEqual(
    inputs.map((input) => input.kind),
    ["runtime", "unhandled_rejection"],
  );
});

test("raw transport rejects unsafe URLs, sends once with no credentials and swallows HTTP or fetch failure", async () => {
  const { report, reports } = harness();
  await report({ kind: "api_http", status: 503 });
  const payload = reports[0];
  let calls = 0;
  const fetcher = async (url, init) => {
    calls += 1;
    assert.equal(url.href, "https://api.example.test/monitoring");
    assert.equal(init.method, "POST");
    assert.equal(init.credentials, "omit");
    assert.equal(init.redirect, "error");
    assert.deepEqual(JSON.parse(init.body), payload);
    return new Response(null, { status: 429 });
  };
  for (const endpoint of [
    "http://api.example.test/",
    "https://user:pass@api.example.test/",
    "https://api.example.test/?secret=token",
  ]) {
    assert.equal(await sendErrorReport(payload, endpoint, fetcher), false);
  }
  assert.equal(calls, 0);
  assert.equal(
    await sendErrorReport(payload, "https://api.example.test/monitoring", fetcher),
    false,
  );
  assert.equal(calls, 1);
  assert.equal(
    await sendErrorReport(payload, "https://api.example.test/monitoring", async () => {
      throw new Error("offline");
    }),
    false,
  );
  assert.equal(
    await sendErrorReport(
      payload,
      "https://api.example.test/monitoring",
      async () => new Response(null, { status: 202 }),
    ),
    true,
  );
});
