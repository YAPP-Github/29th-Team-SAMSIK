import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { beforeEach, test } from "node:test";
import { createKakaoAuthorizeUrl, readKakaoCallback } from "./kakao.ts";

const ORIGIN = "https://int.nugett.co.kr";

function memoryStorage() {
  const map = new Map<string, string>();
  return {
    getItem: (k: string) => map.get(k) ?? null,
    setItem: (k: string, v: string) => void map.set(k, v),
    removeItem: (k: string) => void map.delete(k),
  } as Storage;
}

/** 카카오로 보낸 주소에서 돌아올 때 받을 값을 꺼낸다 */
async function startLogin(returnTo: string, storage: Storage) {
  const url = new URL(await createKakaoAuthorizeUrl(returnTo, ORIGIN, storage));
  return {
    state: url.searchParams.get("state")!,
    nonce: url.searchParams.get("nonce")!,
    challenge: url.searchParams.get("code_challenge")!,
    params: url.searchParams,
  };
}

beforeEach(() => {
  process.env.NEXT_PUBLIC_KAKAO_CLIENT_ID = "rest-key";
});

test("카카오에는 돌아올 주소와 일회용 확인값을 함께 보낸다", async () => {
  const { params } = await startLogin("/me", memoryStorage());
  assert.equal(params.get("client_id"), "rest-key");
  assert.equal(params.get("redirect_uri"), "https://int.nugett.co.kr/oauth/kakao/callback");
  assert.equal(params.get("code_challenge_method"), "S256");
  assert.equal(params.get("scope"), null);
});

test("카카오 인증을 마치고 돌아오면 그 로그인을 이어간다", async () => {
  const storage = memoryStorage();
  const sent = await startLogin("/me", storage);

  const result = readKakaoCallback(`?code=c1&state=${sent.state}`, ORIGIN, storage);
  assert.ok(result.ok);
  assert.equal(result.returnTo, "/me");
  assert.equal(result.request.code, "c1");
  assert.equal(result.request.redirectUri, "https://int.nugett.co.kr/oauth/kakao/callback");
  assert.equal(result.request.nonce, sent.nonce);
  // BE가 카카오에 보낼 원본값은 처음 보낸 확인값과 짝이 맞아야 한다(RFC 7636)
  assert.equal(
    createHash("sha256").update(result.request.codeVerifier).digest("base64url"),
    sent.challenge,
  );
});

test("같은 콜백 주소를 다시 열면 로그인을 이어가지 않는다", async () => {
  const storage = memoryStorage();
  const { state } = await startLogin("/me", storage);
  readKakaoCallback(`?code=c1&state=${state}`, ORIGIN, storage);
  assert.deepEqual(readKakaoCallback(`?code=c1&state=${state}`, ORIGIN, storage), {
    ok: false,
    returnTo: "/",
  });
});

test("우리가 시작하지 않은 로그인 응답은 거절한다", async () => {
  const storage = memoryStorage();
  await startLogin("/ask", storage);
  assert.deepEqual(readKakaoCallback("?code=c1&state=forged", ORIGIN, storage), {
    ok: false,
    returnTo: "/ask",
  });
});

test("사용자가 동의를 취소하면 로그인을 이어가지 않는다", async () => {
  const storage = memoryStorage();
  const { state } = await startLogin("/ask", storage);
  assert.deepEqual(readKakaoCallback(`?error=access_denied&state=${state}`, ORIGIN, storage), {
    ok: false,
    returnTo: "/ask",
  });
});
