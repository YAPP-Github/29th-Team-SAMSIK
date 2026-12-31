"use client";

import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { useSession } from "@/hooks/useSession";
import { loginPath } from "@/routes";

const DRAFT_KEY = "nugett.ask-draft";

/** 테스트용 공개 화면. 비회원도 쓰고, 보낼 때만 로그인한다. 실제 질문 쓰기 화면이 나오면 지운다 */
export default function AskPage() {
  const router = useRouter();
  const { status } = useSession();
  const draft = useRef<HTMLTextAreaElement>(null);
  const [sent, setSent] = useState(false);

  // 카카오 로그인에 다녀오면 앱이 새로 뜨므로 입력한 내용을 sessionStorage에서 되살린다
  useEffect(() => {
    if (draft.current) draft.current.value = sessionStorage.getItem(DRAFT_KEY) ?? "";
  }, []);

  function send() {
    if (status !== "member") {
      router.push(loginPath("/ask"));
      return;
    }
    sessionStorage.removeItem(DRAFT_KEY);
    setSent(true);
  }

  if (sent) {
    return (
      <main className="flex min-h-dvh items-center justify-center font-semibold">
        질문을 보냈어요
      </main>
    );
  }
  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col gap-4 px-5 pt-20 pb-8">
      <h1 className="text-heading-2 font-semibold">질문 쓰기</h1>
      <textarea
        ref={draft}
        aria-label="질문"
        onChange={(e) => sessionStorage.setItem(DRAFT_KEY, e.target.value)}
        className="min-h-40 rounded-r4 border border-gray-400 p-4"
        placeholder="내용을 자유롭게 작성해주세요."
      />
      <button
        type="button"
        onClick={send}
        disabled={status === "loading"}
        className="mt-auto h-13.5 rounded-r4 bg-gray-1000 font-semibold text-static-white disabled:opacity-50"
      >
        {status === "member" ? "질문 보내기" : "로그인하고 질문하기"}
      </button>
    </main>
  );
}
