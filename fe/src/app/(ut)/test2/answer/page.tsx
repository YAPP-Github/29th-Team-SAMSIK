"use client";

import { useRouter } from "next/navigation";
import { AnswerScreen } from "@/domains/question/AnswerScreen";
import { keepDraft, saveDone, saveRecord } from "../../_lib/records";
import { useAnswerDraft } from "../answer-draft";

export default function Test2AnswerPage() {
  const router = useRouter();
  const { question, answer, setAnswer } = useAnswerDraft();
  const record = { task: "test2", field: `답변 · ${question.title}` };

  return (
    <AnswerScreen
      question={question}
      answer={answer}
      onAnswerChange={(text) => {
        setAnswer(text);
        keepDraft({ ...record, text });
      }}
      onBack={() => router.push("/test2/question")}
      onSend={() => {
        saveRecord({ ...record, text: answer });
        saveDone("test2");
        router.push("/test2/done");
      }}
    />
  );
}
