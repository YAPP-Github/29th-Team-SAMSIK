import type { ReactNode } from "react";
import { IconButton } from "./Icon";

type TopNavigationProps = {
  title?: string;
  onBack: () => void;
  /** 오른쪽: "1/2", TopNavigationAction, 메뉴 버튼 */
  trailing?: ReactNode;
};

/** 뒤로 가기가 있는 화면의 상단바. 본문이 길어도 위에 남는다. 홈 상단바는 구성이 달라 홈 화면에 둔다 */
export function TopNavigation({ title, onBack, trailing }: TopNavigationProps) {
  return (
    <header className="sticky top-0 z-10 flex h-14 shrink-0 items-center gap-2 bg-background px-5">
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

/** 상단바 오른쪽의 글자 버튼: "건너뛰기", "완료" */
export function TopNavigationAction({
  onClick,
  disabled,
  children,
}: {
  onClick: () => void;
  disabled?: boolean;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="-m-2 p-2 disabled:text-gray-500"
    >
      {children}
    </button>
  );
}
