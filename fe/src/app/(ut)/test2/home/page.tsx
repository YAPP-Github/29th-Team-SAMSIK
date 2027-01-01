"use client";

import { useRouter } from "next/navigation";
import { LinkBanner } from "@/domains/link/LinkBanner";
import { HomeScreen } from "@/domains/question/HomeScreen";
import { LINK_NAME, QUESTIONS } from "../../_lib/questions";
import { useUtToast } from "../../_lib/useUtToast";
import { useAnswerDraft } from "../answer-draft";

export default function Test2HomePage() {
  const router = useRouter();
  const { misclick } = useUtToast();
  const { selectQuestion } = useAnswerDraft();

  return (
    <HomeScreen
      banner={
        <LinkBanner
          name={LINK_NAME}
          address="nugett/my-profile"
          onCopy={() => misclick("링크 복사")}
        />
      }
      questions={QUESTIONS}
      filter="미답변"
      onFilterChange={(filter) => {
        if (filter !== "미답변") misclick(filter);
      }}
      onSelectQuestion={(question) => {
        selectQuestion(question);
        router.push("/test2/question");
      }}
      onManageLinks={() => misclick("링크 관리")}
      onOpenNotifications={() => misclick("알림")}
      onSelectTab={(tab) => {
        if (tab !== "홈") misclick(tab);
      }}
    />
  );
}
