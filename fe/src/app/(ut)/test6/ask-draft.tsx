"use client";

import { createContext, use, useState, type ReactNode } from "react";

const INITIAL = { title: "", body: "", situation: "", isPublicAllowed: false };

type AskDraft = typeof INITIAL;

const AskDraftContext = createContext<{
  draft: AskDraft;
  updateDraft: (changed: Partial<AskDraft>) => void;
} | null>(null);

/** 로그인에서 뒤로 가도 쓴 글이 남는다. 새로고침하거나 태스크를 옮기면 비워진다 */
export function AskDraftProvider({ children }: { children: ReactNode }) {
  const [draft, setDraft] = useState(INITIAL);
  const updateDraft = (changed: Partial<AskDraft>) =>
    setDraft((current) => ({ ...current, ...changed }));
  return <AskDraftContext value={{ draft, updateDraft }}>{children}</AskDraftContext>;
}

export function useAskDraft() {
  const draft = use(AskDraftContext);
  if (!draft) throw new Error("AskDraftProvider 안에서만 쓸 수 있다");
  return draft;
}
