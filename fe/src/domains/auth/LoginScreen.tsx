"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useSession } from "@/hooks/useSession";
import { safeReturnTo } from "@/routes";
import { createKakaoAuthorizeUrl } from "./kakao";
import { LoginView } from "./LoginView";

const readReturnTo = () =>
  safeReturnTo(new URLSearchParams(window.location.search).get("returnTo"));

export function LoginScreen() {
  const router = useRouter();
  const { status } = useSession();
  const [error, setError] = useState<string | null>(null);

  // 이미 로그인했으면 돌아갈 곳으로 보낸다
  useEffect(() => {
    if (status === "member") router.replace(readReturnTo());
  }, [status, router]);

  async function startKakaoLogin() {
    try {
      window.location.assign(await createKakaoAuthorizeUrl(readReturnTo(), window.location.origin));
    } catch (e) {
      setError(e instanceof Error ? e.message : "로그인을 시작하지 못했습니다.");
    }
  }

  return (
    <div className="flex min-h-dvh flex-col">
      <LoginView onStart={startKakaoLogin} error={error} />
    </div>
  );
}
