"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { AskScreen } from "@/domains/question/AskScreen";
import { AskSheet } from "@/domains/question/AskSheet";
import { keepDraft, saveRecord } from "../_lib/records";
import { useUtToast } from "../_lib/useUtToast";
import { useAskDraft } from "./ask-draft";

const FIELDS = [
  ["title", "제목"],
  ["body", "내용"],
  ["situation", "상황"],
] as const;
const PUBLIC_FIELD = "질문 공개 허용";
const yesNo = (value: boolean) => (value ? "예" : "아니요");

export default function Test6Page() {
  const router = useRouter();
  const { misclick } = useUtToast();
  const { draft, updateDraft } = useAskDraft();
  const [isSheetOpen, setIsSheetOpen] = useState(false);

  return (
    <>
      <AskScreen
        draft={draft}
        onDraftChange={(changed) => {
          updateDraft(changed);
          for (const [key, field] of FIELDS) {
            const text = changed[key];
            if (text !== undefined) keepDraft({ task: "test6", field, text });
          }
        }}
        onBack={() => misclick("뒤로 가기")}
        onDone={() => setIsSheetOpen(true)}
      />
      <AskSheet
        open={isSheetOpen}
        onDismiss={() => setIsSheetOpen(false)}
        isPublicAllowed={draft.isPublicAllowed}
        onPublicAllowedChange={(isPublicAllowed) => {
          updateDraft({ isPublicAllowed });
          keepDraft({ task: "test6", field: PUBLIC_FIELD, text: yesNo(isPublicAllowed) });
        }}
        onSend={() => {
          // 상황을 비워 둔 것도 결과라서 빈 값도 남긴다
          for (const [key, field] of FIELDS) {
            saveRecord({ task: "test6", field, text: draft[key] });
          }
          saveRecord({ task: "test6", field: PUBLIC_FIELD, text: yesNo(draft.isPublicAllowed) });
          router.push("/test6/login");
        }}
      />
    </>
  );
}
