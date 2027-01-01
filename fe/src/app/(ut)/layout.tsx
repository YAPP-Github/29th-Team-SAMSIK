import type { Viewport } from "next";
import { ToastProvider } from "@/components/Toast";
import { KeyboardViewport } from "./_lib/KeyboardViewport";
import { UtBar } from "./_lib/UtBar";

// 안드로이드에서 키보드가 올라오면 화면을 줄여, 아래쪽 버튼이 시안처럼 키보드 위에 보이게 한다
export const viewport: Viewport = { interactiveWidget: "resizes-content" };

/**
 * UT가 끝나면 이 폴더와 routes.ts의 UT 경로를 지운다. main에는 병합하지 않는다.
 * Clarity 가림을 풀어 두므로, 참가자가 쓴 글을 다시 보여주는 곳에는 data-clarity-mask="true"를 붙인다.
 */
export default function UtLayout({ children }: LayoutProps<"/">) {
  return (
    <div
      data-clarity-unmask="true"
      style={{ minHeight: "var(--visible-height, 100dvh)" }}
      className="flex flex-col"
    >
      <KeyboardViewport />
      <UtBar />
      <ToastProvider>{children}</ToastProvider>
    </div>
  );
}
