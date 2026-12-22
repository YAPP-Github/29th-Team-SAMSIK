/** 비회원도 들어올 수 있는 경로. 여기에 없는 경로는 모두 회원 전용이다 */
const PUBLIC_ROUTES = ["/login", "/oauth/kakao/callback", "/ask"];

export const isPublicRoute = (pathname: string) =>
  PUBLIC_ROUTES.includes(pathname.replace(/\/+$/, "") || "/");

/** 로그인 뒤 돌아갈 곳. 다른 사이트로 보내는 주소(//evil.com, https://…)는 홈으로 바꾼다 */
export function safeReturnTo(value: string | null | undefined) {
  return value?.startsWith("/") && !value.startsWith("//") && !value.startsWith("/\\")
    ? value
    : "/";
}

export const loginPath = (returnTo: string) =>
  `/login?returnTo=${encodeURIComponent(safeReturnTo(returnTo))}`;
