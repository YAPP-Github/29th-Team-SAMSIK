"use client";

import { usePathname } from "next/navigation";
import { useEffect, useRef, type ReactNode, type SyntheticEvent } from "react";

/**
 * 앱 화면의 틀. 페이지는 스크롤하지 않고 본문 영역만 스크롤해, 상단바와 아래쪽 버튼이 늘 제자리에 있다.
 * 페이지가 스크롤되면 아이폰은 키보드가 뜰 때 화면을 통째로 밀어 올려, fixed나 sticky로 고정한 것도 사라진다.
 */
export function AppFrame({ bar, children }: { bar: ReactNode; children: ReactNode }) {
  const pathname = usePathname();
  const content = useRef<HTMLDivElement>(null);

  useEffect(fitAboveKeyboard, []);

  // Next는 화면을 옮길 때 페이지 스크롤만 맨 위로 되돌린다
  useEffect(() => {
    content.current?.scrollTo(0, 0);
  }, [pathname]);

  return (
    // 웹 페이지처럼 끌리거나 선택되지 않게 한다. touch-none이어도 안쪽 스크롤 영역은 그대로 움직인다
    <div
      onContextMenu={blockOutsideField}
      onDragStart={blockOutsideField}
      style={{ height: "var(--visible-height, 100dvh)", WebkitTouchCallout: "none" }}
      className="flex touch-none flex-col select-none [&_input]:select-text [&_textarea]:select-text"
    >
      {bar}
      {/* scroll-pb-36: 입력칸으로 스크롤할 때 그 아래 도움말과 '다음' 버튼까지 함께 보이게 띄운다 */}
      <div
        ref={content}
        className="flex min-h-0 flex-1 scroll-pb-36 flex-col overflow-y-auto overscroll-none"
      >
        {children}
      </div>
    </div>
  );
}

/** 길게 눌렀을 때의 이미지·링크 메뉴와 끌기를 막는다. 입력칸에서는 붙여넣기를 쓸 수 있게 둔다 */
function blockOutsideField(event: SyntheticEvent) {
  if (!(event.target as Element).matches("input, textarea")) event.preventDefault();
}

/** 사파리에는 키보드를 뺀 높이를 쓰는 CSS가 없어, 키보드가 뜨고 닫힐 때 틀의 높이를 맞춘다 */
function fitAboveKeyboard() {
  const viewport = window.visualViewport;
  if (!viewport) return;
  const root = document.documentElement.style;
  let settled: number | undefined;

  function fit() {
    // 손가락으로 확대했을 때도 높이가 바뀌므로, 그때는 맞추지 않는다
    if (!viewport || viewport.scale > 1.01) return;
    root.setProperty("--visible-height", `${viewport.height}px`);
    const pushed = viewport.offsetTop + window.scrollY;
    if (pushed >= 1) {
      // 높이를 줄이기 전에 아이폰이 화면을 밀었으면, 민 만큼 본문을 대신 스크롤하고 화면은 되돌린다
      scrollFocusedBy(pushed);
      window.scrollTo(0, 0);
    }
    // 높이가 줄어 가려진 입력칸을 보여준다. 긴 글은 쓰던 줄이 아니라 맨 위로 가 버려서 건드리지 않는다
    const field = document.activeElement;
    if (field?.matches("input, textarea") && field.clientHeight < viewport.height / 2) {
      field.scrollIntoView({ block: "nearest" });
    }
  }
  function fitWhenSettled() {
    window.clearTimeout(settled);
    settled = window.setTimeout(fit, 100);
  }

  fit();
  viewport.addEventListener("resize", fit);
  viewport.addEventListener("scroll", fitWhenSettled);
  return () => {
    window.clearTimeout(settled);
    viewport.removeEventListener("resize", fit);
    viewport.removeEventListener("scroll", fitWhenSettled);
    root.removeProperty("--visible-height");
  };
}

function scrollFocusedBy(distance: number) {
  let area = document.activeElement;
  while (area && area.scrollHeight <= area.clientHeight + 1) area = area.parentElement;
  area?.scrollBy(0, distance);
}
