import type { SocialLoginRequest } from "@/api/generated/model";
import { safeReturnTo } from "../../routes.ts";

const AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";
const STORAGE_KEY = "nugett.kakao-login";
export const CALLBACK_PATH = "/oauth/kakao/callback";

/** 카카오에 다녀오는 동안 보관하는 값. 카카오 페이지를 거치면 앱 메모리가 사라져 sessionStorage에 둔다 */
type Pending = { state: string; nonce: string; codeVerifier: string; returnTo: string };

/** 32바이트 난수를 base64url로. PKCE code_verifier 형식(43자)에 맞는다 */
function randomString() {
  return base64Url(crypto.getRandomValues(new Uint8Array(32)));
}

function base64Url(bytes: Uint8Array) {
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

export async function codeChallenge(verifier: string) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier));
  return base64Url(new Uint8Array(digest));
}

/** 카카오 인가 주소를 만들고 돌아올 때 확인할 값을 저장한다 */
export async function createKakaoAuthorizeUrl(
  returnTo: string,
  origin: string,
  storage: Storage = sessionStorage,
) {
  const clientId = process.env.NEXT_PUBLIC_KAKAO_CLIENT_ID;
  if (!clientId) throw new Error("NEXT_PUBLIC_KAKAO_CLIENT_ID가 설정되지 않았습니다.");

  const pending: Pending = {
    state: randomString(),
    nonce: randomString(),
    codeVerifier: randomString(),
    returnTo: safeReturnTo(returnTo),
  };
  storage.setItem(STORAGE_KEY, JSON.stringify(pending));

  // scope는 넣지 않는다. 넣으면 그 항목만 동의받아 콘솔에 설정한 닉네임·프로필 사진 동의가 빠진다
  const params = new URLSearchParams({
    response_type: "code",
    client_id: clientId,
    redirect_uri: origin + CALLBACK_PATH,
    state: pending.state,
    nonce: pending.nonce,
    code_challenge: await codeChallenge(pending.codeVerifier),
    code_challenge_method: "S256",
  });
  return `${AUTHORIZE_URL}?${params}`;
}

export type KakaoCallback =
  { ok: true; request: SocialLoginRequest; returnTo: string } | { ok: false; returnTo: string };

/** 콜백 주소의 값을 저장해 둔 값과 맞춰 본다. 저장한 값은 한 번만 쓰고 지운다 */
export function readKakaoCallback(
  search: string,
  origin: string,
  storage: Storage = sessionStorage,
): KakaoCallback {
  const raw = storage.getItem(STORAGE_KEY);
  storage.removeItem(STORAGE_KEY);
  const pending = raw ? (JSON.parse(raw) as Pending) : null;
  const params = new URLSearchParams(search);
  const returnTo = safeReturnTo(pending?.returnTo);
  const code = params.get("code");

  // 사용자가 취소했거나(error=access_denied), state가 달라 우리가 시작하지 않은 로그인이면(CSRF) 실패다
  if (!pending || !code || params.get("state") !== pending.state) return { ok: false, returnTo };
  return {
    ok: true,
    returnTo,
    request: {
      code,
      redirectUri: origin + CALLBACK_PATH,
      nonce: pending.nonce,
      codeVerifier: pending.codeVerifier,
    },
  };
}
