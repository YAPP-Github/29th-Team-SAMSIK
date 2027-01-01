import { AskDraftProvider } from "./ask-draft";

export default function Test6Layout({ children }: LayoutProps<"/test6">) {
  return <AskDraftProvider>{children}</AskDraftProvider>;
}
