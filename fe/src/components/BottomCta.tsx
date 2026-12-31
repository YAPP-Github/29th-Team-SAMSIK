import type { ReactNode } from "react";

/** 화면 맨 아래 버튼 영역. 부모가 세로 flex이고 화면 높이를 채워야 한다 */
export function BottomCta({ children }: { children: ReactNode }) {
  return (
    <div className="sticky bottom-0 mt-auto flex flex-col items-center gap-3 bg-background px-6 pt-3 pb-6">
      {children}
    </div>
  );
}
