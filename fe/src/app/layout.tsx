import { Providers } from "./providers";
import "./globals.css";

import { Suspense } from "react";

import AnalyticsPageView from "@/components/analytics-page-view";

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      {/* Clarity 녹화에서 글자를 모두 가린다. 닉네임이나 사용자가 쓴 글이 새 화면에서 빠져나가지 않게 기본으로 막는다 */}
      <body
        data-clarity-mask="true"
        className="mx-auto max-w-md bg-background text-foreground antialiased"
      >
        <Suspense fallback={null}>
          <AnalyticsPageView />
        </Suspense>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
