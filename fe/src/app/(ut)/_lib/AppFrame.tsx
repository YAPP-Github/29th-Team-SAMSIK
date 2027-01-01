"use client";

import { usePathname } from "next/navigation";
import { useEffect, useRef, type ReactNode } from "react";
import {
  blockOutsideField,
  closeByBlankTap,
  fitAboveKeyboard,
  moveByEnter,
  showFocused,
} from "./keyboard";

/**
 * 앱 화면의 틀. 페이지는 스크롤하지 않고 본문 영역만 스크롤해, 상단바와 아래쪽 버튼이 늘 제자리에 있다.
 * 페이지가 스크롤되면 아이폰은 키보드가 뜰 때 화면을 통째로 밀어 올려, fixed나 sticky로 고정한 것도 사라진다.
 */
export function AppFrame({ bar, children }: { bar: ReactNode; children: ReactNode }) {
  const pathname = usePathname();
  const content = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (content.current) return fitAboveKeyboard(content.current);
  }, []);

  // Next는 화면을 옮길 때 페이지 스크롤만 맨 위로 되돌린다
  useEffect(() => {
    content.current?.scrollTo(0, 0);
  }, [pathname]);

  return (
    // 웹 페이지처럼 끌리거나 선택되지 않게 한다. touch-none이어도 안쪽 스크롤 영역은 그대로 움직인다
    <div
      onClick={closeByBlankTap}
      onContextMenu={blockOutsideField}
      onDragStart={blockOutsideField}
      style={{ height: "var(--visible-height, 100dvh)", WebkitTouchCallout: "none" }}
      className="flex touch-none flex-col select-none [&_input]:select-text [&_textarea]:select-text"
    >
      {bar}
      {/* scroll-pt-14: 스크롤해서 보여준 입력칸이 상단바 뒤에 숨지 않게 그 높이만큼 띄운다 */}
      <div
        ref={content}
        onFocus={showFocused}
        onKeyDown={moveByEnter}
        className="flex min-h-0 flex-1 scroll-pt-14 scroll-pb-6 flex-col overflow-y-auto overscroll-none"
      >
        {children}
      </div>
    </div>
  );
}
