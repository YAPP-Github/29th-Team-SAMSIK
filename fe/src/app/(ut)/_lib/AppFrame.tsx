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

/** 키보드가 뜨면 틀은 줄어들지만, 아래쪽 버튼은 따라 올라오지 않고 제자리에서 키보드에 덮인다 */
const FOOTER_BEHIND_KEYBOARD =
  "in-data-keyboard:[&_footer]:fixed in-data-keyboard:[&_footer]:top-(--closed-height) in-data-keyboard:[&_footer]:w-full in-data-keyboard:[&_footer]:max-w-md in-data-keyboard:[&_footer]:-translate-y-full";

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
      className={`flex touch-none flex-col select-none [&_input]:select-text [&_textarea]:select-text ${FOOTER_BEHIND_KEYBOARD}`}
    >
      {bar}
      {children}
    </div>
  );
}
