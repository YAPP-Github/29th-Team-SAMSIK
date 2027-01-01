"use client";

import { useRouter } from "next/navigation";
import { AnswerScreen } from "@/domains/question/AnswerScreen";
import { LINK_NAME } from "../../_lib/questions";
import { keepDraft, saveRecord } from "../../_lib/records";
import { useUtToast } from "../../_lib/useUtToast";
import { useAnswerDraft } from "../answer-draft";

export default function Test2AnswerPage() {
  const router = useRouter();
  const { misclick } = useUtToast();
  const { question, answer, setAnswer } = useAnswerDraft();
  const record = { task: "test2", field: `답변 · ${question.title}` };

  return (
    <AnswerScreen
      linkName={LINK_NAME}
      question={question}
      answer={answer}
      onAnswerChange={(text) => {
        setAnswer(text);
        keepDraft({ ...record, text });
      }}
      onBack={() => router.push("/test2/home")}
      onSend={() => {
        saveRecord({ ...record, text: answer });
        router.push("/test2/done");
      }}
      onDelete={() => misclick("질문 삭제")}
    />
  );
}
