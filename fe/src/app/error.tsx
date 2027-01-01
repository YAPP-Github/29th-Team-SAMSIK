"use client";

import ErrorFallback from "@/components/error-fallback";

export default function ErrorPage({ error }: { error: unknown }) {
  return <ErrorFallback error={error} />;
}
