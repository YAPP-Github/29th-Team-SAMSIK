import { AnswerDraftProvider } from "./answer-draft";

export default function Test2Layout({ children }: LayoutProps<"/test2">) {
  return <AnswerDraftProvider>{children}</AnswerDraftProvider>;
}
