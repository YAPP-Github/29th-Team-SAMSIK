import type { ErrorResponse } from "./generated/model";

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

/** 모든 API 요청이 지나는 함수. 화면에서는 직접 부르지 않고 생성된 훅을 쓴다 */
export async function fetcher<T>(url: string, init?: RequestInit): Promise<T> {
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
    res = await fetch(baseUrl + url, { ...init, signal: controller.signal });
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
