import Image from "next/image";
import type { ReactNode } from "react";
import characters from "./images/characters.svg";
import kakao from "./images/kakao.svg";
import wordmark from "./images/wordmark.svg";

type LoginViewProps = {
  onStart: () => void;
  error?: string | null;
  /** 없으면 처음 시작하는 사람에게 보여주는 제목 */
  title?: ReactNode;
  /** 버튼 위에 함께 보여줄 내용. 예: 로그인하면 보낼 질문 */
  children?: ReactNode;
};

export function LoginView({ onStart, error, title, children }: LoginViewProps) {
  return (
    <main className="flex w-full flex-1 flex-col items-center pt-19 pb-5">
      <Image src={wordmark} alt="nugett" />
      <h1 className="mt-5 text-center text-title-2 font-bold text-gray-900">
        {title ?? (
          <>
            내 경험, 궁금한
            <br />
            사람이 있어요
          </>
        )}
      </h1>
      <Image src={characters} alt="" className="my-auto" />
      <div className="w-full px-5">
        {children}
        {error && (
          <p role="alert" className="mb-3 text-center text-body-2 text-danger">
            {error}
          </p>
        )}
        <button
          type="button"
          onClick={onStart}
          className="flex h-13.5 w-full items-center justify-center gap-3 rounded-r4 bg-kakao text-body-1 font-semibold text-kakao-label"
        >
          <Image src={kakao} alt="" />
          카카오로 시작하기
        </button>
      </div>
    </main>
  );
}
