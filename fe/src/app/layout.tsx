import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "삼식이",
  description: "삼식이 웹",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko" className="h-full antialiased" suppressHydrationWarning>
      <body className="flex min-h-full flex-col bg-background text-foreground">{children}</body>
    </html>
  );
}
