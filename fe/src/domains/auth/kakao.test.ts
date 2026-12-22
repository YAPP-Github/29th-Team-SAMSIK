import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { beforeEach, test } from "node:test";
import { codeChallenge, createKakaoAuthorizeUrl, readKakaoCallback } from "./kakao.ts";

const ORIGIN = "https://int.nugett.co.kr";

function memoryStorage() {
  const map = new Map<string, string>();
  return {
    getItem: (k: string) => map.get(k) ?? null,
    setItem: (k: string, v: string) => void map.set(k, v),
    removeItem: (k: string) => void map.delete(k),
  } as Storage;
}

beforeEach(() => {
  process.env.NEXT_PUBLIC_KAKAO_CLIENT_ID = "rest-key";
});

test("PKCE challenge는 verifier의 SHA-256을 base64url로 바꾼 값이다", async () => {
  const verifier = "a".repeat(43);
  assert.equal(
    await codeChallenge(verifier),
    createHash("sha256").update(verifier).digest("base64url"),
  );
});

test("카카오에 다녀오면 저장해 둔 값으로 로그인 요청을 만든다", async () => {
  const storage = memoryStorage();
  const url = new URL(await createKakaoAuthorizeUrl("/me", ORIGIN, storage));
  const state = url.searchParams.get("state")!;
  assert.equal(url.searchParams.get("redirect_uri"), `${ORIGIN}/oauth/kakao/callback`);
  assert.equal(url.searchParams.get("code_challenge_method"), "S256");

  const result = readKakaoCallback(`?code=c1&state=${state}`, ORIGIN, storage);
  assert.ok(result.ok);
  assert.equal(result.returnTo, "/me");
  assert.equal(result.request.code, "c1");
  assert.equal(result.request.nonce, url.searchParams.get("nonce"));
  assert.match(result.request.codeVerifier, /^[A-Za-z0-9\-._~]{43,128}$/);
  assert.equal(
    await codeChallenge(result.request.codeVerifier),
    url.searchParams.get("code_challenge"),
  );

  // 같은 콜백을 다시 열면(새로고침, 뒤로 가기) 저장한 값이 없어 거절한다
  assert.equal(readKakaoCallback(`?code=c1&state=${state}`, ORIGIN, storage).ok, false);
});

test("state가 다르거나 사용자가 취소하면 실패한다", async () => {
  const storage = memoryStorage();
  await createKakaoAuthorizeUrl("/ask", ORIGIN, storage);
  assert.deepEqual(readKakaoCallback("?code=c1&state=forged", ORIGIN, storage), {
    ok: false,
    returnTo: "/ask",
  });

  const url = new URL(await createKakaoAuthorizeUrl("/ask", ORIGIN, storage));
  const state = url.searchParams.get("state")!;
  assert.deepEqual(readKakaoCallback(`?error=access_denied&state=${state}`, ORIGIN, storage), {
    ok: false,
    returnTo: "/ask",
  });
});
