export const KAKAO_CALLBACK_ROUTE = "/oauth/kakao/callback";

/** 비회원도 들어올 수 있는 경로. 여기에 없는 경로는 모두 회원 전용이다 */
const PUBLIC_ROUTES = ["/login", KAKAO_CALLBACK_ROUTE, "/ask"];

/** UT 화면: /test, /test1 ~ /test6과 그 아래. UT가 끝나면 지운다 */
const UT_ROUTE = /^\/test[1-6]?(\/|$)/;

export const isPublicRoute = (pathname: string) =>
  UT_ROUTE.test(pathname) || PUBLIC_ROUTES.includes(pathname.replace(/\/+$/, "") || "/");

// 주소를 해석만 하는 가상의 기준. 해석 결과가 이 기준 밖이면 다른 사이트로 가는 주소다
const BASE = "https://nugett.invalid";

/**
 * 로그인 뒤 돌아갈 곳. 다른 사이트로 보내는 주소는 홈으로 바꾼다.
 * 글자로만 검사하면 `/<탭>/evil.com`처럼 브라우저가 제어문자를 지우고 `//evil.com`으로 읽는 주소를 놓쳐서,
 * 브라우저와 같은 규칙으로 해석해 본다.
 */
export function safeReturnTo(value: string | null | undefined) {
  if (!value?.startsWith("/")) return "/";
  const url = new URL(value, BASE);
  return url.origin === BASE ? url.pathname + url.search + url.hash : "/";
}

export const loginPath = (returnTo: string) =>
  `/login?returnTo=${encodeURIComponent(safeReturnTo(returnTo))}`;
