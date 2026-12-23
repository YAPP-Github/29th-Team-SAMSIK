import "./globals.css";

import { Suspense } from "react";

import AnalyticsPageView from "@/components/analytics-page-view";
import ErrorMonitor from "@/components/error-monitor";

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      <body className="bg-background text-foreground antialiased">
        <ErrorMonitor />
        <Suspense fallback={null}>
          <AnalyticsPageView />
        </Suspense>
        {children}
      </body>
    </html>
  );
}
