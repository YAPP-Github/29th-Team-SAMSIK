"use client";

import { useLogout } from "@/api/generated/client";
import { signOut } from "@/api/session";
import { useSession } from "@/hooks/useSession";

/** 테스트용 회원 전용 화면. 실제 내 프로필 화면이 나오면 지운다 */
export default function MePage() {
  const session = useSession();
  const logout = useLogout({ mutation: { onSuccess: signOut } });
  if (session.status !== "member") return null;

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col gap-4 px-5 pt-20">
      <h1 className="text-title-3 font-bold">{session.member.nickname ?? "이름 없음"}님</h1>
      <p className="text-body-2 text-gray-700">
        {session.member.provider} · {session.member.id}
      </p>
      {logout.error && (
        <p role="alert" className="text-body-2 text-danger">
          {logout.error.message}
        </p>
      )}
      <button
        type="button"
        onClick={() => logout.mutate()}
        disabled={logout.isPending}
        className="mt-auto mb-8 h-13.5 rounded-r4 bg-gray-1000 font-semibold text-static-white disabled:opacity-50"
      >
        로그아웃
      </button>
    </main>
  );
}
