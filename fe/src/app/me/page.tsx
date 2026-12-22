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
      <h1 className="text-2xl font-bold">{session.member.nickname ?? "이름 없음"}님</h1>
      <p className="text-sm text-grey-500">
        {session.member.provider} · {session.member.id}
      </p>
      {logout.error && (
        <p role="alert" className="text-sm text-danger">
          {logout.error.message}
        </p>
      )}
      <button
        type="button"
        onClick={() => logout.mutate()}
        disabled={logout.isPending}
        className="mt-auto mb-8 h-13.5 rounded-xl bg-grey-900 font-semibold text-white disabled:opacity-50"
      >
        로그아웃
      </button>
    </main>
  );
}
