"use client";

import { useRouter } from "next/navigation";
import { ShareLinkScreen } from "@/domains/link/ShareLinkScreen";
import { useUtToast } from "../../_lib/useUtToast";
import { useProfileDraft } from "../profile-draft";

export default function Test1SharePage() {
  const router = useRouter();
  const { endOfTask } = useUtToast();
  const { profile } = useProfileDraft();

  return (
    <ShareLinkScreen
      profile={profile}
      onBack={() => router.push("/test1/intro")}
      onSkip={endOfTask}
      onShareLinkedIn={endOfTask}
      onShareInstagram={endOfTask}
      onShareLink={endOfTask}
    />
  );
}
