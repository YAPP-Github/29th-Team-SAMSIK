"use client";

import { Drawer } from "@base-ui/react/drawer";
import { useRef, type ReactNode } from "react";

type BottomSheetProps = {
  open: boolean;
  /** 사용자가 끌어내리거나 바깥, Esc, 안드로이드 뒤로 가기로 닫았을 때만 불린다. open을 false로 바꿔 닫으면 불리지 않는다 */
  onDismiss: () => void;
  title: string;
  description?: string;
  children: ReactNode;
};

/** 끌어서 닫기, 포커스 가두기, 배경 비활성화는 Base UI의 Drawer가 맡는다 */
export function BottomSheet({ open, onDismiss, title, description, children }: BottomSheetProps) {
  const container = useRef<HTMLElement>(null);

  return (
    <Drawer.Root
      open={open}
      onOpenChange={(nextOpen) => {
        if (!nextOpen) onDismiss();
      }}
    >
      <span
        hidden
        ref={(marker) => {
          container.current = marker && outsideScroller(marker);
        }}
      />
      <Drawer.Portal container={container}>
        <Drawer.Backdrop
          style={{ opacity: "calc(1 - var(--drawer-swipe-progress))" }}
          className="fixed inset-0 z-20 bg-gray-1000/45 transition-opacity duration-300 ease-out data-ending-style:opacity-0! data-starting-style:opacity-0! data-swiping:duration-0 motion-reduce:transition-none"
        />
        <Drawer.Viewport className="fixed inset-0 z-20 flex touch-none items-end justify-center">
          {/* after: 위로 끌면 조금 따라 올라오므로, 그 아래에 틈이 보이지 않게 이어서 칠한다 */}
          <Drawer.Popup
            // 입력칸으로 포커스가 돌아가면 키보드가 다시 뜬다
            finalFocus={false}
            // 끄는 동안 Drawer가 transform을 직접 바꾼다. translate-y-*는 다른 속성(translate)이라 이동이 두 번 더해진다
            style={{ transform: "translateY(var(--drawer-swipe-movement-y))" }}
            className="relative flex max-h-full w-full max-w-md flex-col rounded-t-r6 bg-background pt-3 text-foreground transition-transform duration-300 ease-out outline-none after:absolute after:inset-x-0 after:top-full after:h-12 after:bg-background data-ending-style:translate-y-full data-starting-style:translate-y-full motion-reduce:transition-none"
          >
            <div aria-hidden className="mx-auto h-1 w-9 shrink-0 rounded-full bg-gray-500" />
            <Drawer.Content className="overflow-y-auto overscroll-contain px-5 pb-5">
              <Drawer.Title className="mt-6 text-headline-1 font-semibold text-gray-900">
                {title}
              </Drawer.Title>
              {description && (
                <Drawer.Description className="mt-1 text-body-2 font-medium text-gray-700">
                  {description}
                </Drawer.Description>
              )}
              <div className="mt-4">{children}</div>
            </Drawer.Content>
          </Drawer.Popup>
        </Drawer.Viewport>
      </Drawer.Portal>
    </Drawer.Root>
  );
}

/**
 * 시트를 그릴 자리. body로 옮기면 감싸는 화면이 정한 속성(녹화 가림, 글자 선택)이 시트에 닿지 않고,
 * 스크롤 영역 안에 두면 본문을 내린 상태에서 Drawer가 끌기를 본문 스크롤로 여긴다
 */
function outsideScroller(marker: HTMLElement) {
  let place = marker.parentElement;
  for (let el = place; el && el !== document.body; el = el.parentElement) {
    if (/auto|scroll/.test(getComputedStyle(el).overflowY)) place = el.parentElement;
  }
  return place;
}
