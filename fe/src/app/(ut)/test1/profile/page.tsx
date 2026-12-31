"use client";

import { useRouter } from "next/navigation";
import { ProfileNameScreen } from "@/domains/profile/ProfileNameScreen";
import { keepDraft, saveRecord } from "../../_lib/records";
import { useProfileDraft } from "../profile-draft";

export default function Test1ProfilePage() {
  const router = useRouter();
  const { profile, updateProfile } = useProfileDraft();

  return (
    <ProfileNameScreen
      name={profile.name}
      onNameChange={(name) => {
        updateProfile({ name });
        keepDraft({ task: "test1", field: "닉네임", text: name });
      }}
      onBack={() => router.push("/test1")}
      onNext={() => {
        saveRecord({ task: "test1", field: "닉네임", text: profile.name });
        router.push("/test1/intro");
      }}
    />
  );
}
