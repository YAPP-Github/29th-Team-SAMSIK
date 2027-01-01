"use client";

import { createContext, use, useState, type ReactNode } from "react";
import { QUESTIONS, type UtQuestion } from "../_lib/questions";

const AnswerDraftContext = createContext<{
  question: UtQuestion;
  answer: string;
  selectQuestion: (question: UtQuestion) => void;
  setAnswer: (answer: string) => void;
} | null>(null);

/** 고른 질문을 주소에 넣으면 히트맵이 질문별로 나뉘어서, 주소 대신 여기에 둔다 */
export function AnswerDraftProvider({ children }: { children: ReactNode }) {
  const [question, setQuestion] = useState(QUESTIONS[0]);
  const [answers, setAnswers] = useState<Record<string, string>>({});

  return (
    <AnswerDraftContext
      value={{
        question,
        answer: answers[question.id] ?? "",
        selectQuestion: setQuestion,
        setAnswer: (answer) => setAnswers((current) => ({ ...current, [question.id]: answer })),
      }}
    >
      {children}
    </AnswerDraftContext>
  );
}

export function useAnswerDraft() {
  const draft = use(AnswerDraftContext);
  if (!draft) throw new Error("AnswerDraftProvider 안에서만 쓸 수 있다");
  return draft;
}
