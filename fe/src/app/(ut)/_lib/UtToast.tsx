"use client";

import { usePathname } from "next/navigation";
import { createContext, use, useRef, useState, type ReactNode } from "react";
import { saveRecord } from "./records";

const SHOW_MS = 2000;

const UtToastContext = createContext<{
  /** 이 태스크에서 쓰지 않는 버튼을 눌렀을 때. 다음 태스크의 힌트가 되지 않게 문구는 모두 같다 */
  misclick: (button: string) => void;
  /** 태스크의 마지막 버튼을 눌렀을 때 */
  endOfTask: () => void;
} | null>(null);

export function UtToastProvider({ children }: { children: ReactNode }) {
  const task = usePathname().split("/")[1];
  const [message, setMessage] = useState("");
  const timer = useRef<number>(undefined);

  const show = (text: string) => {
    window.clearTimeout(timer.current);
    setMessage(text);
    timer.current = window.setTimeout(() => setMessage(""), SHOW_MS);
  };

  return (
    <UtToastContext
      value={{
        misclick: (button) => {
          saveRecord({ task, field: "미스클릭", text: button });
          show("지금은 사용할 수 없어요");
        },
        endOfTask: () => show("여기까지예요. 진행자에게 알려주세요"),
      }}
    >
      {children}
      {/* 아래쪽은 키보드에 가려져서 위에 띄운다 */}
      <div
        role="status"
        className="pointer-events-none fixed inset-x-0 top-24 z-30 flex justify-center px-5"
      >
        {message && (
          <p className="rounded-r4 bg-gray-900 px-4 py-3 text-body-2 font-medium text-gray-00">
            {message}
          </p>
        )}
      </div>
    </UtToastContext>
  );
}

export function useUtToast() {
  const toast = use(UtToastContext);
  if (!toast) throw new Error("UtToastProvider 안에서만 쓸 수 있다");
  return toast;
}
