"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { ShareLinkScreen } from "@/domains/link/ShareLinkScreen";
import { useUtToast } from "../../_lib/useUtToast";
import { useProfileDraft } from "../profile-draft";

const LINK = "nugett/my-profile";

export default function Test1SharePage() {
  const router = useRouter();
  const { endOfTask } = useUtToast();
  const { profile } = useProfileDraft();
  const [copied, setCopied] = useState(false);

  return (
    <ShareLinkScreen
      profile={profile}
      link={LINK}
      copied={copied}
      onBack={() => router.push("/test1/intro")}
      onSkip={endOfTask}
      onCopyLink={() => {
        // 클립보드가 막히거나 없는 환경(http)에서도 UT는 이어간다
        void navigator.clipboard?.writeText(LINK).catch(() => {});
        setCopied(true);
        endOfTask();
      }}
      onShareInstagram={endOfTask}
    />
  );
}
