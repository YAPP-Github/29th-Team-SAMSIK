"use client";

import { createContext, use, useRef, useState, type ReactNode } from "react";

const SHOW_MS = 2000;

const ToastContext = createContext<((message: string) => void) | null>(null);

/** 짧은 안내를 잠깐 띄운다. 안쪽 화면에서 useToast로 부른다 */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [message, setMessage] = useState("");
  const timer = useRef<number>(undefined);

  const showToast = (text: string) => {
    window.clearTimeout(timer.current);
    setMessage(text);
    timer.current = window.setTimeout(() => setMessage(""), SHOW_MS);
  };

  return (
    <ToastContext value={showToast}>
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
    </ToastContext>
  );
}

export function useToast() {
  const showToast = use(ToastContext);
  if (!showToast) throw new Error("ToastProvider 안에서만 쓸 수 있다");
  return showToast;
}
