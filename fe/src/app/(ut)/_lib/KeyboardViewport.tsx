"use client";

import { useEffect } from "react";

/**
 * 아이폰은 키보드가 올라와도 페이지 높이를 줄이지 않고 화면을 위로 밀어, 상단바의 '완료'가 사라진다.
 * 실제로 보이는 높이와 밀린 거리를 CSS 변수로 알려 화면이 맞추게 한다.
 */
export function KeyboardViewport() {
  useEffect(() => {
    const viewport = window.visualViewport;
    if (!viewport) return;
    const root = document.documentElement.style;

    function update() {
      // 손가락으로 확대했을 때도 높이와 위치가 바뀌므로, 그때는 맞추지 않는다
      if (!viewport || viewport.scale > 1.01) return;
      root.setProperty("--visible-height", `${viewport.height}px`);
      root.setProperty("--keyboard-pan", `${Math.max(0, viewport.offsetTop)}px`);
    }
    update();
    viewport.addEventListener("resize", update);
    viewport.addEventListener("scroll", update);
    return () => {
      viewport.removeEventListener("resize", update);
      viewport.removeEventListener("scroll", update);
      root.removeProperty("--visible-height");
      root.removeProperty("--keyboard-pan");
    };
  }, []);

  return null;
}
