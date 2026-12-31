import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";

process.env.NEXT_PUBLIC_CLARITY_PROJECT_ID = "abc123";
const { startClarity } = await import("./clarity.ts");

let loaded: string[] = [];

beforeEach(() => {
  loaded = [];
  Object.assign(globalThis, {
    window: {},
    document: {
      createElement: () => ({}),
      head: { appendChild: (script: { src: string }) => loaded.push(script.src) },
    },
  });
});

test("화면에 들어오면 녹화를 시작한다", () => {
  startClarity("/login");
  assert.deepEqual(loaded, ["https://www.clarity.ms/tag/abc123"]);
});

for (const path of ["/oauth/kakao/callback", "/oauth/kakao/callback/"]) {
  test(`로그인 인증 코드가 있는 화면은 녹화하지 않는다: ${path}`, () => {
    startClarity(path);
    assert.deepEqual(loaded, []);
  });
}

test("화면을 옮겨도 녹화를 다시 시작하지 않는다", () => {
  startClarity("/login");
  startClarity("/ask");
  assert.equal(loaded.length, 1);
});
