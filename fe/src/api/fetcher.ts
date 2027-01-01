import type { AuthResponse, ErrorResponse } from "./generated/model";
import { getAccessToken, getSession, signIn, signOut } from "./session.ts";

/** BE의 처리 상한(10초)보다 길게 두어, 서버가 보낸 오류를 먼저 받는다 */
const TIMEOUT_MS = 15_000;

export class ApiError extends Error {
  /** HTTP 상태. 0은 응답을 받지 못한 경우(네트워크, CORS, 타임아웃)이고 원인은 cause에 있다 */
  readonly status: number;
  /** 오류 본문. JSON이 아닌 응답(nginx의 502 HTML 등)은 null */
  readonly problem: ErrorResponse | null;
  /** 문의 접수 때 서버 로그를 찾는 값 */
  readonly requestId: string | null;

  constructor(
    status: number,
    problem: ErrorResponse | null,
    requestId: string | null,
    options?: ErrorOptions,
  ) {
    super(
      problem?.detail ?? (status === 0 ? "서버에 연결할 수 없습니다." : `HTTP ${status}`),
      options,
    );
    this.name = "ApiError";
    this.status = status;
    this.problem = problem;
    this.requestId = requestId;
  }

  get code() {
    return this.problem?.code ?? null;
  }
}

/** Orval이 생성하는 훅의 error 타입을 ApiError로 바꾼다 */
export type ErrorType<E> = E extends ErrorResponse ? ApiError : never;

function parseBody(text: string, contentType: string | null): unknown {
  if (text === "" || !contentType?.includes("json")) return undefined;
  try {
    return JSON.parse(text);
  } catch {
    return undefined;
  }
}

/** refresh 쿠키(Path=/auth)를 쓰는 경로. BE의 CSRF 검사가 사용자 지정 헤더를 요구한다 */
const AUTH_PATH = "/auth/";

async function request<T>(url: string, init?: RequestInit, token?: string | null): Promise<T> {
  const baseUrl = process.env.NEXT_PUBLIC_API_BASE_URL;
  if (!baseUrl) throw new Error("NEXT_PUBLIC_API_BASE_URL이 설정되지 않았습니다.");

  // AbortSignal.any는 지원 브라우저(Safari 16.4, Chrome 111)에 없어 취소와 타임아웃을 직접 합친다
  const caller = init?.signal;
  const controller = new AbortController();
  const cancel = () => controller.abort(caller?.reason);
  if (caller?.aborted) cancel();
  caller?.addEventListener("abort", cancel);
  const timer = setTimeout(
    () => controller.abort(new DOMException("요청 시간 초과", "TimeoutError")),
    TIMEOUT_MS,
  );

  let res: Response;
  let text: string;
  try {
    const headers = new Headers(init?.headers);
    const isAuth = url.startsWith(AUTH_PATH);
    if (isAuth) headers.set("X-Requested-With", "nugett");
    else if (token) headers.set("Authorization", `Bearer ${token}`);
    res = await fetch(baseUrl + url, {
      ...init,
      headers,
      credentials: isAuth ? "include" : init?.credentials,
      signal: controller.signal,
    });
    text = await res.text();
  } catch (e) {
    if (caller?.aborted) throw e;
    throw new ApiError(0, null, null, { cause: e });
  } finally {
    clearTimeout(timer);
    caller?.removeEventListener("abort", cancel);
  }

  const body = parseBody(text, res.headers.get("Content-Type"));
  if (!res.ok) {
    throw new ApiError(
      res.status,
      (body as ErrorResponse | undefined) ?? null,
      res.headers.get("X-Request-Id"),
    );
  }
  return body as T;
}

let refreshing: Promise<void> | null = null;

/**
 * refresh 쿠키로 새 Access Token을 받는다. 동시에 여러 번 불러도 요청은 하나만 보낸다.
 * 다른 탭과는 withAuthLock으로 차례를 지킨다. 뒤 탭은 앞 탭이 바꿔 둔 쿠키로 요청한다.
 */
export function refreshSession(): Promise<void> {
  refreshing ??= withAuthLock(async () => {
    const before = getAccessToken();
    try {
      const auth = await request<AuthResponse>("/auth/refresh", { method: "POST" });
      // 기다리는 사이 로그인·로그아웃으로 토큰이 바뀌었으면 이 응답은 지난 일이라 버린다
      if (getAccessToken() === before) signIn(auth);
    } catch (e) {
      // 401만 로그아웃이다. 503(토큰 저장소 장애)과 네트워크 오류는 쿠키가 남아 있어 다시 시도할 수 있다
      if (e instanceof ApiError && e.status === 401 && getAccessToken() === before) signOut();
      throw e;
    }
  }).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

/**
 * refresh 쿠키를 바꾸는 요청(로그인, refresh, 로그아웃)은 모든 탭에서 하나씩 보낸다.
 * refresh 토큰은 쓸 때마다 바뀌고 이전 값을 다시 쓰면 BE가 로그인 전체를 끊는다.
 * 또 refresh 실패 응답은 쿠키를 지우므로, 늦게 도착하면 방금 로그인해 받은 쿠키를 지운다.
 */
async function withAuthLock<T>(task: () => Promise<T>): Promise<T> {
  if (typeof navigator === "undefined" || !navigator.locks) return task();
  return await navigator.locks.request("nugett-auth", task);
}

/** 앱 시작 때 한 번 불러 로그인 상태를 복원한다 */
export async function restoreSession() {
  try {
    await refreshSession();
  } catch {
    // shortcut: 503·네트워크 오류도 비회원으로 보여준다. 다시 시도 화면이 필요해지면 상태를 따로 둔다
    if (getSession().status === "loading") signOut();
  }
}

/** 지금 로그인한 계정. 비회원과 확인 중은 null */
const currentMember = () => {
  const session = getSession();
  return session.status === "member" ? session.member.id : null;
};

/** 모든 API 요청이 지나는 함수. 화면에서는 직접 부르지 않고 생성된 훅을 쓴다 */
export async function fetcher<T>(url: string, init?: RequestInit): Promise<T> {
  if (url.startsWith(AUTH_PATH)) return withAuthLock(() => request<T>(url, init));
  const token = getAccessToken();
  const member = currentMember();
  try {
    return await request<T>(url, init, token);
  } catch (e) {
    if (!(e instanceof ApiError) || e.status !== 401) throw e;
    if (e.code !== "AUTH_TOKEN_EXPIRED") {
      // 위조·폐기된 토큰이면 다시 받아도 소용없다. 그 사이 새로 로그인했으면 새 토큰은 두고 간다
      if (token && e.code === "AUTH_TOKEN_INVALID" && getAccessToken() === token) signOut();
      throw e;
    }
    // 기다리는 사이 다른 요청이 이미 새 토큰을 받았으면 그것으로 다시 보낸다
    if (getAccessToken() === token) await refreshSession();
    // 그 사이 다른 계정으로 바뀌었으면 이전 계정의 요청을 새 계정으로 보내지 않는다
    if (currentMember() !== member) throw e;
    return request<T>(url, init, getAccessToken());
  }
}
