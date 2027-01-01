"use client";

export default function SentryCheckPage() {
  return (
    <main>
      <button
        type="button"
        onClick={() => {
          throw new Error("SAM-43 test");
        }}
      >
        Sentry 테스트 오류 발생
      </button>
    </main>
  );
}
