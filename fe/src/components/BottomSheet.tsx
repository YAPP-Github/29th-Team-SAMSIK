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
    if (open) ref.current?.showModal();
    else ref.current?.close();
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
      className="mx-auto mt-auto mb-0 w-full max-w-md rounded-t-r6 bg-background text-foreground backdrop:bg-alpha-700"
    >
      <div className="px-5 pt-3 pb-6">
        <div aria-hidden className="mx-auto h-1 w-9 rounded-full bg-gray-400" />
        <h2 id={titleId} className="mt-5 text-headline-1 font-semibold">
          {title}
        </h2>
        {description && (
          <p className="mt-1.5 text-body-3 font-normal text-gray-700">{description}</p>
        )}
        <div className="mt-5">{children}</div>
      </div>
    </dialog>
  );
}
