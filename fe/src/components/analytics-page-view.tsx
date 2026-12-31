"use client";

import { usePathname, useSearchParams } from "next/navigation";
import { useEffect } from "react";

import { trackPageView } from "@/utils/analytics";
import { startClarity } from "@/utils/clarity";

export default function AnalyticsPageView() {
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const routeKey = `${pathname}?${searchParams.toString()}`;

  useEffect(() => {
    trackPageView(routeKey);
  }, [routeKey]);

  useEffect(() => {
    startClarity(pathname);
  }, [pathname]);

  return null;
}
