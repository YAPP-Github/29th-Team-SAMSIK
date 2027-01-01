import type { AuthMemberResponse, AuthResponse } from "./generated/model";

/** 앱 시작 직후 refresh 결과를 기다리는 동안은 loading이다 */
export type Session =
  { status: "loading" } | { status: "guest" } | { status: "member"; member: AuthMemberResponse };

// Access Token은 XSS로 빼가기 어렵게 메모리에만 둔다. 새로고침하면 refresh 쿠키로 다시 받는다
let accessToken: string | null = null;
let session: Session = { status: "loading" };
const listeners = new Set<() => void>();

function update(next: Session) {
  session = next;
  listeners.forEach((listener) => listener());
}

export const getAccessToken = () => accessToken;
export const getSession = () => session;

export function subscribeSession(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** 로그인·refresh 응답으로 회원 상태가 된다 */
export function signIn({ accessToken: token, member }: AuthResponse) {
  accessToken = token;
  update({ status: "member", member });
}

/** 토큰을 버리고 비회원 상태가 된다. refresh 쿠키는 BE(/auth/logout, refresh 실패)가 지운다 */
export function signOut() {
  accessToken = null;
  update({ status: "guest" });
}
