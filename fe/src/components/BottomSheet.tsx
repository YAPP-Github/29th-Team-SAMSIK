"use client";

import { useEffect, useId, useRef, type ReactNode } from "react";

type BottomSheetProps = {
  open: boolean;
  /** 사용자가 바깥, Esc, 안드로이드 뒤로 가기로 닫았을 때만 불린다. open을 false로 바꿔 닫으면 불리지 않는다 */
  onDismiss: () => void;
  title: string;
  description?: string;
  children: ReactNode;
};

/** 포커스 가두기, Esc 닫기, 배경 비활성화는 브라우저의 dialog가 맡는다 */
export function BottomSheet({ open, onDismiss, title, description, children }: BottomSheetProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    if (open) {
      // 시트를 닫으면 포커스가 원래 자리로 돌아간다. 입력칸이었으면 키보드가 다시 떠서 미리 푼다
      const focused = document.activeElement;
      if (focused instanceof HTMLElement && focused.matches("input, textarea")) focused.blur();
      ref.current?.showModal();
    } else ref.current?.close();
  }, [open]);

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onClose={() => {
        // 부모가 닫았으면 open이 이미 false다
        if (open) onDismiss();
      }}
      onClick={(e) => {
        // 안쪽 div가 시트를 꽉 채우므로 dialog가 직접 눌리면 바깥을 누른 것이다
        if (e.target === e.currentTarget) e.currentTarget.close();
      }}
      className="mx-auto mt-auto mb-0 w-full max-w-md rounded-t-r6 bg-background text-foreground backdrop:bg-gray-1000/45"
    >
      <div className="px-5 pt-3 pb-5">
        <div aria-hidden className="mx-auto h-1 w-9 rounded-full bg-gray-500" />
        <h2 id={titleId} className="mt-6 text-headline-1 font-semibold text-gray-900">
          {title}
        </h2>
        {description && <p className="mt-1 text-body-2 font-medium text-gray-700">{description}</p>}
        <div className="mt-4">{children}</div>
      </div>
    </dialog>
  );
}
