"use client";

import { AnswerSentScreen } from "@/domains/question/AnswerSentScreen";
import { useUtToast } from "../../_lib/useUtToast";

export default function Test2DonePage() {
  const { endOfTask } = useUtToast();
  return <AnswerSentScreen onBack={endOfTask} onGoHome={endOfTask} />;
}
