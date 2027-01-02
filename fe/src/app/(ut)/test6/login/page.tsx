"use client";

import { useRouter } from "next/navigation";
import { LoginView } from "@/domains/auth/LoginView";
import { AskPreviewCard } from "@/domains/question/AskPreviewCard";
import { saveDone } from "../../_lib/records";
import { useAskDraft } from "../ask-draft";

export default function Test6LoginPage() {
  const router = useRouter();
  const { draft } = useAskDraft();

  return (
    <LoginView
      title={"질문을 보내려면\n로그인이 필요해요"}
      onStart={() => {
        saveDone("test6");
        router.push("/test6/done");
      }}
    >
      <div className="pb-6.5">
        <AskPreviewCard title={draft.title} body={draft.body} />
      </div>
    </LoginView>
  );
}
