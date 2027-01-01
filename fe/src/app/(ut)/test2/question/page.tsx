"use client";

import { useRouter } from "next/navigation";
import { QuestionDetailScreen } from "@/domains/question/QuestionDetailScreen";
import { LINK_NAME } from "../../_lib/questions";
import { useUtToast } from "../../_lib/useUtToast";
import { useAnswerDraft } from "../answer-draft";

export default function Test2QuestionPage() {
  const router = useRouter();
  const { misclick } = useUtToast();
  const { question } = useAnswerDraft();

  return (
    <QuestionDetailScreen
      linkName={LINK_NAME}
      question={question}
      onBack={() => router.push("/test2/home")}
      onAnswer={() => router.push("/test2/answer")}
      onDelete={() => misclick("질문 삭제")}
    />
  );
}
