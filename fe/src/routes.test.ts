import assert from "node:assert/strict";
import { test } from "node:test";
import { isPublicRoute, loginPath, safeReturnTo } from "./routes.ts";

for (const path of ["/login", "/login/", "/ask", "/test", "/test2", "/test2/home"]) {
  test(`공개로 정한 화면은 누구나 들어간다: ${path}`, () => {
    assert.equal(isPublicRoute(path), true);
  });
}

for (const path of ["/", "/me", "/test7", "/testing"]) {
  test(`공개로 정하지 않은 화면은 회원만 들어간다: ${path}`, () => {
    assert.equal(isPublicRoute(path), false);
  });
}

test("로그인 후 이 사이트의 화면으로 돌아간다", () => {
  assert.equal(safeReturnTo("/ask?x=1#top"), "/ask?x=1#top");
});

// 브라우저는 주소의 탭·줄바꿈을 지우고, 역슬래시를 슬래시로 읽는다
for (const value of [
  "//evil.com",
  "/\\evil.com",
  "/\t/evil.com",
  "/\n/evil.com",
  "https://evil.com",
]) {
  test(`로그인 후 다른 사이트로 보내는 주소는 홈으로 바꾼다: ${JSON.stringify(value)}`, () => {
    assert.equal(safeReturnTo(value), "/");
  });
}

for (const value of ["", null]) {
  test(`돌아갈 곳이 없으면 홈으로 간다: ${JSON.stringify(value)}`, () => {
    assert.equal(safeReturnTo(value), "/");
  });
}

test("로그인 화면 주소에 돌아갈 곳을 그대로 실어 보낸다", () => {
  assert.equal(loginPath("/me?a=b"), "/login?returnTo=%2Fme%3Fa%3Db");
});
