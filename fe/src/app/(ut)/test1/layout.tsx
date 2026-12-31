import { ProfileDraftProvider } from "./profile-draft";

export default function Test1Layout({ children }: LayoutProps<"/test1">) {
  return <ProfileDraftProvider>{children}</ProfileDraftProvider>;
}
