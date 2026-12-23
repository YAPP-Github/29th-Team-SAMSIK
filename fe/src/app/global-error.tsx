"use client";

import ErrorFallback from "@/components/error-fallback";

export default function GlobalError({ error }: { error: unknown }) {
  return (
    <html lang="ko">
      <body>
        <ErrorFallback error={error} />
      </body>
    </html>
  );
}
