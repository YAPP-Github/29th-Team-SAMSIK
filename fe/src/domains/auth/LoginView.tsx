import Image from "next/image";
import type { ReactNode } from "react";
import { BottomCta } from "@/components/BottomCta";
import { Screen } from "@/components/Screen";
import kakao from "./images/kakao.svg";
import wordmark from "./images/wordmark.svg";
import { LoginCharacters } from "./LoginCharacters";

type LoginViewProps = {
  onStart: () => void;
  error?: string | null;
  /** 줄은 \n으로 나눈다. 없으면 처음 시작하는 사람에게 보여주는 제목 */
  title?: string;
  /** 버튼 위에 함께 보여줄 내용. 예: 로그인하면 보낼 질문 */
  children?: ReactNode;
};

export function LoginView({
  onStart,
  error,
  title = "내 경험, 궁금한\n사람이 있어요",
  children,
}: LoginViewProps) {
  return (
    <Screen
      bottom={
        <BottomCta>
          {error && (
            <p role="alert" className="text-center text-body-2 text-danger">
              {error}
            </p>
          )}
          <button
            type="button"
            onClick={onStart}
            className="flex h-13.5 w-full items-center justify-center gap-3 rounded-r5 bg-kakao text-body-1 font-semibold text-kakao-label"
          >
            <Image src={kakao} alt="" />
            카카오로 시작하기
          </button>
        </BottomCta>
      }
    >
      <div className="flex flex-1 flex-col items-center pt-17">
        <Image src={wordmark} alt="nugett" />
        <h1
          className={`mt-6 text-center font-bold whitespace-pre-line text-gray-900 ${children ? "text-title-3" : "text-title-2"}`}
        >
          {title}
        </h1>
        {children ? (
          <>
            {/* 시안 간격은 52px이고, 화면이 낮으면 버튼이 내용을 가리지 않게 줄어든다 */}
            <div className="max-h-13 min-h-4 flex-1" />
            <LoginCharacters size="M" />
            <div className="max-h-13 min-h-4 flex-1" />
            <div className="w-full px-5">{children}</div>
          </>
        ) : (
          <div className="mt-16">
            <LoginCharacters size="L" />
          </div>
        )}
      </div>
    </Screen>
  );
}
