"use client";

import { createContext, use, useState, type ReactNode } from "react";

const INITIAL = { name: "김용가리", intro: "", affiliation: "" };

type ProfileDraft = typeof INITIAL;

const ProfileDraftContext = createContext<{
  profile: ProfileDraft;
  updateProfile: (changed: Partial<ProfileDraft>) => void;
} | null>(null);

/** 온보딩 화면끼리 입력값을 잇는다. 새로고침하거나 태스크를 옮기면 처음 값으로 돌아간다 */
export function ProfileDraftProvider({ children }: { children: ReactNode }) {
  const [profile, setProfile] = useState(INITIAL);
  const updateProfile = (changed: Partial<ProfileDraft>) =>
    setProfile((current) => ({ ...current, ...changed }));
  return <ProfileDraftContext value={{ profile, updateProfile }}>{children}</ProfileDraftContext>;
}

export function useProfileDraft() {
  const draft = use(ProfileDraftContext);
  if (!draft) throw new Error("ProfileDraftProvider 안에서만 쓸 수 있다");
  return draft;
}
