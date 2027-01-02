"use client";

import { QuestionDetailScreen } from "@/domains/question/QuestionDetailScreen";
import { QUESTIONS } from "../_lib/questions";
import { useUtToast } from "../_lib/useUtToast";

/** 답변하고 싶지 않은 질문을 지우는 태스크. 삭제 말고는 모두 미스클릭이다 */
export default function Test3Page() {
  const { misclick, endOfTask } = useUtToast();

  return (
    <QuestionDetailScreen
      linkName={QUESTIONS[0].linkName}
      question={QUESTIONS[0]}
      onBack={() => misclick("뒤로 가기")}
      onAnswer={() => misclick("답변 보내기")}
      onDelete={endOfTask}
    />
  );
}
