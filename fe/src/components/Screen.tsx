import type { ReactNode } from "react";

type ScreenProps = {
  /** 상단바처럼 늘 위에 있는 것 */
  top?: ReactNode;
  /** 버튼이나 탭처럼 늘 아래에 있는 것 */
  bottom?: ReactNode;
  children: ReactNode;
};

/**
 * 화면의 틀. 가운데 본문만 스크롤하고, 위와 아래는 스크롤 영역 밖에 있어 움직이지 않는다.
 * 부모가 세로 flex이고 높이가 정해져 있어야 한다.
 */
export function Screen({ top, bottom, children }: ScreenProps) {
  return (
    <main className="flex min-h-0 w-full flex-1 flex-col">
      {top}
      {/* scroll-py-3: 스크롤해서 보여준 입력칸이 끝에 딱 붙지 않게 한다. 사파리는 이 여백만큼 더 움직여서 작게 둔다 */}
      <div className="flex min-h-0 flex-1 scroll-py-3 flex-col overflow-y-auto overscroll-none">
        {children}
      </div>
      {bottom && <footer className="shrink-0">{bottom}</footer>}
    </main>
  );
}
