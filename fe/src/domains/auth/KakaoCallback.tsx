"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { useLoginWithKakao } from "@/api/generated/client";
import { signIn } from "@/api/session";
import { loginPath } from "@/routes";
import { readKakaoCallback } from "./kakao";

/** 카카오에서 돌아온 code로 로그인하고 원래 화면으로 보낸다 */
export function KakaoCallback() {
  const router = useRouter();
  const login = useLoginWithKakao();
  const { mutate } = login;
  // 실패 뒤 다시 로그인할 때도 원래 화면으로 돌아가게 둔다. 저장해 둔 값은 이미 지웠다
  const [returnTo, setReturnTo] = useState("/");
  // code는 한 번만 쓸 수 있다. 개발 모드(StrictMode)에서 effect가 두 번 돌아도 한 번만 보낸다
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;

    const result = readKakaoCallback(window.location.search, window.location.origin);
    if (!result.ok) {
      router.replace(loginPath(result.returnTo));
      return;
    }
    mutate(
      { data: result.request },
      {
        onSuccess: (auth) => {
          signIn(auth);
          router.replace(result.returnTo);
        },
        onError: () => setReturnTo(result.returnTo),
      },
    );
  }, [mutate, router]);

  if (!login.error) {
    return (
      <main className="flex min-h-dvh items-center justify-center text-gray-700">로그인 중…</main>
    );
  }
  return (
    <main className="flex min-h-dvh flex-col items-center justify-center gap-3 px-5 text-center">
      <p role="alert" className="font-semibold">
        {login.error.message}
      </p>
      {login.error.requestId && (
        <p className="text-body-2 text-gray-700">문의 번호 {login.error.requestId}</p>
      )}
      <Link href={loginPath(returnTo)} className="text-body-2 underline">
        다시 로그인하기
      </Link>
    </main>
  );
}
