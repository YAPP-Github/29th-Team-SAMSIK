"use client";

import { useState } from "react";
import { AnswerScreen } from "@/domains/question/AnswerScreen";
import { LINK_NAME, QUESTIONS } from "../_lib/questions";
import { keepDraft } from "../_lib/records";
import { useUtToast } from "../_lib/useUtToast";

/** 답변하고 싶지 않은 질문을 지우는 태스크. 삭제 말고는 모두 미스클릭이다 */
export default function Test3Page() {
  const { misclick, endOfTask } = useUtToast();
  const [answer, setAnswer] = useState("");

  return (
    <AnswerScreen
      linkName={LINK_NAME}
      question={QUESTIONS[0]}
      answer={answer}
      onAnswerChange={(text) => {
        setAnswer(text);
        keepDraft({ task: "test3", field: "답변", text });
      }}
      onBack={() => misclick("뒤로 가기")}
      onSend={() => misclick("답변 보내기")}
      onDelete={endOfTask}
    />
  );
}
