"use client";

import { useEffect, type ReactNode } from "react";
import {
  blockOutsideField,
  closeByBlankTap,
  focusTapped,
  handleBlur,
  handleFocus,
  moveByEnter,
  trackKeyboard,
} from "./keyboard";
import { blockPageDrag } from "./pageDrag";

/** 앱 화면의 틀. 높이를 키보드 위까지로 정한다. 안에서 무엇이 스크롤되는지는 화면마다 쓰는 Screen이 정한다 */
export function AppFrame({ bar, children }: { bar: ReactNode; children: ReactNode }) {
  useEffect(trackKeyboard, []);
  useEffect(blockPageDrag, []);

  return (
    // 웹 페이지처럼 끌리거나 선택되지 않게 한다. touch-none이어도 안쪽 스크롤 영역은 그대로 움직인다
    <div
      onMouseDown={focusTapped}
      onClick={(event) => {
        focusTapped(event);
        closeByBlankTap(event);
      }}
      onFocus={handleFocus}
      onBlur={handleBlur}
      onKeyDown={moveByEnter}
      onContextMenu={blockOutsideField}
      onDragStart={blockOutsideField}
      style={{ height: "var(--visible-height, 100dvh)", WebkitTouchCallout: "none" }}
      className="flex touch-none flex-col select-none [&_input]:select-text [&_textarea]:select-text"
    >
      {bar}
      {children}
    </div>
  );
}
