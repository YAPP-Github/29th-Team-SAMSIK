import { UtBar } from "./_lib/UtBar";
import { UtToastProvider } from "./_lib/UtToast";

/**
 * UT가 끝나면 이 폴더와 routes.ts의 UT 경로를 지운다. main에는 병합하지 않는다.
 * Clarity 가림을 풀어 두므로, 참가자가 쓴 글을 다시 보여주는 곳에는 data-clarity-mask="true"를 붙인다.
 */
export default function UtLayout({ children }: LayoutProps<"/">) {
  return (
    <div data-clarity-unmask="true" className="flex min-h-dvh flex-col">
      <UtBar />
      <UtToastProvider>{children}</UtToastProvider>
    </div>
  );
}
