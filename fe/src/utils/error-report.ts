// Only fixed categories and same-origin build chunk coordinates are reported.
// Never serialize error.message, the raw stack, URL, request or response body.
type ErrorKind =
  "runtime" | "unhandled_rejection" | "render" | "api_http" | "api_network" | "api_timeout";
type Environment = "dev" | "prod";
type ErrorName =
  | "Error"
  | "TypeError"
  | "ReferenceError"
  | "SyntaxError"
  | "RangeError"
  | "URIError"
  | "EvalError"
  | "AggregateError"
  | "DOMException"
  | "TimeoutError"
  | "Unknown";

type Source = { file: string; line: number; column: number };
type Context = { origin: string; pathname: string };
export type ErrorReportInput =
  | { kind: "runtime"; error: unknown; filename?: string; line?: number; column?: number }
  | { kind: "unhandled_rejection" | "render" | "api_network"; error: unknown }
  | { kind: "api_http"; status: number };

export type ErrorReport = {
  env: Environment;
  kind: ErrorKind;
  errorName: ErrorName;
  route: "/" | "other";
  status?: number;
  source?: Source;
  fingerprint: string;
  occurredAt: string;
};

type Transport = (payload: ErrorReport) => void | Promise<unknown>;

const DEDUP_MS = 60_000;
const MAX_REPORTS_PER_WINDOW = 10;
const REQUEST_TIMEOUT_MS = 5_000;
const ALLOWED_NAMES = new Set<string>([
  "Error",
  "TypeError",
  "ReferenceError",
  "SyntaxError",
  "RangeError",
  "URIError",
  "EvalError",
  "AggregateError",
  "DOMException",
  "TimeoutError",
]);

function errorName(error: unknown): string {
  if (
    error instanceof Error ||
    (typeof DOMException !== "undefined" && error instanceof DOMException)
  ) {
    return error.name;
  }
  return "Unknown";
}

// Only allow Next's statically built JS assets, never arbitrary URL paths.
function sourceFromUrl(
  raw: string,
  line: number,
  column: number,
  origin: string,
): Source | undefined {
  if (
    !Number.isSafeInteger(line) ||
    !Number.isSafeInteger(column) ||
    line < 1 ||
    column < 1 ||
    line > 10_000_000 ||
    column > 10_000_000
  ) {
    return;
  }
  try {
    const url = new URL(raw, origin);
    if (url.origin !== origin || url.username || url.password) return;
    const match = /^\/_next\/static\/chunks\/([a-zA-Z0-9_.~/-]{1,120}\.js)$/.exec(url.pathname);
    if (!match) return;
    return { file: match[1], line, column };
  } catch {
    return;
  }
}

function findSource(input: ErrorReportInput, origin: string): Source | undefined {
  if ("error" in input && input.error instanceof Error && typeof input.error.stack === "string") {
    // Never transmit the original stack. Ignore its first (message) line.
    for (const line of input.error.stack.slice(0, 8_192).split("\n").slice(1, 16)) {
      const match = /(https?:\/\/[^\s()]+?):(\d+):(\d+)\)?$/.exec(line.trim());
      if (!match) continue;
      const source = sourceFromUrl(match[1], Number(match[2]), Number(match[3]), origin);
      if (source) return source;
    }
  }
  if (input.kind === "runtime" && input.filename) {
    return sourceFromUrl(input.filename, input.line ?? 0, input.column ?? 0, origin);
  }
}

function fingerprintOf(parts: Array<string | number>) {
  // Hash fixed, already-sanitized metadata only. This is for grouping, not security.
  let hash = 2166136261;
  for (const char of JSON.stringify(parts)) {
    hash = Math.imul(hash ^ char.charCodeAt(0), 16777619);
  }
  return (hash >>> 0).toString(16).padStart(8, "0");
}

export function createErrorReporter({
  env,
  send,
  getContext,
  now = Date.now,
}: {
  env?: Environment;
  send?: Transport;
  getContext: () => Context | undefined;
  now?: () => number;
}) {
  const recent = new Map<string, number>();

  return async (input: ErrorReportInput): Promise<void> => {
    try {
      if (!env || !send) return;
      const context = getContext();
      if (!context) return;

      let kind: ErrorKind = input.kind;
      let status: number | undefined;
      const name = "error" in input ? errorName(input.error) : "Unknown";
      if (name === "AbortError") return;
      if (input.kind === "api_http") {
        if (!Number.isInteger(input.status) || input.status < 500 || input.status > 599) return;
        status = input.status;
      }
      if (kind === "api_network" && name === "TimeoutError") kind = "api_timeout";

      const normalizedName = (ALLOWED_NAMES.has(name) ? name : "Unknown") as ErrorName;
      // Only pre-agreed static route labels; add new routes here as the service grows.
      const route = context.pathname === "/" ? "/" : "other";
      const source = kind.startsWith("api_") ? undefined : findSource(input, context.origin);
      const group = kind.startsWith("api_") ? kind : "javascript";
      const fingerprint = fingerprintOf([
        group,
        normalizedName,
        route,
        status ?? 0,
        source?.file ?? "",
        source?.line ?? 0,
        source?.column ?? 0,
      ]);
      const timestamp = now();
      for (const [key, seenAt] of recent) {
        if (timestamp - seenAt >= DEDUP_MS) recent.delete(key);
      }
      if (recent.has(fingerprint) || recent.size >= MAX_REPORTS_PER_WINDOW) return;

      // Reserve before calling send so overlapping events cannot send duplicates.
      recent.set(fingerprint, timestamp);
      await send({
        env,
        kind,
        errorName: normalizedName,
        route,
        ...(status === undefined ? {} : { status }),
        ...(source ? { source } : {}),
        fingerprint,
        occurredAt: new Date(timestamp).toISOString(),
      });
    } catch {
      // Monitoring must never reject into unhandledrejection or recursively report itself.
    }
  };
}

// Intentionally use raw fetch instead of a monitored API wrapper. No retry or console logging.
export async function sendErrorReport(
  payload: ErrorReport,
  endpoint: string,
  fetcher: typeof fetch = fetch,
): Promise<boolean> {
  try {
    const url = new URL(endpoint);
    if (url.protocol !== "https:" || url.username || url.password || url.search || url.hash)
      return false;
    const response = await fetcher(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
      credentials: "omit",
      redirect: "error",
      cache: "no-store",
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
    return response.ok;
  } catch {
    return false;
  }
}

const appEnv = process.env.NEXT_PUBLIC_APP_ENV;
const endpoint = process.env.NEXT_PUBLIC_ERROR_REPORT_URL;
const env = appEnv === "development" ? "dev" : appEnv === "production" ? "prod" : undefined;
const reporter = createErrorReporter({
  env: process.env.NODE_ENV === "production" ? env : undefined,
  send: endpoint ? (payload) => sendErrorReport(payload, endpoint) : undefined,
  getContext: () => {
    if (typeof window === "undefined") return;
    const { origin, pathname, hostname } = window.location;
    if (hostname === "localhost" || hostname === "127.0.0.1" || hostname === "[::1]") return;
    return { origin, pathname };
  },
});

/** Fire-and-forget; does not change the caller's error handling. */
export function reportError(input: ErrorReportInput): void {
  void reporter(input);
}

export function installGlobalErrorListeners(
  target: EventTarget,
  report: (input: ErrorReportInput) => void = reportError,
): () => void {
  const onError: EventListener = (event) => {
    // Ignore element/resource load errors; only capture script execution errors.
    if (!("error" in event)) return;
    const { error, filename, lineno, colno } = event as ErrorEvent;
    report({ kind: "runtime", error, filename, line: lineno, column: colno });
  };
  const onRejection: EventListener = (event) => {
    if (!("reason" in event)) return;
    report({ kind: "unhandled_rejection", error: (event as PromiseRejectionEvent).reason });
  };
  target.addEventListener("error", onError);
  target.addEventListener("unhandledrejection", onRejection);
  return () => {
    target.removeEventListener("error", onError);
    target.removeEventListener("unhandledrejection", onRejection);
  };
}
