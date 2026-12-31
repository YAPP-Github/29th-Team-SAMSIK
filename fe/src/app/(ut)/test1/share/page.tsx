"use client";

import { useRouter } from "next/navigation";
import { ShareLinkScreen } from "@/domains/link/ShareLinkScreen";
import { useProfileDraft } from "../profile-draft";

// 태스크의 마지막 화면이라 눌러도 이동하지 않는다. 누른 기록은 Clarity에 남는다
const endOfTask = () => {};

export default function Test1SharePage() {
  const router = useRouter();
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
