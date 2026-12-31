import Image from "next/image";
import characters from "./images/characters.svg";
import kakao from "./images/kakao.svg";
import wordmark from "./images/wordmark.svg";

type LoginViewProps = { onStart: () => void; error?: string | null };

export function LoginView({ onStart, error }: LoginViewProps) {
  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col items-center pt-19 pb-5">
      <Image src={wordmark} alt="nugett" />
      <h1 className="mt-5 text-center text-title-2 font-bold text-gray-900">
        내 경험,
        <br />
        궁금한 사람이 있어요
      </h1>
      <Image src={characters} alt="" className="my-auto" />
      <div className="w-full px-5">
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
