"use client";

import { useEffect } from "react";

/**
 * 아이폰은 키보드가 올라와도 페이지 높이를 줄이지 않고, 입력칸이 보이도록 화면을 위로 민다. fixed도 함께 밀린다.
 * 키보드를 뺀 높이를 화면에 알려 입력칸이 키보드 위에서 끝나게 하면 밀 필요가 없어진다.
 */
export function KeyboardViewport() {
  useEffect(() => {
    const viewport = window.visualViewport;
    if (!viewport) return;
    const root = document.documentElement.style;

    function update() {
      // 손가락으로 확대했을 때도 높이가 바뀌므로, 그때는 맞추지 않는다
      if (!viewport || viewport.scale > 1.01) return;
      root.setProperty("--visible-height", `${viewport.height}px`);
      // 높이를 줄이기 전에 이미 밀린 만큼은 되돌린다. 페이지가 더 길면 스크롤한 위치를 지킨다
      if (document.body.offsetHeight <= Math.ceil(viewport.height)) window.scrollTo(0, 0);
    }
    update();
    viewport.addEventListener("resize", update);
    return () => {
      viewport.removeEventListener("resize", update);
      root.removeProperty("--visible-height");
    };
  }, []);

  return null;
}
