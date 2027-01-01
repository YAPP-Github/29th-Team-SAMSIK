import type { ReactNode } from "react";

type BottomCtaProps = {
  /** 입력칸이 있는 화면은 false. 키보드가 떠서 좁아졌을 때 버튼이 입력칸을 가리지 않고 내용 아래에 이어진다 */
  sticky?: boolean;
  children: ReactNode;
};

/** 화면 맨 아래 버튼 영역. 부모가 세로 flex이고 화면 높이를 채워야 한다 */
export function BottomCta({ sticky = true, children }: BottomCtaProps) {
  return (
    <div
      className={`mt-auto flex flex-col items-center gap-4 bg-background p-5 ${sticky ? "sticky bottom-0" : ""}`}
    >
      {children}
    </div>
  );
}
