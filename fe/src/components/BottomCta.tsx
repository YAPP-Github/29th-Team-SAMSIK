import type { ReactNode } from "react";

/** 화면 맨 아래 버튼 영역. Screen의 bottom에 넣는다 */
export function BottomCta({ children }: { children: ReactNode }) {
  return <div className="flex shrink-0 flex-col items-center gap-4 p-5">{children}</div>;
}
