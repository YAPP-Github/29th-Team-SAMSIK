import type { ReactNode } from "react";
import { IconButton } from "./Icon";

type TopNavigationProps = {
  title?: string;
  onBack: () => void;
  /** 오른쪽: "1/2", "건너뛰기", 메뉴 버튼 */
  trailing?: ReactNode;
};

/** 뒤로 가기가 있는 화면의 상단바. 홈 상단바는 구성이 달라 홈 화면에 둔다 */
export function TopNavigation({ title, onBack, trailing }: TopNavigationProps) {
  return (
    <header className="flex h-14 shrink-0 items-center gap-2 bg-background px-5">
      <div className="flex w-18 shrink-0">
        <IconButton name="chevronLeft" label="뒤로 가기" onClick={onBack} />
      </div>
      <div className="min-w-0 flex-1">
        {title && (
          <h1 className="truncate text-center text-headline-1 font-semibold text-gray-900">
            {title}
          </h1>
        )}
      </div>
      <div className="flex w-18 shrink-0 items-center justify-end text-body-2 font-semibold text-gray-800">
        {trailing}
      </div>
    </header>
  );
}
