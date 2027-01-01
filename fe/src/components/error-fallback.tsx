"use client";

import * as Sentry from "@sentry/nextjs";
import { useEffect } from "react";

export default function ErrorFallback({ error }: { error: unknown }) {
  useEffect(() => {
    Sentry.captureException(error);
  }, [error]);

  return (
    <main role="alert">
      <p>일시적인 오류가 발생했습니다.</p>
      <button type="button" onClick={() => window.location.reload()}>
        다시 시도
      </button>
    </main>
  );
}
