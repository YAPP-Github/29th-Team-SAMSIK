import { Providers } from "./providers";
import "./globals.css";

import { Suspense } from "react";

import AnalyticsPageView from "@/components/analytics-page-view";

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      <body className="bg-background text-foreground antialiased">
        <Suspense fallback={null}>
          <AnalyticsPageView />
        </Suspense>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
