import "./globals.css";

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      <body className="bg-background text-foreground antialiased">{children}</body>
    </html>
  );
}
