"use client";

import { AskSentScreen } from "@/domains/question/AskSentScreen";
import { useUtToast } from "../../_lib/useUtToast";

export default function Test6DonePage() {
  const { endOfTask } = useUtToast();
  return <AskSentScreen onViewSent={endOfTask} />;
}
