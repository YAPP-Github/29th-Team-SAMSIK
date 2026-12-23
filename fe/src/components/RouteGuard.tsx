"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { useSession } from "@/hooks/useSession";
import { isPublicRoute, loginPath } from "@/routes";

/** 회원 전용 경로를 지킨다. 로그인 확인이 끝나기 전에는 화면을 그리지 않아 로그인 화면이 깜빡이지 않는다 */
export function RouteGuard({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { status } = useSession();
  const isPublic = isPublicRoute(pathname);

  useEffect(() => {
    if (!isPublic && status === "guest") {
      router.replace(loginPath(pathname + window.location.search));
    }
  }, [isPublic, status, pathname, router]);

  return isPublic || status === "member" ? children : null;
}
