"use client";

import { useRouter } from "next/navigation";
import { ProfileIntroScreen } from "@/domains/profile/ProfileIntroScreen";
import { keepDraft, saveRecord } from "../../_lib/records";
import { useProfileDraft } from "../profile-draft";

export default function Test1IntroPage() {
  const router = useRouter();
  const { profile, updateProfile } = useProfileDraft();

  return (
    <ProfileIntroScreen
      intro={profile.intro}
      onIntroChange={(intro) => {
        updateProfile({ intro });
        keepDraft({ task: "test1", field: "한 줄 소개", text: intro });
      }}
      affiliation={profile.affiliation}
      onAffiliationChange={(affiliation) => {
        updateProfile({ affiliation });
        keepDraft({ task: "test1", field: "지금 하는 일", text: affiliation });
      }}
      onBack={() => router.push("/test1/profile")}
      onNext={() => {
        // 비워 둔 것도 결과라서 빈 값도 남긴다
        saveRecord({ task: "test1", field: "한 줄 소개", text: profile.intro });
        saveRecord({ task: "test1", field: "지금 하는 일", text: profile.affiliation });
        router.push("/test1/share");
      }}
    />
  );
}
