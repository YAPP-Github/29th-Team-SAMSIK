"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useEffect, useState, type ReactNode } from "react";
import { ApiError, restoreSession } from "@/api/fetcher";
import { RouteGuard } from "@/components/RouteGuard";

function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        // 4xx는 다시 보내도 같은 결과라 바로 오류로 보여준다. 그 밖은 기본값대로 3번 재시도한다
        retry: (failureCount, error) =>
          !(error instanceof ApiError && error.status >= 400 && error.status < 500) &&
          failureCount < 3,
      },
    },
  });
}

export function Providers({ children }: { children: ReactNode }) {
  const [queryClient] = useState(createQueryClient);
  useEffect(() => {
    void restoreSession();
  }, []);
  return (
    <QueryClientProvider client={queryClient}>
      <RouteGuard>{children}</RouteGuard>
    </QueryClientProvider>
  );
}
