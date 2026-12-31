"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useSession } from "@/hooks/useSession";
import { safeReturnTo } from "@/routes";
import { createKakaoAuthorizeUrl } from "./kakao";

/** 와이어프레임 O1의 키워드 위치(375px 화면 기준) */
const KEYWORDS = [
  { text: "편입", className: "top-0 left-68.5 text-heading-2 font-semibold" },
  { text: "대외활동", className: "top-3.5 left-34 text-body-2 font-semibold" },
  { text: "이직", className: "top-6 left-15 text-heading-2 font-semibold" },
  { text: "직무전환", className: "top-15.5 left-52 text-body-1 font-semibold" },
  { text: "복수전공", className: "top-19 left-32.5 text-body-2 font-semibold" },
  { text: "유학", className: "top-19.5 left-9 text-heading-2 font-semibold" },
  { text: "교환학생", className: "top-25 left-67 text-body-2 font-semibold" },
  { text: "전과", className: "top-31 left-29 text-body-2 font-semibold" },
  { text: "연봉협상", className: "top-36 left-54 text-body-2 font-semibold" },
  { text: "워홀", className: "top-37.5 left-73.5 text-heading-2 font-semibold" },
  { text: "창업", className: "top-41.5 left-12.5 text-title-3 font-bold" },
  { text: "취업", className: "top-43.5 left-41.5 text-heading-2 font-semibold" },
];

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
    <main className="mx-auto flex min-h-dvh w-full max-w-sm flex-col items-center pt-38 pb-8">
      <p className="text-body-1 font-semibold">nugett</p>
      <h1 className="mt-7 text-center text-title-3 font-bold">
        내 경험,
        <br />
        궁금한 사람이 있어요
      </h1>

      <div aria-hidden className="relative mt-auto h-52 w-93.75">
        {KEYWORDS.map(({ text, className }) => (
          <span key={text} className={`absolute ${className}`}>
            {text}
          </span>
        ))}
      </div>

      <div className="mt-14 w-full px-5">
        {error && (
          <p role="alert" className="mb-3 text-center text-body-2 text-danger">
            {error}
          </p>
        )}
        <button
          type="button"
          onClick={startKakaoLogin}
          className="flex h-13.5 w-full items-center justify-center gap-2 rounded-r4 bg-kakao text-body-1 font-semibold text-kakao-label"
        >
          <KakaoSymbol />
          카카오로 시작하기
        </button>
      </div>
    </main>
  );
}

/** 카카오 말풍선 심볼 */
function KakaoSymbol() {
  return (
    <svg aria-hidden width="20" height="20" viewBox="0 0 20 20" fill="currentColor">
      <path d="M10 2.5c-4.7 0-8.5 2.96-8.5 6.6 0 2.36 1.6 4.44 4 5.6l-.82 3.02c-.07.27.23.48.46.33L8.73 15.7c.42.05.84.08 1.27.08 4.7 0 8.5-2.96 8.5-6.6S14.7 2.5 10 2.5Z" />
    </svg>
  );
}
