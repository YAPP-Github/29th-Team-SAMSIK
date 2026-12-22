import assert from "node:assert/strict";
import { test } from "node:test";
import { isPublicRoute, loginPath, safeReturnTo } from "./routes.ts";

test("공개 경로에 없는 곳은 회원 전용이다", () => {
  assert.equal(isPublicRoute("/login"), true);
  assert.equal(isPublicRoute("/login/"), true);
  assert.equal(isPublicRoute("/me"), false);
  assert.equal(isPublicRoute("/"), false);
});

test("돌아갈 곳은 이 사이트 안의 경로만 받는다", () => {
  assert.equal(safeReturnTo("/ask?x=1"), "/ask?x=1");
  for (const bad of ["//evil.com", "/\\evil.com", "https://evil.com", "", null]) {
    assert.equal(safeReturnTo(bad), "/");
  }
  assert.equal(loginPath("/me?a=b"), "/login?returnTo=%2Fme%3Fa%3Db");
});
